# System Architecture

`MainActivity` hosts one navigation graph. Home, Hike, and Register are the bottom-bar destinations. Log a past summit, entry detail, Settings, Leave No Trace, and About are pushed on top of that bar and hide it.

Each data screen has a ViewModel. The ViewModels call `SummitRepository` and `PeakCatalog`, which `SummitRegister.container` creates once. Room opens the `summit_register` database. `LocationSource` is created for the hike screen and stopped when that ViewModel is cleared.

```mermaid
graph TB
    subgraph "Screens"
        MAIN[MainActivity]
        HOME[HomeFragment]
        HIKE[HikeFragment]
        ADD[AddSummitFragment]
        REG[RegisterFragment]
        DETAIL[DetailFragment]
    end

    subgraph "ViewModels"
        HVM[HomeViewModel]
        KVM[HikeViewModel]
        AVM[AddSummitViewModel]
        RVM[RegisterViewModel]
        DVM[DetailViewModel]
    end

    subgraph "Data"
        REPO[SummitRepository]
        CAT[PeakCatalog]
        LOC[LocationSource]
        ROOM[Room register table]
        XML[mountain_data.xml]
    end

    MAIN --> HOME
    MAIN --> HIKE
    MAIN --> REG
    HOME --> HVM
    HIKE --> KVM
    ADD --> AVM
    REG --> RVM
    DETAIL --> DVM
    HVM --> REPO
    KVM --> REPO
    KVM --> CAT
    KVM --> LOC
    AVM --> REPO
    AVM --> CAT
    RVM --> REPO
    DVM --> REPO
    DVM --> CAT
    REPO --> ROOM
    CAT --> XML
```

A summit flag of 1 counts toward the 53. An attempt is stored with flag 0 and does not. Add requires a peak and a date before it calls `save`. A chosen photo is copied into app storage and saved as `proof`. Hike asks for location and, without a fix, shows the catalog A to Z instead of calling that list the nearest peaks.

Screens use `PeakCatalog` from the app container. Home reads the settings user name from preferences when it resumes.

Weather is a bottom-bar destination. `WeatherRepository` reads the Room cache. `WeatherSync` is the only writer, and it runs when a connection exists: the nearby range first, then the other ranges. A watch the hiker arms for the day keeps a foreground check alive and posts lightning, alert, and forecast-change notifications from that cache. The screen layout for it is in [weather.md](weather.md).

The map screen reads a USGS topo MBTiles file with MapLibre. `app/src/main/assets/maps/fourteeners-overview.mbtiles` is always copied onto the phone and used until a closer file for that range has been saved. Hike and a peak’s weather page open the map. Google Maps and AllTrails open from that screen for the selected peak. The route line waits on a hike that stores its points.

The build targets Android API 36 with Gradle 8.13, Android Gradle Plugin 8.13.2, and Kotlin 2.2.21. Screen layout is in [wireframes.md](wireframes.md). The table is described in [database-schema.md](database-schema.md).
