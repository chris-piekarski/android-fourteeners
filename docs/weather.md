# Weather

Weather is a bottom-bar destination, next to Home, Hike, and Register. The phone keeps the forecast, the radar loop, and the lightning strikes. The screens read that cache. A connection refreshes it. Notifications are raised on the phone from what the cache just learned. There is no weather server of our own.

The catalog stores a summit coordinate and elevation, not a trailhead. Elbert is `39.11807, -106.445417` at 14,433 ft. Forecasts are for that summit point and are labeled with the elevation. Radar and lightning cover the range around those summits. A separate trailhead coordinate can be added later. It does not block this feature.

## What the hiker sees

The Weather tab opens on the range nearest the last fix. With no fix it opens on the last range the hiker viewed.

The range screen is one row per peak:

- Turnaround: the first hour in the saved hourly forecast when the chance of storms jumps, for example "Off the summit by 11am."
- Wind: the strongest gust in the hours they would be up high.
- Lightning: the nearest saved strike, its distance, and how many minutes old it was at the last check.
- A freshness line: "Saved at 5:12am."

A peak opens four blocks, each with its own saved time:

1. **Hourly** through tomorrow. Temperature, wind, gust, sky, and chance of precipitation. This is the block the turnaround line comes from.
2. **10-day outlook.** Daily high, low, wind, and precipitation chance. Days that come from the National Weather Service are labeled as the forecast. Days past that, through day 10, are labeled as the model outlook.
3. **Radar.** A loop of the frames saved for this range. The newest frame's clock time is the title. The loop plays from the phone.
4. **Lightning.** Strikes saved for this range, nearest first. Each strike shows distance to the summit and age at the last download.

Empty and stale states are the screen, not an error toast:

- Nothing saved: "No forecast saved for the Sawatch. It downloads when this phone has service."
- Lightning older than 30 minutes: "Last strikes we could download." It does not say the sky is clear, and it does not say a storm is overhead.
- Radar: the frame time is the whole caption.
- Hourly older than 6 hours: "Too old to trust for afternoon storms."

Hike keeps a single line for the selected peak, from the same cache: the turnaround, or the nearest strike when one is inside the watch radius. Hike does not fetch weather itself.

## Notifications

Notifications are local. The phone asks the sources, compares the result with the cache, and posts a notification when the decision changed. A refresh that changed nothing is silent.

The hiker arms a watch from the range screen: "Watch the Sawatch today." The watch lasts until the end of that local day, or until they turn it off. Arming the watch asks for notification permission. The watch is the only way lightning notifications run.

Three channels:

| Channel | When it fires | Priority |
| --- | --- | --- |
| Lightning | A new strike is inside 30 km of a watched summit, or inside 20 km of the phone's last fix. The same strike is never posted twice. A closer strike inside 15 km posts again even if a notice went out in the last 10 minutes. Otherwise at most one lightning notice per 10 minutes. | High, sound |
| Weather alerts | A new National Weather Service watch or warning covers a watched summit. | High, sound |
| Forecast changes | The turnaround hour moves earlier by an hour or more, or the summit gust crosses 40 mph during the hike hours, or it falls back under 40 mph. | Default, no sound |

While a watch is armed and the phone can reach the network, an ongoing notification stays up: "Watching the Sawatch · checked 2 min ago." That notification is the Android foreground service that lets the check keep running. Tapping it opens Weather. When the radio is gone, the same notification reads "No service · forecast saved at 5:12am" and lightning checks pause. A strike that happens with no signal cannot be announced until the phone connects again.

There is no daily "forecast updated" notice. The forecast-changes channel is the update notice, and it fires only when the turnaround or the wind gate moved.

## Cache

Room stays `summit_register`, moving from version 2 to version 3. `MIGRATION_2_3` creates the weather tables and does not touch `register`.

| Table | Keeps |
| --- | --- |
| `weather_forecast` | One row per peak and product (`hourly` or `daily`). Payload, source, `fetchedAt`. |
| `weather_alert` | NWS alerts last seen for a peak, with the alert id so a repeat fetch does not notify again. |
| `lightning_strike` | Flash id, lat, lon, time, energy, range. The flash id is how a strike is notified once. |
| `radar_frame` | Range, frame time, and the file name under `filesDir/radar/`. |
| `weather_watch` | Armed range, radius in km, armed-until, enabled. |

Radar images live in `filesDir`, not in SQLite. The table points at the files. Frames older than 3 hours are deleted. Lightning rows older than 6 hours are deleted. Forecasts are replaced in place on each successful fetch.

