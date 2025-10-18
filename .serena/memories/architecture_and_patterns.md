# Architecture and Design Patterns

## Overall Architecture
Super Emergency Dialer follows **Clean Architecture** principles with clear separation of concerns.

## Architecture Layers

### 1. Presentation Layer
- **Activities**: UI controllers (MainActivity, CallActivity, SettingsActivity, etc.)
- **Fragments**: Reusable UI components (ContactsFragment, RecentsFragment, FavoritesFragment)
- **Adapters**: RecyclerView adapters for lists
- **Dialogs**: Custom dialog implementations

### 2. Domain Layer
- **Use Cases**: Implemented within managers (EmergencyManager, SecurityManager)
- **Business Logic**: Emergency calling, security validation, permission handling
- **Models**: Data classes representing domain entities

### 3. Data Layer
- **Config**: SharedPreferences wrapper for settings
- **EncryptedPreferencesHelper**: Secure data storage
- **Extensions**: Kotlin extensions for data manipulation

## Design Patterns Used

### Singleton Pattern
Used extensively for manager classes to ensure single instance:
- **EmergencyManager**: `getInstance(context)`
- **SecurityManager**: Singleton instance
- **CallManager**: Single call state manager

**Implementation Pattern:**
```kotlin
companion object {
    @Volatile
    private var INSTANCE: ClassName? = null
    
    fun getInstance(context: Context): ClassName {
        return INSTANCE ?: synchronized(this) {
            INSTANCE ?: ClassName(context.applicationContext).also { 
                INSTANCE = it 
            }
        }
    }
}
```

### Observer/Listener Pattern
Used for event communication:
- **EmergencyListener**: Emergency event notifications
- **RefreshItemsListener**: UI refresh notifications
- **RemoveSpeedDialListener**: Speed dial removal events

**Implementation:**
```kotlin
interface EmergencyListener {
    fun onEmergencyStarted()
    fun onEmergencyContactCalled(contact: String, index: Int, total: Int)
    fun onEmergencyCompleted()
    fun onEmergencyTimeout(contact: String)
}

private val emergencyListeners = mutableSetOf<EmergencyListener>()
```

### Repository Pattern
Implied through helper classes:
- **RecentsHelper**: Call history data management
- **Config**: Settings repository
- **CallContactHelper**: Contact data access

### MVVM Pattern (Partial)
- Activities/Fragments act as View layer
- Managers act as ViewModel-like layer
- SharedPreferences/Helpers act as Model layer
- Note: No formal ViewModel classes, but pattern is followed

### Factory Pattern
- **Companion objects** with factory methods for creating instances
- Used in dialogs and activities

### Builder Pattern (Android-specific)
- Used implicitly through Android Intent builders
- Notification builders in CallNotificationManager

### Extension Functions Pattern
Kotlin extensions used to add functionality without inheritance:
- **Context extensions**: Context.kt
- **Call extensions**: Call.kt
- **View extensions**: View.kt
- **Activity extensions**: Activity.kt

### Dependency Injection (Manual)
- Hilt framework files exist but are disabled (.disabled files)
- Currently using manual DI with getInstance() pattern
- Reason: Kotlin 2.1.0 compatibility issues with Hilt

## Key Architectural Components

### EmergencyManager
**Responsibilities:**
- Emergency contact management
- Round-robin calling logic
- Timeout handling
- Emergency event coordination

**Pattern:** Singleton with Observer pattern for listeners

### SecurityManager
**Responsibilities:**
- Phone number validation
- SMS command authorization
- Rate limiting enforcement
- Audit logging coordination

**Pattern:** Singleton with delegation to validators and limiters

### CallManager
**Responsibilities:**
- Call state management
- Conference call handling
- Call audio routing

**Pattern:** Singleton with Android Telecom API integration

### PermissionManager
**Responsibilities:**
- Runtime permission requests
- Permission status checking
- Permission rationale display

**Pattern:** Helper class with context-based operations

## Threading Model

### Main Thread
- UI operations
- Activity/Fragment lifecycle

### Background Thread
- Database operations (if any)
- Network calls (location sharing, SMS sending)
- File I/O operations

### Handler & Looper
- Used for delayed operations (timeouts)
- Emergency timeout handling in EmergencyManager

### Coroutines (Partial Usage)
- Test dependencies include coroutines-test
- Some async operations may use coroutines
- Handler/Looper still primary async mechanism

## State Management

### SharedPreferences
- User settings and preferences
- Emergency configuration
- Security settings

### EncryptedPreferencesHelper
- Sensitive data (emergency contacts, authorized numbers)
- PIN/password storage
- Security-critical configuration

### In-Memory State
- AtomicBoolean/AtomicInteger for thread-safe state
- Used in EmergencyManager for active emergency state
- Current call references

## Event Communication

### EventBus (GreenRobot)
- Dependency included: eventbus:3.3.1
- Used for decoupled component communication
- Event models in models/Events.kt

### Direct Callbacks
- Listener interfaces for tight coupling scenarios
- Activity result callbacks

## Data Flow

### Emergency Call Flow
1. User presses emergency button (CallActivity)
2. EmergencyManager.startEmergency() called
3. SecurityManager validates if enabled
4. First emergency contact retrieved from Config
5. Call initiated via CallManager
6. EmergencyListener notified
7. Timeout handler set up
8. If timeout: next contact in round-robin

### SMS Command Flow
1. SMS received by SmsCommandReceiver
2. SecurityManager.validateCommand() called
3. PhoneNumberValidator checks sender
4. SmsRateLimiter checks rate limit
5. CommandAuditLogger logs attempt
6. If valid: command executed
7. Response sent if configured

## Testing Architecture

### Unit Tests (JVM)
- Mockito/MockK for mocking
- Robolectric for Android framework
- Truth for assertions
- Coroutines Test for async testing

### Integration Tests
- Real component interaction
- Shared preferences tested with real implementation
- Security workflow end-to-end

### UI Tests (Instrumented)
- Espresso for UI interaction
- AndroidX Test framework
- Custom HiltTestRunner (prepared for Hilt)

## Future Architecture Considerations

### Planned Improvements
- Hilt dependency injection when Kotlin 2.1.0 compatible
- ViewModel classes for better MVVM
- Room database for audit logs and call history
- Coroutines for all async operations
- WorkManager for background tasks

### Current Limitations
- Manual dependency injection increases coupling
- No formal ViewModel layer
- SharedPreferences not ideal for complex data
- Limited reactive programming (no Flow/LiveData extensively)

## Design Principles Applied

### SOLID Principles
- **Single Responsibility**: Each manager has one primary responsibility
- **Open/Closed**: Extensions used for adding functionality
- **Liskov Substitution**: Interfaces allow substitution
- **Interface Segregation**: Small, focused interfaces
- **Dependency Inversion**: Depends on abstractions (interfaces)

### DRY (Don't Repeat Yourself)
- Extension functions reduce code duplication
- Helper classes centralize common logic
- Base classes for common activity functionality (SimpleActivity)

### KISS (Keep It Simple)
- Direct implementations without over-engineering
- Clear, readable code
- Minimal abstraction layers

### YAGNI (You Aren't Gonna Need It)
- No speculative features
- Build what's needed for emergency dialer
- Incremental feature addition
