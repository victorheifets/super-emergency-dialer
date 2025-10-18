# Manual Security Testing Guide
## Super Emergency Dialer Security Features

This guide provides step-by-step instructions for manually testing the security enhancements implemented in the Super Emergency Dialer.

---

## Prerequisites

1. **Device Setup:**
   - Android device with the Super Emergency Dialer installed
   - Two phone numbers for testing (one authorized, one unauthorized)
   - SMS capability on both test phones

2. **Configuration:**
   - Emergency contacts configured in the app
   - SMS commands enabled in settings
   - At least one authorized emergency contact phone number

---

## Test Suite 1: Rate Limiting

### Test 1.1: Basic Rate Limiting
**Objective:** Verify rate limiting prevents command flooding

**Steps:**
1. From authorized phone, send: `EMRG:STATUS`
2. Immediately send: `EMRG:STATUS` (2nd time)
3. Immediately send: `EMRG:STATUS` (3rd time)
4. Continue sending `EMRG:STATUS` rapidly up to 6 times
5. Check responses

**Expected Results:**
- First 5 commands should succeed with responses
- 6th command should be blocked with rate limit message
- Response: "Rate limit exceeded. Please wait before sending another command."

### Test 1.2: Rate Limit Recovery
**Objective:** Verify rate limits reset over time

**Steps:**
1. Trigger rate limit (follow Test 1.1)
2. Wait 1 minute
3. Send: `EMRG:STATUS`

**Expected Results:**
- Command should succeed after waiting period
- Response should indicate successful status request

### Test 1.3: Per-Number Isolation
**Objective:** Verify rate limits are per phone number

**Steps:**
1. From Phone A: Trigger rate limit (send 6 rapid commands)
2. From Phone B (different authorized number): Send `EMRG:STATUS`

**Expected Results:**
- Phone A should be rate limited
- Phone B should work normally (separate rate limit counter)

---

## Test Suite 2: Phone Number Validation

### Test 2.1: Authorized Sender
**Objective:** Verify authorized contacts can execute commands

**Steps:**
1. From emergency contact phone, send: `EMRG:STATUS`

**Expected Results:**
- Command should execute successfully
- Response with current system status

### Test 2.2: Unauthorized Sender
**Objective:** Verify unauthorized senders are blocked

**Steps:**
1. From non-emergency contact phone, send: `EMRG:STATUS`

**Expected Results:**
- Command should be rejected
- Response: "Access denied: Not an authorized emergency contact"

### Test 2.3: Format Variations
**Objective:** Verify different phone number formats work

**Setup:** Use same emergency contact number with different formats

**Steps:**
1. Configure emergency contact as: `+1-555-123-4567`
2. Test from these sender formats:
   - `+15551234567`
   - `15551234567`
   - `5551234567`
   - `+1 (555) 123-4567`

**Expected Results:**
- All valid format variations should be recognized as authorized
- Commands should execute successfully

---

## Test Suite 3: Command Validation

### Test 3.1: Valid Commands
**Objective:** Verify all valid commands work

**Valid Commands to Test:**
```
EMRG:STATUS
EMRG:VOLUME_MAX
EMRG:VOLUME_UP
EMRG:VOLUME_DOWN
EMRG:RING
EMRG:STOP_RING
EMRG:LOCATION
EMRG:CALLBACK
EMRG:EMERGENCY
```

**Steps:**
1. From authorized phone, send each command
2. Verify appropriate response for each

**Expected Results:**
- Each command should execute with specific response
- No "Invalid command format" errors

### Test 3.2: Invalid Commands
**Objective:** Verify invalid commands are rejected

**Steps:**
1. From authorized phone, send: `EMRG:INVALID_COMMAND`
2. Send: `INVALID:STATUS`
3. Send: `STATUS` (missing prefix)

**Expected Results:**
- All should be rejected
- Response: "Invalid command format. Use EMRG: prefix followed by a valid command."

---

## Test Suite 4: Audit Logging

### Test 4.1: Command Logging
**Objective:** Verify commands are logged

**Steps:**
1. Send several different commands from authorized phone
2. Send invalid command from unauthorized phone
3. Check app logs or export audit logs

**Expected Results:**
- All commands logged with timestamps
- Event types: RECEIVED, EXECUTED, REJECTED
- Phone numbers masked (e.g., `*234567`)
- Risk levels assigned appropriately