`PeakCatalog` builds a range box from its summit coordinates plus a 25 km margin. That box is the radar extent and the lightning query. No hand-entered boxes.

## When the network is up

`WeatherSync` runs only while a connection exists. The order is fixed:

1. Lightning for the current range. This is first because it expires in minutes.
2. The radar loop for that range.
3. Hourly, then the 10-day outlook, then NWS alerts, for every peak in that range.
4. Hourly, 10-day, and alerts for the other ranges. Their radar and lightning wait until the nearby range is fresh.

The current range is the range of the nearest summit when there is a fix. With no fix, it is the range on screen, then the last watched range. A fix that moves into a different range starts the list over at step 1 for the new range.

Opening Weather or a peak schedules a sync. It does not block the screen. The screen paints the cache it already has, then repaints when the sync writes.

## Sources

Each source is an interface. The cache does not care which host answered.

| Product | Source | Notes |
| --- | --- | --- |
| Hourly, and NWS alerts | `api.weather.gov` | Official forecast. The request sends a User-Agent, which that API requires. Public domain. About seven days of forecast. |
| 10-day outlook | Open-Meteo, with the summit elevation | Daily values through day 10. Labeled "model outlook" past the NWS days. |
| Lightning | GOES Geostationary Lightning Mapper, queried as GeoJSON for the range box | Total lightning, in cloud and cloud to ground. The first client is LibreWXR's `/v2/lightning` box query, which serves NOAA GLM. Attribution on the lightning block: "NOAA GOES-R Geostationary Lightning Mapper." |
| Radar | The same LibreWXR host, RainViewer-style frame list, images for the range box only | A short loop of past frames, saved as files. Attribution on the radar block. CC-BY-4.0 for that host's packaging. The underlying radar is NOAA. |

If a host is down, the sync skips that product and leaves the previous cache. The screen keeps showing the saved copy and its time. `LightningSource` and `RadarSource` are the seams if that host has to be replaced.

## How a check runs

- **App in the foreground.** `WeatherSync` runs on the schedule above. No service.
- **Watch armed.** A foreground service, type `dataSync`, posts the ongoing notification and checks lightning every 2 minutes, then the rest of the order. The hiker started this by arming the watch.
- **Watch off, app in the background.** No poll. The next open refreshes. Forecast-change notices are not worth a background poll. Lightning is, and lightning requires the watch.

Android will not deliver minute-by-minute work from a sleeping app. The ongoing notification is the honest way to keep a lightning watch alive for a hike day. The service stops at the end of the local day and when the hiker turns the watch off.

## Where it sits in the app

`SummitRegister.container` gains a `WeatherRepository` and a `WeatherSync`. Screens keep the same shape they have now: a ViewModel reads the repository, the fragment draws state.

- `WeatherFragment` is the new bottom-bar destination.
- `WeatherViewModel` exposes the range list, the peak detail, and the watch toggle.
- `HikeViewModel` reads one `WeatherSummary` for the selected peak. It does not call the network.
- `WeatherSync` is the only writer of the weather tables, aside from deletion of expired rows.

The register, summit saves, and the peak catalog stay as they are.

## Build order

1. **Cache and the tab.** Room version 3, hourly and 10-day for one range, the Weather destination, freshness lines, empty states. Hike shows the turnaround line from that cache.
2. **The rest of the state.** Range priority, then the other ranges, when a connection exists.
3. **Lightning.** Range-box query, the strike list, the 30-minute stale label.
4. **Radar.** Frame download for the current range, loop from `filesDir`.
5. **Watch and notifications.** Permission, the three channels, the foreground service, strike-once delivery, forecast-change rules.

Each step is usable before the next one. Notifications come after the cache can tell a new strike from an old one.

## Tests

- A forecast with no network draws the saved hourly block and its saved time.
- A missing cache draws the empty line and does not throw.
- Lightning older than 30 minutes is the stale label.
- Sync order for a fix in the Sawatch is Sawatch lightning, Sawatch radar, Sawatch forecasts, then other ranges' forecasts.
- A strike id already in the cache does not post a second lightning notification.
- A new strike inside 30 km of a watched summit does.
- A turnaround that moves earlier by an hour posts one forecast-change notification. A temperature change of one degree does not.
- `MIGRATION_2_3` keeps an existing `register` row.

## Left out

- A weather backend, push messages, or an account.
- Live radar that the screen waits on.
- A lightning notice with no signal. The watch says the check has paused.
- Trailhead coordinates. Summit elevation labels the forecast until those exist.
- Calling a cached strike map "all clear."
