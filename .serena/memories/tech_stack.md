# Technical Stack

## Language & Platform
- **Language**: Kotlin 1.9.0
- **Platform**: Android
- **Min SDK**: 26 (Android 8.0)
- **Target SDK**: 34 (Android 14)
- **Compile SDK**: 34
- **Java Version**: 17
- **Kotlin JVM Target**: 17

## Build System
- **Gradle**: 8.11.1
- **Android Gradle Plugin**: 8.11.1
- **Build Config**: Enabled
- **View Binding**: Enabled

## Key Dependencies

### Fossify & UI
- fossify-commons: 5.0.0
- indicator-fast-scroll: c7873f7168
- autofit-text-view: 0.2.1

### Phone & Location
- libphonenumber: 9.0.13
- geocoder: 3.13

### Event Bus
- eventbus: 3.3.1

### Serialization
- kotlinx-serialization-json: 1.4.1

### Dependency Injection
- Hilt: 2.52 (Currently disabled due to Kotlin 2.1.0 compatibility issues)
- Note: Code uses singleton pattern with getInstance() instead

## Testing Dependencies

### Unit Testing
- JUnit: 4.13.2
- Mockito Core: 5.8.0
- Mockito Kotlin: 5.2.1
- MockK: 1.13.8
- Robolectric: 4.11.1
- Truth: 1.4.0
- Coroutines Test: 1.8.0
- Arch Core Testing: 2.2.0

### Android Instrumented Testing
- AndroidX Test JUnit: 1.1.5
- Espresso Core: 3.5.1
- Espresso Intents: 3.5.1
- Espresso Contrib: 3.5.1
- Test Rules: 1.5.0
- Test Runner: 1.5.2
- Mockito Android: 5.8.0

## Code Quality
- **Detekt**: 1.23.8
- **Detekt Compose**: 0.4.27
- **Proguard**: Enabled for release builds

## Architecture Patterns
- Clean Architecture
- MVVM (Model-View-ViewModel)
- Repository Pattern (for data management)
- Singleton Pattern (for managers like EmergencyManager, SecurityManager)
- Listener/Observer Pattern (for emergency events)
