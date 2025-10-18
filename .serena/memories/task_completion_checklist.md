# Task Completion Checklist

## When Completing Any Code Task

### 1. Code Quality Checks
- [ ] Code follows Kotlin conventions and style guide
- [ ] No magic numbers (use constants)
- [ ] Proper error handling with try-catch where needed
- [ ] Null safety handled properly (use ?. instead of !!)
- [ ] No unused imports
- [ ] Proper logging with TAG constants

### 2. Testing Requirements
- [ ] Unit tests written for new functionality
- [ ] Integration tests if multiple components interact
- [ ] UI tests for user-facing features
- [ ] All tests pass: `./gradlew testDebugUnitTest`
- [ ] If changed security features: run security tests

### 3. Build Verification
- [ ] Code compiles without errors: `./gradlew assembleCoreDebug`
- [ ] No new lint warnings: `./gradlew lint`
- [ ] Detekt passes: `./gradlew detekt`
- [ ] ProGuard rules updated if using reflection or new libraries

### 4. Documentation
- [ ] KDoc comments for public APIs
- [ ] Inline comments for complex logic
- [ ] Update README.md if user-facing changes
- [ ] Update CHANGELOG.md with changes

### 5. Git Workflow
- [ ] Commit message is clear and descriptive
- [ ] Code is on a feature branch (not main)
- [ ] No debug code or temporary changes committed
- [ ] No sensitive data in commits (API keys, passwords)

## For Emergency Feature Changes

### Additional Checks
- [ ] Emergency button remains accessible
- [ ] Round-robin logic still works correctly
- [ ] Timeout handling validated
- [ ] Security validations not bypassed
- [ ] Location sharing still functional
- [ ] SMS command handling secure
- [ ] Widget functionality intact

### Security-Specific Checks
- [ ] Phone number validation working
- [ ] SMS rate limiting enforced
- [ ] Audit logging captures events
- [ ] Encrypted storage used for sensitive data
- [ ] No hardcoded secrets

### Testing Requirements
- [ ] Manual test on physical device (not just emulator)
- [ ] Test emergency scenarios end-to-end
- [ ] Test with multiple emergency contacts
- [ ] Test timeout and round-robin behavior
- [ ] Test security validations

## For UI Changes

### Checks
- [ ] UI works on different screen sizes
- [ ] Accessibility features work (TalkBack)
- [ ] Touch targets are large enough (min 48dp)
- [ ] High contrast for elderly users
- [ ] Material Design 3 compliance
- [ ] Proper string resources (no hardcoded strings)
- [ ] RTL layout support if applicable

## Before Creating Pull Request

### Final Verification
- [ ] All tests pass: `./scripts/test-runner.sh`
- [ ] Build succeeds for all variants
- [ ] No merge conflicts with main branch
- [ ] Code reviewed by yourself first
- [ ] APK tested on device
- [ ] CHANGELOG.md updated
- [ ] Version bumped if needed (gradle.properties)

### PR Description Should Include
- Summary of changes
- Why the changes were made
- Testing performed
- Screenshots/videos for UI changes
- Breaking changes (if any)
- Related issues/tickets

## Detekt Baseline Update

If introducing intentional rule violations:
```bash
./gradlew detektBaseline
```

## Lint Baseline Update

If introducing intentional lint warnings:
```bash
./gradlew lintBaseline
```

## Emergency Contacts for Issues

- GitHub Issues: https://github.com/FossifyOrg/General-Discussion
- Community: Reddit r/Fossify or Telegram

## Special Considerations for Darwin/macOS

- Line endings must be LF (not CRLF)
- File permissions: scripts must be executable (`chmod +x`)
- Case-sensitive file system (unlike some Linux setups)
- Use `./gradlew` not `gradle` (wrapper ensures version consistency)

## Automated Checks to Run

```bash
# Quick verification before commit
./gradlew detekt lint testDebugUnitTest

# Full verification before PR
./scripts/test-runner.sh
./gradlew assembleCoreDebug assembleFossRelease assembleGplayRelease
```

## Post-Merge Tasks

- [ ] Delete feature branch
- [ ] Update local main branch
- [ ] Verify CI/CD passes (if configured)
- [ ] Monitor for issues in production
- [ ] Update project documentation if architecture changed

## Hotfix Workflow

For critical emergency app bugs:
1. Create hotfix branch from main
2. Make minimal fix
3. Test thoroughly (emergency app = critical)
4. Fast-track review
5. Deploy immediately
6. Merge back to main and development branches
