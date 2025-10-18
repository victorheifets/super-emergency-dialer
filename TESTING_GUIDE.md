# Super Emergency Dialer - Testing Guide

## Overview

This document provides comprehensive testing guidance for the Super Emergency Dialer application, including unit tests, integration tests, UI tests, and security testing.

## Test Structure

### 📁 Test Organization

```
app/src/
├── test/                           # Unit tests (JVM)
│   └── kotlin/org/superemergency/dialer/
│       ├── security/
│       │   ├── SecurityManagerTest.kt
│       │   ├── PhoneNumberValidatorTest.kt
│       │   └── SmsRateLimiterTest.kt
│       ├── integration/
│       │   ├── SecurityIntegrationTest.kt
│       │   └── EmergencyWorkflowTest.kt
│       └── TestRunner.kt
└── androidTest/                    # Instrumented tests (Android)
    └── kotlin/org/superemergency/dialer/
        ├── ui/
        │   ├── MainActivityUITest.kt
        │   ├── DialpadActivityUITest.kt
        │   └── EmergencyFeaturesUITest.kt
        ├── security/
        │   └── SecurityInstrumentedTest.kt
        └── HiltTestRunner.kt
```

## 🧪 Test Categories

### 1. Unit Tests
- **Security Components**: SecurityManager, PhoneNumberValidator, SmsRateLimiter
- **Helper Classes**: Config, CallManager, utilities
- **Models**: Data classes and validation logic
- **Coverage**: Isolated component testing with mocked dependencies

### 2. Integration Tests
- **Security Workflows**: End-to-end security validation
- **Emergency Workflows**: Complete emergency scenarios
- **Component Interaction**: Multiple components working together
- **Data Persistence**: Configuration and audit log persistence

### 3. UI Tests (Espresso)
- **MainActivity**: Tab navigation, emergency access
- **DialpadActivity**: Number input, call functionality
- **EmergencyFeaturesUITest**: Emergency settings and configuration
- **Accessibility**: Screen reader and accessibility testing

### 4. Security Tests
- **Authentication**: Phone number validation
- **Rate Limiting**: SMS command throttling
- **Audit Logging**: Security event tracking
- **Configuration**: Security settings persistence

## 🚀 Running Tests

### Quick Test Execution

```bash
# Run all tests with comprehensive script
./scripts/test-runner.sh

# Individual test categories
./gradlew testDebugUnitTest              # Unit tests only
./gradlew connectedAndroidTest           # Instrumented tests only
./gradlew runAllTests                    # Custom task for all tests
```

### Test Environment Setup

#### Prerequisites
1. **Android SDK**: API 26-34 installed
2. **Device/Emulator**: For instrumented tests
3. **Dependencies**: All test dependencies in build.gradle.kts

#### Environment Variables
```bash
# Optional: Configure test database
export TEST_DATABASE_URL="test_database_path"

# Optional: Mock external services
export MOCK_EMERGENCY_SERVICES=true
```

### Device/Emulator Requirements

**Minimum Requirements for UI Tests:**
- Android 8.0 (API 26) or higher
- Screen resolution: 1080x1920 or equivalent
- Available storage: 2GB
- Network connectivity for integration tests

**Recommended Configuration:**
- Android 11 (API 30) or higher
- 4GB RAM
- Hardware acceleration enabled

## 📊 Test Coverage

### Coverage Goals
- **Unit Tests**: >90% code coverage
- **Integration Tests**: >80% workflow coverage
- **UI Tests**: 100% critical path coverage
- **Security Tests**: 100% security feature coverage

### Generating Coverage Reports
```bash
# Generate coverage report
./gradlew createDebugCoverageReport

# View coverage report
open app/build/reports/coverage/debug/index.html
```

## 🔒 Security Testing

### Security Test Scenarios

#### Authentication Testing
- Valid emergency contact validation
- Invalid phone number rejection
- Different strictness levels (LENIENT, MODERATE, STRICT)
- International phone format support

#### Rate Limiting Testing
- Per-minute rate limits (5 commands/minute)
- Per-hour rate limits (20 commands/hour)
- Cross-phone number isolation
- Concurrent access handling

#### Audit Logging Testing
- Event logging (received, executed, rejected)
- Log persistence across app restarts
- Log rotation and cleanup
- Export functionality

#### Configuration Security
- Secure preference storage
- Configuration validation
- Default security settings
- Settings persistence

### Security Verification Checklist

- [ ] Phone validation works with all strictness levels
- [ ] Rate limiting prevents command flooding
- [ ] Audit logs capture all security events
- [ ] Unauthorized access attempts are blocked
- [ ] Security settings persist correctly
- [ ] Emergency contacts validation is enforced
- [ ] SMS command format validation works
- [ ] Concurrent access is handled safely

## 🎯 Test Data

### Test Phone Numbers
```kotlin
// Valid emergency contacts
val validContacts = listOf(
    "+15551234567",  // US format
    "+447700900123", // UK format
    "+33123456789"   // France format
)

// Test commands
val validCommands = listOf(
    "STATUS", "LOCATION", "VOLUME_MAX", 
    "VOLUME_UP", "VOLUME_DOWN", "RING", 
    "STOP_RING", "CALLBACK", "EMERGENCY"
)
```

