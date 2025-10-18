# Release Checklist - Super Emergency Dialer

**Purpose:** Ensure every release is properly documented, tested, and tracked.

---

## 📋 PRE-RELEASE TASKS

### 1. Version Management
- [ ] Update `VERSION_NAME` in `gradle.properties`
  - Current: 1.2.5
  - New: _______
- [ ] Update `VERSION_CODE` in `gradle.properties`
  - Current: 56
  - New: _______
- [ ] Ensure version numbers are sequential and consistent

### 2. Documentation Updates
- [ ] Update `PROJECT_STATUS.md` with new version section
  - Add version heading: `### X.X.X (XX) - [Date]`
  - Document all changes in this release
  - List files modified
  - Note any breaking changes
  - Update "Current Version" at top of file

- [ ] Check for outdated information in `PROJECT_STATUS.md`
  - Verify all "Fully Implemented" features still work
  - Update testing status if tests added
  - Refresh architecture section if patterns changed

- [ ] Review `EMERGENCY_DIALER_PRD.md`
  - Mark completed PRD features
  - Note any deviations from original plan

### 3. Code Quality
- [ ] Run linter: `./gradlew detekt`
  - Fix all errors
  - Address critical warnings

- [ ] Check for TODOs/FIXMEs in modified code
  - `grep -r "TODO\|FIXME" app/src/main/kotlin/`
  - Resolve or document in version notes

- [ ] Remove debug logging
  - Check for `Log.d` in production code
  - Ensure sensitive data not logged

### 4. Testing

#### Automated Tests
- [ ] Run unit tests: `./gradlew test`
  - All tests must pass
  - Fix any failures before proceeding

- [ ] Run instrumented tests: `./gradlew connectedAndroidTest`
  - Requires connected device or emulator
  - Document any skipped tests

#### Manual Testing Checklist
- [ ] **Emergency Calling**
  - [ ] Round-robin calls all contacts
  - [ ] Timeout advances to next contact
  - [ ] Stop button works during emergency
  - [ ] EmergencyManager listeners fire correctly

- [ ] **Location Service**
  - [ ] GPS acquires location within 30s
  - [ ] Google Maps link generated correctly
  - [ ] SMS sent to all emergency contacts
  - [ ] Fallback to last known location works

- [ ] **SMS Remote Commands**
  - [ ] VOLUME_MAX sets max volume
  - [ ] RING triggers ringtone
  - [ ] LOCATION sends GPS coordinates
  - [ ] CALLBACK initiates call
  - [ ] Security validation blocks unauthorized senders
  - [ ] Rate limiting enforces limits

- [ ] **Widget**
  - [ ] Widget adds to home screen
  - [ ] Emergency button triggers emergency
  - [ ] Status text updates during emergency
  - [ ] Settings button opens app

- [ ] **Security**
  - [ ] Rate limiting blocks rapid commands
  - [ ] Audit log records events
  - [ ] Encrypted contacts storage works
  - [ ] PIN protection functions

- [ ] **Permissions**
  - [ ] No permission popup spam on startup
  - [ ] Location permission requested when needed
  - [ ] SMS permission requested when needed
  - [ ] Call permission requested when needed

### 5. Build Verification
- [ ] Clean build: `./gradlew clean`

- [ ] Build debug APK: `./gradlew assembleDebug`
  - APK location: `app/build/outputs/apk/core/debug/`
  - Verify APK size is reasonable

- [ ] Build release APK: `./gradlew assembleRelease`
  - Requires signing configuration
  - APK location: `app/build/outputs/apk/core/release/`
  - Test on physical device

- [ ] ProGuard verification (release builds)
  - Check mapping file generated
  - Verify no critical classes obfuscated incorrectly

### 6. Device Testing
- [ ] Test on emulator (min SDK 26)
- [ ] Test on physical device (Android 8.0+)
- [ ] Test on physical device (Android 14)
- [ ] Test different screen sizes
- [ ] Test in landscape orientation

---

## 🚀 RELEASE TASKS

### 1. Git Operations
- [ ] Commit all changes
  ```bash
  git add .
  git commit -m "Release v{VERSION_NAME} ({VERSION_CODE})"
  ```

- [ ] Create git tag
  ```bash
  git tag -a v{VERSION_NAME} -m "Version {VERSION_NAME} - [Brief description]"
  ```

- [ ] Push commits and tags
  ```bash
  git push origin main
  git push origin v{VERSION_NAME}
  ```

