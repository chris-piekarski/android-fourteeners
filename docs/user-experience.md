# User Experience Documentation

The app uses the wireframe navigation: a bottom bar for Home, Hike, and Register, with Settings, Leave No Trace, and About in the overflow menu. Help is not a screen. The diagrams below are the journey. Layout details are in [wireframes.md](wireframes.md).

## Navigation Flow

The following diagram shows the screen navigation flow and user journey through the Android Fourteeners app:

```mermaid
graph TD
    A[App Launch] --> B[Home Screen]
    B --> C{User Choice}

    C -->|Start a hike| D[Hike]
    C -->|Log a past summit| E[Add]
    C -->|Register tab| F[Register]
    C -->|Menu| G[Overflow menu]

    G --> H[Settings]
    G --> J[About]
    G --> K[Leave No Trace]

    D --> L[Select a peak]
    L --> N[Summited or attempted]
    N --> B

    E --> O[Fill Form]
    O --> P[Select Peak]
    O --> Q[Set Date/Time]
    O --> R[Add Photo]
    O --> S[Add Notes]
    P & Q & R & S --> T[Save Entry]
    T --> B

    F --> U[View History]
    U --> V[Browse Entries]
    V --> B

    H --> W[General Settings]
    H --> X[ICE Settings]
    W & X --> B

    style A fill:#e1f5fe
    style B fill:#fff3e0
    style N fill:#c8e6c9
    style T fill:#c8e6c9
```

## Screen Features

### 1. Home
Progress out of 53, the last summit, and the two actions that are not already on the bottom bar.

```mermaid
graph LR
    subgraph "Home Screen Features"
        A[Progress Bar<br/>X/53 peaks]
        B[Statistics Display]
        C[Navigation Buttons]

        B --> B1[Total Unique Summits]
        B --> B2[Total Summit Count]
        B --> B3[Last Summit Name]

        C --> C1[Start a hike]
        C --> C2[Log a past summit]
    end
```

**Key Features:**
- Visual progress tracking (0-53 fourteeners)
- Quick stats at a glance
- Start a hike, and log a past summit
- Overflow menu for Settings, Leave No Trace, and About

### 2. Hike
A peak list. With a location fix it leads with the nearest peaks. Without one it lists all 53 by range.

```mermaid
graph TD
    subgraph "Hike flow"
        A[Location fix] --> B[Nearest peaks]
        A2[No fix] --> F[All 53 by range]
        B --> D[Tap a row]
        F --> D
        D --> G[Summited or attempted]
        G --> I[Save and return Home]
    end
```

**Key Features:**
- Nearest peaks when location is available
- The full catalog, grouped by range, from the same screen
- One save for a summit or an attempt
- No live track in this version

### 3. Log a past summit
For manually adding past summit attempts.

```mermaid
stateDiagram-v2
    [*] --> FormDisplay
    FormDisplay --> RangeSelection
    RangeSelection --> PeakSelection
    PeakSelection --> DatePicking
    DatePicking --> TimePicking
    TimePicking --> PhotoAdding
    PhotoAdding --> NotesEntry
    NotesEntry --> Validation
    Validation --> SaveEntry: Valid
    Validation --> FormDisplay: Invalid
    SaveEntry --> [*]
```

**Key Features:**
- Mountain range filtering
- Peak selection from dropdown
- Date and time pickers
- Photo proof upload
- Notes field for details
- Form validation

### 4. Register
Summit history in chronological order. A row opens the detail screen, which can delete the entry.

```mermaid
graph TD
    subgraph "Register Display"
        A[SummitRepository] --> C[Register list]
        C --> D[Entry Items]

        D --> E[Peak Name]
        D --> F[Elevation]
        D --> G[Summit Status]
        D --> H[Date/Time]

        G --> G1[✓ Summited]
        G --> G2[⚠ Attempted]
    end
```

**Key Features:**
- Chronologically sorted entries
- Summit vs attempt distinction
- Formatted date display
- Mountain details per entry

### 5. Settings
The user name Home shows, and the emergency contact stored on this phone.

```mermaid
graph LR
    subgraph "Settings Structure"
        A[Settings Root] --> B[General]
        A --> C[ICE Info]

        B --> B1[User Name]

        C --> C1[Contact Name]
        C --> C2[Contact Email]
        C --> C3[Contact Phone]
    end
```

**Key Features:**
- User name, read by Home
- In Case of Emergency (ICE) contact info
- One preference screen, stored on this phone

## User Journey Scenarios

### Scenario 1: First Time User
```mermaid
journey
    title First Time User Journey
    section Setup
      Open App: 5: User
      View Empty Stats: 3: User
      Navigate to Settings: 5: User
      Add ICE Info: 5: User
    section First Summit
      Start a hike: 5: User
      GPS Detects Location: 5: System
      Select a peak: 5: User
      Mark summited or attempted: 5: User
      Return Home: 5: User
    section Review
      View Updated Stats: 5: User
      Check Register: 5: User
      See First Entry: 5: User
```

### Scenario 2: Experienced User Adding Past Summits
```mermaid
journey
    title Adding Historical Summits
    section Navigate
      Open App: 5: User
      Log a past summit: 5: User
    section Data Entry
      Select Range: 5: User
      Choose Peak: 5: User
      Set Date: 4: User
      Set Times: 4: User
      Add Photo: 3: User
      Write Notes: 4: User
    section Complete
      Save Entry: 5: User
      View Updated Progress: 5: User
```

## Accessibility Features

```mermaid
mindmap
  root((Accessibility))
    Visual
      High contrast text
      Large touch targets
      Clear icons
    Navigation
      Hardware back button
      Consistent menu placement
      Predictable navigation
    Data Entry
      Date/time pickers
      Dropdown menus
      Photo selection
    Feedback
      Toast messages
      Progress indicators
      Success confirmations
```

## Error Handling

```mermaid
graph TD
    A[User Action] --> B{Validation}
    B -->|Valid| C[Process Action]
    B -->|Invalid| D[Show Error]

    C --> E{Success?}
    E -->|Yes| F[Show Success Toast]
    E -->|No| G[Show Error Toast]

    D --> H[Highlight Field]
    G --> I[Log Error]

    F --> J[Update UI]
    H --> A
    I --> A
```

## Performance Considerations

- **Location**: Updates run on a background thread and stop when the hike screen is gone
- **Database**: `SummitRepository` reads and writes off the main thread
- **Image Handling**: Summit photos are sampled down before display
- **Lists**: Register and Hike use a RecyclerView

## Later product work

1. **Live hike**: Start time, moving distance, and an end time
2. **Offline maps**: A map of the route
3. **Weather**: Conditions at the trailhead
4. **Register filters**: Summited and attempted
5. **Social features**: Share summits, compare with friends
6. **Achievements**: Gamification elements
7. **Trail conditions**: Community-sourced updates