### Mock Data Setup
```kotlin
// Emergency contacts for testing
config.emergencyContacts = listOf("+15551234567", "+15559876543")

// Security settings
securityManager.setSmsCommandSecurityEnabled(true)
securityManager.setRateLimitingEnabled(true)
securityManager.setAuditLoggingEnabled(true)
```

## 🐛 Debugging Tests

### Common Test Issues

#### 1. Flaky Tests
```kotlin
// Use proper waits for async operations
Thread.sleep(1000) // Allow async logging
val latch = CountDownLatch(1)
latch.await(5, TimeUnit.SECONDS)
```

#### 2. Device-Specific Issues
```kotlin
// Use try-catch for device-specific behavior
try {
    val result = phoneValidator.isAuthorizedNumber(phoneNumber, contacts)
    assertThat(result).isNotNull()
} catch (e: Exception) {
    assertThat(e).isInstanceOf(IllegalArgumentException::class.java)
}
```

#### 3. Timing Issues
```kotlin
// Use IdlingResource for Espresso
@RegisterExtension
val idlingResourceRule = IdlingResourceRule()

// Or explicit waits
onView(withId(R.id.button))
    .perform(click())
    .check(matches(isDisplayed()))
```

### Test Debugging Commands
```bash
# Run specific test with verbose output
./gradlew testDebugUnitTest --tests "*SecurityManagerTest*" --info

# Debug instrumented test
./gradlew connectedAndroidTest --tests "*SecurityInstrumentedTest*" --debug

# View test reports
open app/build/reports/tests/testDebugUnitTest/index.html
```

## 📈 Continuous Integration

### CI/CD Pipeline Integration

```yaml
# Example GitHub Actions workflow
name: Test Suite
on: [push, pull_request]

jobs:
  test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v3
      - name: Set up JDK 17
        uses: actions/setup-java@v3
        with:
          java-version: 17
      
      - name: Run unit tests
        run: ./gradlew testDebugUnitTest
      
      - name: Run security tests
        run: ./gradlew testDebugUnitTest --tests "*Security*"
      
      - name: Upload test reports
        uses: actions/upload-artifact@v3
        with:
          name: test-reports
          path: app/build/reports/
```

### Quality Gates

#### Pre-merge Requirements
- [ ] All unit tests pass (100%)
- [ ] All integration tests pass (100%)
- [ ] Security tests pass (100%)
- [ ] Code coverage >90%
- [ ] Lint checks pass
- [ ] Detekt analysis passes

#### Release Requirements
- [ ] All UI tests pass on target devices
- [ ] Performance tests meet thresholds
- [ ] Security audit passes
- [ ] Manual emergency testing completed

## 🔧 Test Utilities

### Custom Test Extensions
```kotlin
// Hilt test rule for dependency injection
@get:Rule
val hiltRule = HiltAndroidRule(this)

// Activity scenario rule for UI tests
@get:Rule
val activityRule = ActivityScenarioRule(MainActivity::class.java)
```

### Test Helpers
```kotlin
// Security test helper
fun createTestSecurityManager(): SecurityManager {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    return SecurityManager.getInstance(context)
}

// UI test helper
fun waitForView(viewMatcher: Matcher<View>, timeout: Long = 5000) {
    val endTime = System.currentTimeMillis() + timeout
    do {
        try {
            onView(viewMatcher).check(matches(isDisplayed()))
            return
        } catch (e: Exception) {
            Thread.sleep(100)
        }
    } while (System.currentTimeMillis() < endTime)
    
    throw AssertionError("View not found within timeout")
}
```

## 📝 Test Maintenance

### Regular Maintenance Tasks

#### Weekly
- [ ] Review test execution times
- [ ] Update test data if needed
- [ ] Check for flaky tests
- [ ] Review coverage reports

#### Monthly
- [ ] Update test dependencies
- [ ] Review and update test scenarios
- [ ] Refactor outdated tests
- [ ] Update documentation

#### Release Cycle
- [ ] Full regression testing
- [ ] Performance baseline updates
- [ ] Security test review
- [ ] Test environment updates

### Test Documentation Updates
1. Keep test scenarios current with features
2. Update phone number formats for new regions
3. Maintain security test cases with threat model
4. Document new test patterns and utilities

## 🚨 Emergency Testing Protocols

### Critical Path Testing
Before any emergency-related release:

1. **Emergency Call Flow**
   - [ ] 911/local emergency numbers work
   - [ ] Speed dial emergency contacts work
   - [ ] Emergency mode activation works

2. **SMS Command Security**
   - [ ] Only authorized contacts can send commands
   - [ ] Rate limiting prevents abuse
   - [ ] All commands execute correctly

3. **Location Services**
   - [ ] Location sharing works in emergency mode
   - [ ] Privacy settings are respected
   - [ ] Location accuracy is acceptable

### Security Incident Testing
If security vulnerability is reported:

1. Create specific test case for vulnerability
2. Verify fix doesn't break existing functionality
3. Run full security test suite
4. Document lessons learned

---

## 📞 Support

For testing questions or issues:
- Create GitHub issue with "testing" label
- Include test logs and environment details
- Mention specific test files involved

**Remember**: Comprehensive testing ensures the reliability of emergency features that people depend on. Test thoroughly and test often! 🛡️