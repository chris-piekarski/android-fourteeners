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

`Mountains` is a test wrapper around `PeakCatalog`. Screens use the catalog from the app container. Home reads the settings user name from preferences when it resumes.

The build targets Android API 36 with Gradle 8.13, Android Gradle Plugin 8.13.2, and Kotlin 2.2.21. Screen layout is in [wireframes.md](wireframes.md). The table is described in [database-schema.md](database-schema.md).
