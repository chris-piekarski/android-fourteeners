# Screen wireframes

Design source for the next version of Summit Register. The class diagrams in [class-diagrams.md](class-diagrams.md) and the flows in [user-experience.md](user-experience.md) describe a finished hike logger. The activities on disk do not. Use this file for layout. Use the other two for the data model and the system shape.

Checked against the code on 1 Dec 2026.

## How to read the frames

Each screen has an **as-built** note and a **target** frame. As-built is what a phone shows from `app/src/main/res/layout` today. Target is what to design and implement. Frames are 360dp-wide phones, portrait. The manifest locks every activity to portrait, so do not design a landscape layout until that lock is a deliberate choice.

## Layout system

Apply this to every target screen. The current XML does not follow it.

| Token | Value | Why |
| --- | --- | --- |
| Screen padding | 16dp | Current screens use 25dp and then fight it with a 100dp top margin on Home |
| Grid | 4dp | Spacing only on 4, 8, 12, 16, 24 |
| Touch target | 48dp minimum | List rows are 25dp tall with 20dp type, so the label is clipped and the row is hard to hit |
| Type | sp, never dp | Every current `textSize` is dp, so it ignores the user's font scale |
| Body | 16sp | Leave No Trace and License are 12dp |
| Title | 22sp | Home stats are 18–20dp, black, on the map |
| Color on type | `colorOnSurface` | Home paints `#000000` on `drawable/longs`, an olive topo map. Contour lines eat the words |
| Map | 160dp header, or a card | The topo is the only strong visual asset. It is a header, not a wallpaper under text |
| Surfaces | Material 3 light and dark | Theme is `Theme.Holo.Light.DarkActionBar` (`values-v14/styles.xml`) |
| Empty states | One sentence and one action | Register is a blank paper texture. Help is a blank window |
| Navigation | Bottom bar: Home, Hike, Register | Primary actions are three full-width buttons plus an overflow menu |

Strings that a person sees belong in `strings.xml`. Home builds "Bagged 0/53 14ers" in Kotlin. Add Peak hardcodes "Pick date", "Not set", "Proof", "Cancel", and "Add" in the layout.

## Information architecture

```mermaid
flowchart TD
    launch[Launch] --> home[Home]
    home --> hike[Hike]
    home --> add[Log a past summit]
    home --> register[Register]
    hike --> confirm[Summit or attempt]
    confirm --> home
    add --> home
    register --> detail[Entry detail]
    home --> settings[Settings]
    home --> lnt[Leave No Trace]
    home --> about[About and license]
```

Bottom bar destinations are Home, Hike, and Register. Log a past summit is a button on Home and on an empty Register. Settings, Leave No Trace, and About stay in the top-bar menu. Help does not get its own screen: the empty states say what to do.

## Use cases

```mermaid
flowchart LR
    hiker((Hiker))
    hiker --> uc1[See progress out of 53]
    hiker --> uc2[Log a summit from the field]
    hiker --> uc3[Log a summit from memory]
    hiker --> uc4[Read the register]
    hiker --> uc5[Store an emergency contact]
    hiker --> uc6[Read Leave No Trace]
```

Only "see progress" and "read Leave No Trace" work today, and progress stays at 0 because nothing in the UI inserts a row. The register table, `RegisterEntry.createEntry()`, and the 53-peak catalog already work and are covered by unit tests.

## Navigation

```mermaid
stateDiagram-v2
    [*] --> Home
    Home --> Hike: Start a hike
    Home --> Add: Log a past summit
    Home --> Register: Register tab
    Home --> Settings: menu
    Home --> LeaveNoTrace: menu
    Home --> About: menu
    Hike --> Confirm: tap a peak
    Confirm --> Home: save
    Confirm --> Hike: cancel
    Add --> Home: save or cancel
    Register --> Detail: tap a row
    Detail --> Register: back
    Settings --> Home: back
    LeaveNoTrace --> Home: back
    About --> Home: back
```

Keep one activity and three fragments for the bottom bar when you rebuild. The eight activities can stay until that pass. Do not add a navigation drawer. Four menu items already fit in the overflow.

## Screen 1 — Home

**As-built.** `activity_home.xml`, `HomeActivity`. Topo map full bleed. Progress bar starts 100dp down. Three lines of bold black text: unique summits out of 53, total summit rows, last summit name. Buttons: Hike, Add, Register. Overflow: Leave No Trace, Settings, Help, About/License. Stats refresh in `onResume` from SQLite on the main thread. With an empty database the lines read "Bagged 0/53 14ers", "Total summits: 0", "Last summit: None".

**Target.**

```
┌──────────────────────────────┐
│ Summit Register           ⋮  │
├──────────────────────────────┤
│                              │
│     topo map, 160dp tall     │
│     no type on the map       │
│                              │
├──────────────────────────────┤
│  12 of 53                    │
│  ████████████░░░░░░   23%    │
│  Last summit                 │
│  Longs Peak · Jun 12, 2026   │
│  14 summits, counting repeats│
│                              │
│  ┌────────────────────────┐  │
│  │ Start a hike           │  │
│  └────────────────────────┘  │
│  ┌────────────────────────┐  │
│  │ Log a past summit      │  │
│  └────────────────────────┘  │
│                              │
├──────────────────────────────┤
│  Home      Hike     Register │
└──────────────────────────────┘
```

