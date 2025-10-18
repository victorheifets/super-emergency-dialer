# Suggested Commands for Super Emergency Dialer

## Build Commands

### Quick Build (Debug)
```bash
./quick_build.sh
```
Builds debug APK with parallel execution and logs output.

### Standard Gradle Builds
```bash
# Build debug APK (core variant)
./gradlew assembleCoreDebug

# Build all variants
./gradlew assemble

# Build release (requires signing config)
./gradlew assembleCoreRelease

# Build specific variant
./gradlew assembleFossDebug
./gradlew assembleGplayRelease

# Clean build
./gradlew clean

# Clean and build
./gradlew clean assembleCoreDebug
```

### Build Options
```bash
# No daemon (for CI or one-off builds)
./gradlew assembleCoreDebug --no-daemon

# Parallel execution
./gradlew assembleCoreDebug --parallel

# Continue on failure
./gradlew assembleCoreDebug --continue

# Stack trace for errors
./gradlew assembleCoreDebug --stacktrace
```

## Testing Commands

### Comprehensive Test Suite
```bash
# Run all tests with automation script
./scripts/test-runner.sh
```

### Unit Tests
```bash
# All unit tests
./gradlew testDebugUnitTest

# Specific variant
./gradlew testCoreDebugUnitTest

# Test with coverage
./gradlew testDebugUnitTest jacocoTestReport
```

### Instrumented/UI Tests
```bash
# All instrumented tests (requires device/emulator)
./gradlew connectedAndroidTest

# Specific variant
./gradlew connectedCoreDebugAndroidTest

# Run specific test class
./gradlew connectedAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=org.superemergency.dialer.ui.MainActivityUITest
```

### Test Execution Notes
- Instrumented tests require connected Android device or emulator
- Start emulator: `emulator -avd <avd_name>`
- Check connected devices: `adb devices`

## Code Quality Commands

### Detekt (Static Analysis)
```bash
# Run detekt
./gradlew detekt

# Generate detekt baseline
./gradlew detektBaseline

# Run with auto-correction (if available)
./gradlew detekt --auto-correct
```

### Lint
```bash
# Run Android lint
./gradlew lint

# Lint for specific variant
./gradlew lintCoreDebug

# Generate lint baseline
./gradlew lintBaseline
```

## Installation Commands

```bash
# Install debug build to device
./gradlew installCoreDebug

# Uninstall from device
./gradlew uninstallCoreDebug

# Install and run
./gradlew installCoreDebug && adb shell am start -n org.superemergency.dialer.debug/.activities.MainActivity
```

## Dependency Commands

```bash
# Check for dependency updates
./gradlew dependencyUpdates

# Show dependency tree
./gradlew dependencies

# Show project dependencies
./gradlew app:dependencies
```

## Utility Commands (macOS/Darwin)

```bash
# List files
ls -la

# Find files
find . -name "*.kt"

# Search in files (grep)
grep -r "EmergencyManager" app/src/

# Git status
git status

# Git diff
git diff

# Create branch
git checkout -b feature/branch-name

# View recent commits
git log --oneline -10
```

## APK Location After Build
```
app/build/outputs/apk/core/debug/super-emergency-dialer-52-core-debug.apk
app/build/outputs/apk/foss/release/super-emergency-dialer-52-foss-release.apk
```

## Troubleshooting Commands

```bash
# Clean Gradle cache
./gradlew clean --no-daemon
rm -rf .gradle build

# Kill Gradle daemon
./gradlew --stop

# Clear ADB issues
adb kill-server && adb start-server

# Check device logs
adb logcat | grep "EmergencyManager"

# Clear app data on device
adb shell pm clear org.superemergency.dialer.debug
```

## Fastlane (if configured)
```bash
# Deploy to Play Store (if configured)
fastlane deploy

# Run tests
fastlane test
```

## Notes
- All commands assume you're in the project root directory
- Use `./gradlew` on Unix/Mac, `gradlew.bat` on Windows
- Gradle daemon speeds up builds but uses memory (4GB configured)
- Test runner script automatically checks for connected devices