### Test 4.2: Security Events
**Objective:** Verify security violations are logged

**Steps:**
1. Trigger rate limit violation
2. Send command from unauthorized number
3. Send invalid command format

**Expected Results:**
- Rate limit violations logged with HIGH risk
- Unauthorized attempts logged with CRITICAL risk
- Invalid commands logged with MEDIUM risk

---

## Test Suite 5: Security Manager Integration

### Test 5.1: Configuration Changes
**Objective:** Verify security settings work

**Steps:**
1. Access app security settings
2. Change phone validation strictness
3. Disable rate limiting
4. Test command execution

**Expected Results:**
- Settings should persist
- Behavior should change according to configuration
- Security recommendations should update

### Test 5.2: System Health
**Objective:** Verify health monitoring works

**Steps:**
1. Generate security events (rate limits, unauthorized attempts)
2. Check system health status
3. Review security recommendations

**Expected Results:**
- Health score should decrease with security events
- Recommendations should suggest improvements
- Statistics should reflect actual usage

---

## Test Suite 6: Edge Cases

### Test 6.1: Empty Messages
**Objective:** Verify handling of edge case inputs

**Steps:**
1. Send empty SMS
2. Send SMS with only spaces
3. Send very long SMS

**Expected Results:**
- Empty/blank messages ignored
- Long messages handled gracefully
- No app crashes

### Test 6.2: Rapid Commands
**Objective:** Verify concurrent request handling

**Steps:**
1. Send multiple commands simultaneously from same phone
2. Send commands from multiple phones at same time

**Expected Results:**
- Commands processed in order
- Rate limiting works correctly
- No race conditions or crashes

### Test 6.3: App Restart
**Objective:** Verify persistence across restarts

**Steps:**
1. Trigger rate limit
2. Force close app
3. Restart app
4. Immediately send command

**Expected Results:**
- Rate limit should still be active
- Audit logs should be preserved
- Configuration should be maintained

---

## Performance Testing

### Test P.1: Response Time
**Objective:** Measure command processing speed

**Steps:**
1. Send `EMRG:STATUS` command
2. Measure time between send and response

**Expected Results:**
- Response within 2-3 seconds under normal conditions
- No significant delays from security processing

### Test P.2: Memory Usage
**Objective:** Monitor memory impact

**Steps:**
1. Check app memory usage before testing
2. Send 50+ commands over time
3. Check memory usage after testing

**Expected Results:**
- Memory usage should remain stable
- No significant memory leaks from security components

---

## Troubleshooting

### Common Issues

**Issue:** Commands not working at all
- Check if SMS commands are enabled in settings
- Verify emergency contacts are configured
- Ensure phone has SMS permissions

**Issue:** Rate limiting too aggressive
- Check current rate limit settings
- Verify time zone/clock settings
- Consider adjusting limits in configuration

**Issue:** Phone number not recognized
- Check emergency contact format
- Try different phone number formats
- Verify validation strictness level

**Issue:** No audit logs
- Check if audit logging is enabled
- Verify app has storage permissions
- Check for storage space availability

---

## Security Validation Checklist

**Rate Limiting:** ✅
- [ ] Basic rate limiting works (5/min, 20/hour, 50/day)
- [ ] Rate limits reset over time
- [ ] Per-phone-number isolation
- [ ] Persistent across app restarts

**Phone Validation:** ✅
- [ ] Authorized numbers work
- [ ] Unauthorized numbers blocked
- [ ] Format variations recognized
- [ ] Emergency contact verification

**Command Processing:** ✅
- [ ] All valid commands execute
- [ ] Invalid commands rejected
- [ ] Proper error messages
- [ ] Command prefix required

**Audit Logging:** ✅
- [ ] Commands logged with details
- [ ] Security events tracked
- [ ] Privacy protection (number masking)
- [ ] Export functionality works

**Security Manager:** ✅
- [ ] Configuration changes work
- [ ] Health monitoring active
- [ ] Recommendations generated
- [ ] Statistics accurate

**Edge Cases:** ✅
- [ ] Empty inputs handled
- [ ] Concurrent requests work
- [ ] Persistence across restarts
- [ ] Performance acceptable

---

**Testing Completion Date:** _________________  
**Tester Name:** _________________________  
**Issues Found:** ________________________  
**Overall Security Status:** ✅ PASS / ❌ FAIL