Empty state, first launch: "0 of 53" and the sentence "Log a summit to start the register." The progress max stays 53. Five extra peaks in `mountain_data.xml` have `rank="-1"` (Mt. Cameron, El Diente, Conundrum, North Eolus, North Maroon) and are correctly excluded from the catalog. Do not change the denominator to 58.

The user name in Settings is unused. Leave it off Home until something reads it.

## Screen 2 — Hike

**As-built.** `activity_hike.xml`, `HikeActivity`. Header: "Given your location, these are the closest 14ers". A list. A Manual Pick button. The activity never asks for location permission. `DeviceLocation.getPassiveUpdates()` no-ops without it, and `getNearestMountains()` then returns the first ten names in alphabetical order. The header still says they are the closest. Rows are not clickable. Manual Pick writes a log line and returns. The location thread is never stopped.

**Target.**

```
┌──────────────────────────────┐
│ Hike                      ⋮  │
├──────────────────────────────┤
│ Near you                     │
│ Using your location          │
│                              │
│ ┌──────────────────────────┐ │
│ │ Longs Peak          2.1mi│ │
│ │ 14,259 ft · Front Range  │ │
│ └──────────────────────────┘ │
│ ┌──────────────────────────┐ │
│ │ Mt. Meeker          3.4mi│ │
│ │ 13,916 ft · Front Range  │ │
│ └──────────────────────────┘ │
│                              │
│ ┌────────────────────────┐   │
│ │ Choose from all 53     │   │
│ └────────────────────────┘   │
├──────────────────────────────┤
│  Home      Hike     Register │
└──────────────────────────────┘
```

Permission not granted, or location still unknown:

```
┌──────────────────────────────┐
│ Location is off              │
│ Nearest peaks need location. │
│ The list below is A to Z,    │
│ not distance.                │
│ ┌────────────────────────┐   │
│ │ Turn on location       │   │
│ └────────────────────────┘   │
│ A to Z                       │
│ Blanca Peak        14,345 ft │
│ Capitol Peak       14,130 ft │
└──────────────────────────────┘
```

Tap a row. Bottom sheet, not a new activity:

```
┌──────────────────────────────┐
│ Longs Peak                   │
│ Front Range · 14,259 ft      │
│ ┌──────────┐ ┌─────────────┐ │
│ │ Summited │ │ Attempted   │ │
│ └──────────┘ └─────────────┘ │
│              Cancel          │
└──────────────────────────────┘
```

Save writes one `RegisterEntry`: mountain, summit flag 1 or 0, start time now, peak elevation from the catalog, and lat/lon when a fix exists. Then return to Home so the progress line updates. That is the whole hike flow for this version. A live track, distance, and a moving map are later work. The sheet is the product.

"Choose from all 53" opens the same list grouped by range. That replaces Manual Pick.

## Screen 3 — Log a past summit

**As-built.** `activity_add_bag.xml`, `AddBagActivity`. The form looks complete: range spinner, peak spinner, date, start, end, notes, proof image, Cancel, Add. `onCreate` only calls `setContentView`. Spinners have no adapter. Date, both times, proof, and Add are `TODO` methods. Cancel finishes the activity. A hiker can fill in nothing and cannot save.

**Target.**

```
┌──────────────────────────────┐
│ Log a past summit            │
├──────────────────────────────┤
│ Range          Front      ▾  │
│ Peak           Longs Peak ▾  │
│ Date           Jun 12, 2026  │
│ Start          3:40 AM       │
│ End            10:15 AM      │
│                              │
│ ( • ) Summited               │
│ (   ) Attempted              │
│                              │
│ Notes                        │
│ ┌──────────────────────────┐ │
│ │ Keyhole was icy          │ │
│ └──────────────────────────┘ │
│                              │
│ ┌────┐                       │
│ │img │  Add photo            │
│ └────┘                       │
│                              │
│ ┌──────────┐ ┌─────────────┐ │
│ │ Cancel   │ │ Save        │ │
│ └──────────┘ └─────────────┘ │
└──────────────────────────────┘
```

Range options come from `Mountains.getRanges()`. Peak options come from `getNamesInRange()`. Changing range resets the peak. Date and times use the platform pickers and write through `RegisterDate`. Save is enabled only when range, peak, and date are set. Start and end may stay empty. Photo uses the system photo picker and is copied into app storage. Do not request `READ_MEDIA_IMAGES` for this.

Validation message sits under the first empty required field: "Choose a peak" or "Choose a date". Save calls `RegisterEntry.createEntry()` and finishes. Home's `onResume` already reloads the stats.

## Screen 4 — Register

**As-built.** `activity_register.xml`, `RegisterActivity`. One `ListView` on `oldpaper`. Query is correct and ordered by start time. The row layout (`history_list_view.xml`) shows name, elevation, "Summited on:" or "Attempted on:", and a date. Nothing can insert a row, so the screen is an empty texture. The cursor and the database are never closed. Rows are not clickable.

