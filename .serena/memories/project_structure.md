# Project Structure

## Root Directory Layout
```
super-emergency-dialer/
├── app/                          # Main application module
├── build/                        # Build outputs (gitignored)
├── .gradle/                      # Gradle cache (gitignored)
├── gradle/                       # Gradle wrapper files
├── scripts/                      # Build and test scripts
│   └── test-runner.sh           # Comprehensive test automation
├── fastlane/                     # Fastlane automation
├── graphics/                     # App graphics and icons
├── .github/                      # GitHub workflows and templates
├── .serena/                      # Serena IDE config
├── .claude/                      # Claude Code config
├── .fossify/                     # Fossify-specific files
├── build.gradle.kts             # Root build config
├── settings.gradle.kts          # Gradle settings
├── gradle.properties            # Gradle properties
├── detekt.yml                   # Detekt configuration
├── lint.xml                     # Android Lint configuration
├── .editorconfig                # Editor configuration
├── EMERGENCY_DIALER_PRD.md      # Product requirements
├── IMPLEMENTATION_SUMMARY.md    # Implementation summary
├── TESTING_GUIDE.md             # Testing documentation
├── README.md                    # Project readme
└── quick_build.sh               # Quick build script
```

## App Module Structure
```
app/
├── src/
│   ├── main/
│   │   ├── kotlin/org/superemergency/dialer/
│   │   │   ├── activities/           # UI Activities
│   │   │   │   ├── MainActivity.kt
│   │   │   │   ├── CallActivity.kt
│   │   │   │   ├── SettingsActivity.kt
│   │   │   │   ├── EmergencySettingsActivity.kt
│   │   │   │   └── ...
│   │   │   ├── fragments/            # UI Fragments
│   │   │   │   ├── ContactsFragment.kt
│   │   │   │   ├── RecentsFragment.kt
│   │   │   │   ├── FavoritesFragment.kt
│   │   │   │   └── MyViewPagerFragment.kt
│   │   │   ├── emergency/            # Emergency functionality
│   │   │   │   └── EmergencyManager.kt
│   │   │   ├── security/             # Security features
│   │   │   │   ├── SecurityManager.kt
│   │   │   │   ├── PhoneNumberValidator.kt
│   │   │   │   ├── SmsRateLimiter.kt
│   │   │   │   ├── CommandAuditLogger.kt
│   │   │   │   ├── EncryptedPreferencesHelper.kt
│   │   │   │   └── PinInputDialog.kt
│   │   │   ├── services/             # Android Services
│   │   │   │   ├── CallService.kt
│   │   │   │   ├── LocationService.kt
│   │   │   │   └── SimpleCallScreeningService.kt
│   │   │   ├── helpers/              # Helper classes
│   │   │   │   ├── CallManager.kt
│   │   │   │   ├── Config.kt
│   │   │   │   ├── Constants.kt
│   │   │   │   ├── RecentsHelper.kt
│   │   │   │   └── ...
│   │   │   ├── models/               # Data models
│   │   │   │   ├── CallContact.kt
│   │   │   │   ├── RecentCall.kt
│   │   │   │   ├── SpeedDial.kt
│   │   │   │   └── ...
│   │   │   ├── adapters/             # RecyclerView adapters
│   │   │   ├── dialogs/              # Custom dialogs
│   │   │   ├── extensions/           # Kotlin extensions
│   │   │   ├── receivers/            # Broadcast receivers
│   │   │   │   ├── SmsCommandReceiver.kt
│   │   │   │   └── CallActionReceiver.kt
│   │   │   ├── permissions/          # Permission handling
│   │   │   │   └── PermissionManager.kt
│   │   │   ├── widget/               # Home screen widgets
│   │   │   │   └── EmergencyWidgetProvider.kt
│   │   │   ├── tiles/                # Quick settings tiles
│   │   │   │   └── EmergencyTileService.kt
│   │   │   ├── interfaces/           # Interfaces
│   │   │   ├── di/                   # Dependency injection (disabled)
│   │   │   │   ├── SecurityModule.kt.disabled
│   │   │   │   └── CoreModule.kt.disabled
│   │   │   └── SuperEmergencyApplication.kt
│   │   ├── res/                      # Resources
│   │   │   ├── layout/               # XML layouts
│   │   │   ├── drawable/             # Images and icons
│   │   │   ├── values/               # Strings, colors, themes
│   │   │   └── xml/                  # Widget and preference XML
│   │   └── AndroidManifest.xml       # App manifest
│   ├── test/                         # Unit tests (JVM)
│   │   └── kotlin/org/superemergency/dialer/
│   │       ├── security/
│   │       │   ├── SecurityManagerTest.kt
│   │       │   ├── PhoneNumberValidatorTest.kt
│   │       │   └── SmsRateLimiterTest.kt
│   │       ├── integration/
│   │       │   ├── SecurityIntegrationTest.kt
│   │       │   └── EmergencyWorkflowTest.kt
│   │       └── TestRunner.kt
│   └── androidTest/                  # Instrumented tests
│       └── kotlin/org/superemergency/dialer/
│           ├── ui/
│           │   ├── MainActivityUITest.kt
│           │   ├── DialpadActivityUITest.kt
│           │   └── EmergencyFeaturesUITest.kt
│           ├── security/
│           │   └── SecurityInstrumentedTest.kt
│           └── HiltTestRunner.kt
├── build.gradle.kts                  # App module build config
├── proguard-rules.pro               # ProGuard rules
└── lint-baseline.xml                # Lint baseline
```

## Key Architecture Components

### Activities Layer
- User-facing screens
- Lifecycle management
- Navigation and intents

### Fragments Layer
- Reusable UI components
- ViewPager tabs
- Contact lists and call history

### Emergency Layer
- EmergencyManager: Core emergency calling logic
- Round-robin calling with timeouts
- Emergency contact management

### Security Layer
- SecurityManager: Central security coordination
- PhoneNumberValidator: Phone number validation
- SmsRateLimiter: Rate limiting for SMS commands
- CommandAuditLogger: Security event logging
- EncryptedPreferencesHelper: Secure storage

### Services Layer
- CallService: Manages phone calls
- LocationService: Location tracking and sharing
- SimpleCallScreeningService: Call screening

### Helpers Layer
- Config: SharedPreferences wrapper
- CallManager: Call state management
- Constants: App-wide constants

### Models Layer
- Data classes for app entities
- No business logic (pure data)

## Build Outputs
```
app/build/
├── outputs/
│   ├── apk/                     # Built APK files
│   │   ├── core/
│   │   ├── foss/
│   │   └── gplay/
│   └── logs/                    # Build logs
└── intermediates/               # Intermediate build files
```

## Configuration Files

### Build System
- `build.gradle.kts`: Main build configuration
- `gradle.properties`: Gradle properties and versioning
- `settings.gradle.kts`: Project settings
- `gradle/libs.versions.toml`: Version catalog

### Code Quality
- `detekt.yml`: Static analysis rules
- `lint.xml`: Android Lint configuration
- `.editorconfig`: Editor settings

### Documentation
- `EMERGENCY_DIALER_PRD.md`: Product requirements
- `TESTING_GUIDE.md`: Testing documentation
- `IMPLEMENTATION_SUMMARY.md`: Implementation overview
- `CONTRIBUTING.md`: Contribution guidelines
