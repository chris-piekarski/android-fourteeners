# UML Class Diagrams

Screens use these types. `MainActivity` hosts the fragments and does not own summit data.

```mermaid
classDiagram
    class SummitRegister {
        +container: AppContainer
    }
    class AppContainer {
        +catalog: PeakCatalog
        +repository: SummitRepository
        +newLocationSource()
    }
    class PeakCatalog {
        +ranges()
        +namesInRange(range)
        +peak(name, range)
        +nearest(location, limit)
    }
    class SummitRepository {
        +save(draft)
        +progress()
        +records()
        +detail(id)
        +delete(id)
    }
    class HomeViewModel
    class HikeViewModel
    class AddSummitViewModel
    class RegisterViewModel
    class DetailViewModel

    SummitRegister --> AppContainer
    AppContainer --> PeakCatalog
    AppContainer --> SummitRepository
    HomeViewModel --> SummitRepository
    HikeViewModel --> SummitRepository
    HikeViewModel --> PeakCatalog
    AddSummitViewModel --> SummitRepository
    AddSummitViewModel --> PeakCatalog
    RegisterViewModel --> SummitRepository
    DetailViewModel --> SummitRepository
    DetailViewModel --> PeakCatalog
```

`HomeFragment`, `HikeFragment`, `RegisterFragment`, and `AddSummitFragment` render those ViewModels. `DetailFragment` loads one row and can delete it. Settings, Leave No Trace, and About are static screens. Layout is in [wireframes.md](wireframes.md).