**Target.**

```
┌──────────────────────────────┐
│ Register                  ⋮  │
├──────────────────────────────┤
│ 12 of 53 peaks               │
│                              │
│ Longs Peak         14,259 ft │
│ Summited · Jun 12, 2026      │
│ ───────────────────────────  │
│ Quandary Peak      14,265 ft │
│ Attempted · Aug 3, 2025      │
│                              │
├──────────────────────────────┤
│  Home      Hike     Register │
└──────────────────────────────┘
```

Empty:

```
┌──────────────────────────────┐
│ No summits yet               │
│ A hike or a past summit      │
│ shows up here.               │
│ ┌────────────────────────┐   │
│ │ Log a past summit      │   │
│ └────────────────────────┘   │
└──────────────────────────────┘
```

Tap a row for detail.

```
┌──────────────────────────────┐
│ Longs Peak                   │
│ Front Range · Boulder        │
│ 14,259 ft                    │
│                              │
│ Summited                     │
│ Jun 12, 2026                 │
│ 3:40 AM – 10:15 AM           │
│                              │
│ Notes                        │
│ Keyhole was icy              │
│                              │
│ ┌──────────────────────────┐ │
│ │          photo           │ │
│ └──────────────────────────┘ │
│                              │
│ Delete this entry            │
└──────────────────────────────┘
```

Delete asks for confirmation, calls `RegisterEntry.deleteEntry()`, and pops back. Sort stays chronological. A filter chip row (All / Summited / Attempted) can wait.

## Screen 5 — Settings

**As-built.** `SettingsActivity` extends the framework `PreferenceActivity` and loads only `pref_general.xml`, which is a single user-name field. `pref_ice.xml` (contact name, email, phone) and `pref_headers.xml` are unused because `isSimplePreferences()` always returns true and `onBuildHeaders()` is never overridden. Default ICE strings are placeholder jokes ("Jimmy Hoffa"). The name is never read by Home.

**Target.** One scroll, two groups. AndroidX Preference, not `android.preference`.

```
┌──────────────────────────────┐
│ Settings                     │
├──────────────────────────────┤
│ General                      │
│ User name          Peak B… ▸ │
│                              │
│ Emergency contact            │
│ Contact name            ▸    │
│ Email                   ▸    │
│ Phone                   ▸    │
│                              │
│ Shown only on this phone.    │
└──────────────────────────────┘
```

Empty defaults, not fictional people. Emergency contact is local only. Say that on the screen.

## Screen 6 — Leave No Trace

**As-built.** Works. `activity_leave_no_trace.xml` is a scroll of the seven principles plus a copyright block, 12dp black type, logo on top. Opened from the overflow menu.

**Target.** Same content. 16sp body, 22sp principle titles, 16dp padding, surface background, logo at a capped height. Keep the copyright and the link. This screen does not need a redesign beyond type and spacing.

## Screen 7 — About and license

**As-built.** Works. GNU logo, a short open-source paragraph, the GitHub URL, a GPL summary, "Have a safe and enjoyable hike!" Type is 12dp.

**Target.** Same content at 16sp, plus the version name from the build. Keep the GitHub link tappable.

## Screen 8 — Help

**As-built.** `HelpActivity` never calls `setContentView`. The menu item opens a blank window with the title "Register Help". There is no `activity_help.xml`.

**Target.** Remove the menu item. Home's empty state, Hike's location-off state, and Register's empty state replace it. If a help screen comes back later, it is four lines: start a hike, or log a past summit, then read it in the register. It is not a manual.

## Component map

| Screen | Layout | Code |
| --- | --- | --- |
| Home | `res/layout/activity_home.xml` | `activities/HomeActivity.kt` |
| Hike | `res/layout/activity_hike.xml`, `hike_list_view.xml` | `activities/HikeActivity.kt`, `utils/DeviceLocation.kt` |
| Log a past summit | `res/layout/activity_add_bag.xml` | `activities/AddBagActivity.kt` |
| Register | `res/layout/activity_register.xml`, `history_list_view.xml` | `activities/RegisterActivity.kt` |
| Settings | `res/xml/pref_general.xml`, `pref_ice.xml` | `activities/SettingsActivity.kt` |
| Leave No Trace | `res/layout/activity_leave_no_trace.xml` | `activities/LeaveNoTraceActivity.kt` |
| About | `res/layout/activity_license.xml` | `activities/LicenseActivity.kt` |
| Catalog | `res/xml/mountain_data.xml` | `utils/Mountains.kt` |
| Rows |  | `register/RegisterEntry.kt`, `register/Register.kt` |

## Do not carry forward

- Text on the topo map.
- A nearest-peaks header when location was never granted.
- Buttons whose click methods are empty.
- A Help item that opens a blank activity.
- Emergency-contact fields that cannot be opened, with joke defaults.
- `android.settings.SETTINGS` on `HomeActivity`'s intent filter in `AndroidManifest.xml`. That action is the system Settings intent. The launcher activity should only handle `MAIN` / `LAUNCHER`.
- Portrait lock, until a landscape pass is designed on purpose.
- 25dp list rows and dp type sizes.
