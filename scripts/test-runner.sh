#!/bin/bash

# Super Emergency Dialer Test Runner Script
# Comprehensive testing automation

set -e

echo "🚀 Starting Super Emergency Dialer Test Suite"
echo "=============================================="

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Function to print colored output
print_status() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

print_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# Check if we're in the right directory
if [ ! -f "app/build.gradle.kts" ]; then
    print_error "Please run this script from the project root directory"
    exit 1
fi

# Check if Android device/emulator is connected
print_status "Checking for Android device/emulator..."
if ! adb devices | grep -q "device$"; then
    print_warning "No Android device/emulator detected. UI tests will be skipped."
    SKIP_INSTRUMENTED=true
else
    print_success "Android device/emulator detected"
    SKIP_INSTRUMENTED=false
fi

# Clean build
print_status "Cleaning project..."
./gradlew clean

# Run unit tests
print_status "Running unit tests..."
if ./gradlew testDebugUnitTest; then
    print_success "Unit tests passed"
else
    print_error "Unit tests failed"
    exit 1
fi

# Run lint checks
print_status "Running lint checks..."
if ./gradlew lintDebug; then
    print_success "Lint checks passed"
else
    print_warning "Lint checks found issues (check reports)"
fi

# Run detekt static analysis
print_status "Running detekt static analysis..."
if ./gradlew detekt; then
    print_success "Detekt analysis passed"
else
    print_warning "Detekt found issues (check reports)"
fi

# Run instrumented tests if device is available
if [ "$SKIP_INSTRUMENTED" = false ]; then
    print_status "Running instrumented tests..."
    if ./gradlew connectedAndroidTest; then
        print_success "Instrumented tests passed"
    else
        print_error "Instrumented tests failed"
        exit 1
    fi
else
    print_warning "Skipping instrumented tests (no device/emulator)"
fi

# Generate test coverage report
print_status "Generating test coverage report..."
./gradlew createDebugCoverageReport || print_warning "Coverage report generation failed"

# Run security verification test
print_status "Running security verification..."
if ./gradlew testDebugUnitTest --tests "*SecurityVerificationTest*"; then
    print_success "Security verification passed"
else
    print_error "Security verification failed"
    exit 1
fi

# Build release APK
print_status "Building release APK..."
if ./gradlew assembleRelease; then
    print_success "Release APK built successfully"
else
    print_error "Release build failed"
    exit 1
fi

# Final summary
echo ""
echo "🎉 Test Suite Execution Complete"
echo "================================="
print_success "All tests passed successfully!"
echo ""
echo "📊 Reports generated:"
echo "  - Unit test reports: app/build/reports/tests/testDebugUnitTest/"
echo "  - Lint reports: app/build/reports/lint-results-debug.html"
echo "  - Detekt reports: app/build/reports/detekt/"
if [ "$SKIP_INSTRUMENTED" = false ]; then
    echo "  - Instrumented test reports: app/build/reports/androidTests/connected/"
    echo "  - Coverage reports: app/build/reports/coverage/debug/"
fi
echo "  - APK: app/build/outputs/apk/release/"
echo ""
print_success "Ready for pull request submission! 🚀"