### 2. GitHub Release
- [ ] Create GitHub release from tag
  - Go to: https://github.com/[USER]/super-emergency-dialer/releases/new
  - Select tag: v{VERSION_NAME}
  - Release title: "Super Emergency Dialer v{VERSION_NAME}"
  - Description: Copy from PROJECT_STATUS.md version section

- [ ] Upload APK files
  - [ ] `super-emergency-dialer-{VERSION_CODE}-core-debug.apk`
  - [ ] `super-emergency-dialer-{VERSION_CODE}-core-release.apk` (if available)

- [ ] Mark as pre-release if needed
  - Beta/RC builds should be marked pre-release

### 3. Documentation Sync
- [ ] Update README.md if needed
  - Latest version number
  - New features listed
  - Screenshots if UI changed

- [ ] Archive previous version documentation
  - Move old version-specific docs to `docs/archive/v{PREVIOUS_VERSION}/`
  - Keep PROJECT_STATUS.md current

### 4. Communication (if applicable)
- [ ] Notify testers of new build
- [ ] Update F-Droid metadata (if publishing)
- [ ] Update Google Play listing (if publishing)

---

## ✅ POST-RELEASE VERIFICATION

### 1. Installation Testing
- [ ] Download APK from GitHub release
- [ ] Install on clean device (no previous version)
- [ ] Verify app launches correctly
- [ ] Check version number in Settings

- [ ] Test upgrade path
  - Install previous version
  - Install new version over it
  - Verify data persistence
  - Check emergency contacts preserved

### 2. Crash Monitoring
- [ ] Enable crash reporting (if available)
- [ ] Monitor for crash reports first 24 hours
- [ ] Address any critical crashes immediately

### 3. Documentation Verification
- [ ] Verify PROJECT_STATUS.md reflects actual release state
- [ ] Check that version history is complete
- [ ] Ensure all links in docs work

### 4. Cleanup
- [ ] Delete local build artifacts if needed
  ```bash
  ./gradlew clean
  ```

- [ ] Archive test APKs locally
  - Keep for regression testing

---

## 🔄 HOTFIX PROCESS

If critical bug discovered post-release:

1. Create hotfix branch from release tag
   ```bash
   git checkout -b hotfix/v{VERSION_NAME}.1 v{VERSION_NAME}
   ```

2. Fix critical bug
3. Increment VERSION_CODE only (keep VERSION_NAME + add .1)
   - Example: 1.2.5 (56) → 1.2.5.1 (57)
4. Follow abbreviated checklist:
   - [ ] Fix bug
   - [ ] Test fix
   - [ ] Build release APK
   - [ ] Update PROJECT_STATUS.md
   - [ ] Commit and tag
   - [ ] Create GitHub release

---

## 📝 VERSION NUMBERING SCHEME

**Format:** `MAJOR.MINOR.PATCH (BUILD_CODE)`

- **MAJOR:** Breaking changes, major features (1.x.x)
- **MINOR:** New features, enhancements (x.2.x)
- **PATCH:** Bug fixes, minor updates (x.x.5)
- **BUILD_CODE:** Sequential integer, never decreases

**Examples:**
- `1.2.5 (56)` - Current version
- `1.2.6 (57)` - Bug fix release
- `1.3.0 (58)` - New feature release
- `2.0.0 (59)` - Major breaking change

---

## 🎯 RELEASE CADENCE

**Recommended Schedule:**
- **Minor releases:** Monthly (new features)
- **Patch releases:** As needed (bug fixes)
- **Major releases:** Quarterly (breaking changes)

**Emergency hotfix:** Within 24 hours of critical bug discovery

---

## ✨ QUALITY GATES

**Do not release if:**
- ❌ Any unit tests failing
- ❌ Critical security vulnerability unresolved
- ❌ Emergency calling broken
- ❌ Location service fails
- ❌ Widget non-functional
- ❌ Crashes on startup
- ❌ Documentation not updated

**May release with:**
- ⚠️ Non-critical test failures (document in release notes)
- ⚠️ Known cosmetic bugs (add to known issues)
- ⚠️ Missing nice-to-have features (defer to next release)

---

## 📞 EMERGENCY ROLLBACK

If release causes critical issues:

1. Immediately notify users not to upgrade
2. Remove download links from GitHub release
3. Mark release as "Broken - Do not use"
4. Revert to previous stable version
5. Investigate root cause
6. Apply fix
7. Follow hotfix process

---

**Last Updated:** 2025-10-18
**Maintained By:** Development Team
