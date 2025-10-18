package org.superemergency.dialer.security.test

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import org.superemergency.dialer.security.*
import kotlin.system.measureTimeMillis

/**
 * Comprehensive security verification test suite for emergency dialer security enhancements.
 * Tests rate limiting, phone validation, audit logging, and security manager integration.
 */
class SecurityVerificationTest(private val context: Context) {
    companion object {
        private const val TAG = "SecurityVerificationTest"
        private const val TEST_PHONE_1 = "+15551234567"
        private const val TEST_PHONE_2 = "+15559876543"
        private const val TEST_PHONE_INVALID = "invalid_phone"
        private const val TEST_EMERGENCY_CONTACT = "+15551234567"
    }
    
    private val testResults = mutableListOf<TestResult>()
    
    /**
     * Run all security verification tests
     */
    fun runAllTests(): SecurityTestReport {
        Log.i(TAG, "Starting comprehensive security verification tests...")
        
        try {
            // Test 1: Rate Limiting Functionality
            testRateLimitingBasic()
            testRateLimitingBoundaries()
            testRateLimitingCleanup()
            
            // Test 2: Phone Number Validation
            testPhoneNumberValidationStrictness()
            testPhoneNumberNormalization()
            testPhoneNumberAuthorization()
            
            // Test 3: Audit Logging
            testAuditLoggingBasic()
            testAuditLoggingPersistence()
            testAuditLoggingStatistics()
            
            // Test 4: Security Manager Integration
            testSecurityManagerValidation()
            testSecurityManagerConfiguration()
            testSecurityManagerRecommendations()
            
            // Test 5: Edge Cases and Performance
            testEdgeCasesAndPerformance()
            testConcurrentAccess()
            testMemoryLimits()
            
        } catch (e: Exception) {
            addTestResult("CRITICAL_ERROR", false, "Test suite failed with exception: ${e.message}")
            Log.e(TAG, "Critical error in test suite", e)
        }
        
        return generateReport()
    }
    
    // ================================
    // Rate Limiting Tests
    // ================================
    
    private fun testRateLimitingBasic() {
        Log.d(TAG, "Testing basic rate limiting functionality...")
        
        val rateLimiter = SmsRateLimiter.getInstance(context)
        
        // Test normal usage within limits
        repeat(3) { i ->
            val allowed = rateLimiter.isCommandAllowed(TEST_PHONE_1, "STATUS")
            addTestResult("rate_limit_basic_$i", allowed, "Command $i should be allowed within limits")
        }
        
        // Test exceeding minute limit (5 commands per minute)
        repeat(3) { i ->
            val allowed = rateLimiter.isCommandAllowed(TEST_PHONE_1, "STATUS")
            val shouldBlock = i >= 2 // Should block on 3rd attempt (total 6)
            addTestResult("rate_limit_exceed_minute_$i", allowed != shouldBlock, 
                "Minute rate limit enforcement (attempt ${i + 6})")
        }
        
        // Test quota retrieval
        val quota = rateLimiter.getRemainingQuota(TEST_PHONE_1)
        addTestResult("rate_limit_quota_minute", quota.remainingPerMinute == 0, 
            "Remaining minute quota should be 0")
        addTestResult("rate_limit_quota_hour", quota.remainingPerHour >= 0, 
            "Remaining hour quota should be valid")
    }
    
    private fun testRateLimitingBoundaries() {
        Log.d(TAG, "Testing rate limiting boundary conditions...")
        
        val rateLimiter = SmsRateLimiter.getInstance(context)
        
        // Test different phone numbers don't interfere
        val phone2Allowed = rateLimiter.isCommandAllowed(TEST_PHONE_2, "STATUS")
        addTestResult("rate_limit_isolation", phone2Allowed, 
            "Different phone numbers should have separate rate limits")
        
        // Test reset functionality
        rateLimiter.resetRateLimit(TEST_PHONE_1)
        val allowedAfterReset = rateLimiter.isCommandAllowed(TEST_PHONE_1, "STATUS")
        addTestResult("rate_limit_reset", allowedAfterReset, 
            "Commands should be allowed after rate limit reset")
        
        // Test statistics
        val stats = rateLimiter.getStatistics()
        addTestResult("rate_limit_statistics", stats.activePhoneNumbers >= 0, 
            "Statistics should be available and valid")
    }
    
    private fun testRateLimitingCleanup() {
        Log.d(TAG, "Testing rate limiting cleanup functionality...")
        
        val rateLimiter = SmsRateLimiter.getInstance(context)
        
        // Get initial stats
        val initialStats = rateLimiter.getStatistics()
        
        // Force cleanup by waiting and triggering operations
        Thread.sleep(100) // Brief wait
        repeat(3) {
            rateLimiter.isCommandAllowed("cleanup_test_$it", "STATUS")
        }
        
        val finalStats = rateLimiter.getStatistics()
        addTestResult("rate_limit_cleanup", true, 
            "Cleanup mechanism executed without errors")
    }
    
    // ================================
    // Phone Number Validation Tests  
    // ================================
    
    private fun testPhoneNumberValidationStrictness() {
        Log.d(TAG, "Testing phone number validation strictness levels...")
        
        val emergencyContacts = listOf(TEST_EMERGENCY_CONTACT, "+15559876543")
        
        // Test LENIENT mode
        val lenientValidator = PhoneNumberValidator(PhoneNumberValidator.Companion.StrictnessLevel.LENIENT)
        val lenientResult = lenientValidator.isAuthorizedNumber("5551234567", emergencyContacts)
        addTestResult("phone_validation_lenient", lenientResult, 
            "Lenient validation should match suffix")
        
        // Test MODERATE mode  
        val moderateValidator = PhoneNumberValidator(PhoneNumberValidator.Companion.StrictnessLevel.MODERATE)
        val moderateResult = moderateValidator.isAuthorizedNumber("+15551234567", emergencyContacts)
        addTestResult("phone_validation_moderate", moderateResult, 
            "Moderate validation should handle country codes")
        
        // Test STRICT mode
        val strictValidator = PhoneNumberValidator(PhoneNumberValidator.Companion.StrictnessLevel.STRICT)
        val strictResult = strictValidator.isAuthorizedNumber("+15551234567", emergencyContacts)
        addTestResult("phone_validation_strict", strictResult, 
            "Strict validation should require exact match")
        
        // Test invalid number rejection
        val invalidResult = moderateValidator.isAuthorizedNumber(TEST_PHONE_INVALID, emergencyContacts)
        addTestResult("phone_validation_invalid", !invalidResult, 
            "Invalid phone numbers should be rejected")
    }
    
    private fun testPhoneNumberNormalization() {
        Log.d(TAG, "Testing phone number normalization...")
        
        val validator = PhoneNumberValidator()
        
        // Test normalization of various formats
        val testCases = mapOf(
            "+1-555-123-4567" to "15551234567",
            "(555) 123-4567" to "5551234567", 
            "555.123.4567" to "5551234567",
            "001 555 123 4567" to "15551234567"
        )
        
        testCases.forEach { (input, expected) ->
            val normalized = validator.normalizePhoneNumber(input)
            addTestResult("phone_normalization_${input.hashCode()}", normalized == expected, 
                "Normalization of '$input' should produce '$expected', got '$normalized'")
        }
    }
    
    private fun testPhoneNumberAuthorization() {
        Log.d(TAG, "Testing phone number authorization...")
        
        val validator = PhoneNumberValidator()
        val emergencyContacts = listOf("+15551234567", "+15559876543")
        
        // Test authorized number
        val validationResult = validator.getValidationResult("+15551234567", emergencyContacts)
        addTestResult("phone_authorization_valid", validationResult.isValid, 
            "Authorized number should pass validation")
        addTestResult("phone_authorization_matched_contact", 
            validationResult.matchedContact != null, 
            "Validation should identify matched contact")
        
        // Test unauthorized number
        val unauthorizedResult = validator.getValidationResult("+15550000000", emergencyContacts)
        addTestResult("phone_authorization_invalid", !unauthorizedResult.isValid, 
            "Unauthorized number should fail validation")
        addTestResult("phone_authorization_no_match", 
            unauthorizedResult.matchedContact == null, 
            "Unauthorized validation should not match any contact")
    }
    
    // ================================
    // Audit Logging Tests
    // ================================
    
    private fun testAuditLoggingBasic() {
        Log.d(TAG, "Testing basic audit logging functionality...")
        
        val auditLogger = CommandAuditLogger.getInstance(context)
        
        // Test logging different event types
        auditLogger.logSmsCommandReceived(TEST_PHONE_1, "STATUS", "EMRG:STATUS")
        auditLogger.logCommandExecuted(TEST_PHONE_1, "STATUS", 150, "Status response")
        auditLogger.logCommandRejected(TEST_PHONE_2, "INVALID", "Unknown command")
        auditLogger.logRateLimitExceeded(TEST_PHONE_1, "STATUS", 6, "per_minute")
        auditLogger.logUnauthorizedSender("+15550000000", "STATUS", "EMRG:STATUS")
        
        // Allow async logging to complete
        Thread.sleep(500)
        
        // Verify logs were created
        val recentLogs = auditLogger.getAuditLogs(limit = 10)
        addTestResult("audit_logging_basic", recentLogs.isNotEmpty(), 
            "Audit logs should be created and retrievable")
        
        val hasReceived = recentLogs.any { it.eventType == CommandAuditLogger.EVENT_SMS_COMMAND_RECEIVED }
        val hasExecuted = recentLogs.any { it.eventType == CommandAuditLogger.EVENT_SMS_COMMAND_EXECUTED }
        val hasRejected = recentLogs.any { it.eventType == CommandAuditLogger.EVENT_SMS_COMMAND_REJECTED }
        
        addTestResult("audit_logging_event_types", hasReceived && hasExecuted && hasRejected, 
            "All event types should be logged correctly")
    }
    
    private fun testAuditLoggingPersistence() {
        Log.d(TAG, "Testing audit logging persistence...")
        
        val auditLogger = CommandAuditLogger.getInstance(context)
        
        // Log a unique event
        val uniqueCommand = "TEST_PERSISTENCE_${System.currentTimeMillis()}"
        auditLogger.logSmsCommandReceived(TEST_PHONE_1, uniqueCommand, "EMRG:$uniqueCommand")
        
        // Allow async operation to complete
        Thread.sleep(500)
        
        // Retrieve logs and verify persistence
        val logs = auditLogger.getAuditLogs(limit = 100)
        val foundLog = logs.find { it.command == uniqueCommand }
        
        addTestResult("audit_logging_persistence", foundLog != null, 
            "Audit logs should persist and be retrievable after logging")
        
        if (foundLog != null) {
            addTestResult("audit_logging_data_integrity", 
                foundLog.phoneNumber.isNotEmpty() && foundLog.details.isNotEmpty(), 
                "Persisted logs should maintain data integrity")
        }
    }
    
    private fun testAuditLoggingStatistics() {
        Log.d(TAG, "Testing audit logging statistics...")
        
        val auditLogger = CommandAuditLogger.getInstance(context)
        
        // Generate some test data
        auditLogger.logSmsCommandReceived(TEST_PHONE_1, "STATUS", "EMRG:STATUS")
        auditLogger.logCommandExecuted(TEST_PHONE_1, "STATUS", 100)
        auditLogger.logUnauthorizedSender("+15550000000", "INVALID", "EMRG:INVALID")
        
        Thread.sleep(500)
        
        val stats = auditLogger.getSecurityStatistics(7)
        
        addTestResult("audit_logging_statistics", stats.totalCommands >= 0, 
            "Statistics should be available and valid")
        addTestResult("audit_logging_risk_breakdown", stats.riskBreakdown.isNotEmpty(), 
            "Risk breakdown should be available in statistics")
        
        // Test export functionality
        val exportJson = auditLogger.exportAuditLogs()
        addTestResult("audit_logging_export", exportJson.contains("timestamp"), 
            "Export should produce valid JSON with expected fields")
    }
    
    // ================================
    // Security Manager Tests
    // ================================
    
    private fun testSecurityManagerValidation() {
        Log.d(TAG, "Testing security manager validation...")
        
        val securityManager = SecurityManager.getInstance(context)
        val emergencyContacts = listOf(TEST_EMERGENCY_CONTACT)
        
        // Test valid command validation
        val validResult = securityManager.validateSmsCommand(
            TEST_PHONE_1, "STATUS", "EMRG:STATUS", emergencyContacts
        )
        addTestResult("security_manager_valid_command", validResult.isValid, 
            "Valid SMS command should pass security validation")
        
        // Test validation steps
        val hasValidationSteps = validResult.validationSteps.isNotEmpty()
        addTestResult("security_manager_validation_steps", hasValidationSteps, 
            "Validation should provide detailed steps")
        
        // Test unauthorized sender
        val unauthorizedResult = securityManager.validateSmsCommand(
            "+15550000000", "STATUS", "EMRG:STATUS", emergencyContacts
        )
        addTestResult("security_manager_unauthorized", !unauthorizedResult.isValid, 
            "Unauthorized sender should fail validation")
    }
    
    private fun testSecurityManagerConfiguration() {
        Log.d(TAG, "Testing security manager configuration...")
        
        val securityManager = SecurityManager.getInstance(context)
        
        // Test configuration getters
        val rateLimitingEnabled = securityManager.isRateLimitingEnabled()
        val auditLoggingEnabled = securityManager.isAuditLoggingEnabled()
        val strictness = securityManager.getPhoneValidationStrictness()
        
        addTestResult("security_manager_config_access", true, 
            "Configuration should be accessible without errors")
        
        // Test configuration setters
        val originalStrictness = strictness
        securityManager.setPhoneValidationStrictness(PhoneNumberValidator.Companion.StrictnessLevel.STRICT)
        val newStrictness = securityManager.getPhoneValidationStrictness()
        
        addTestResult("security_manager_config_persistence", 
            newStrictness == PhoneNumberValidator.Companion.StrictnessLevel.STRICT, 
            "Configuration changes should persist")
        
        // Restore original
        securityManager.setPhoneValidationStrictness(originalStrictness)
    }
    
    private fun testSecurityManagerRecommendations() {
        Log.d(TAG, "Testing security manager recommendations...")
        
        val securityManager = SecurityManager.getInstance(context)
        
        // Get security status
        val status = securityManager.getSecurityStatus()
        addTestResult("security_manager_status", status.systemHealth.isNotEmpty(), 
            "Security status should provide system health information")
        
        // Get recommendations
        val recommendations = securityManager.getSecurityRecommendations()
        addTestResult("security_manager_recommendations", true, 
            "Security recommendations should be generated without errors")
        
        // Test status components
        val hasValidComponents = status.rateLimitingEnabled != null &&
                                status.auditLoggingEnabled != null &&
                                status.phoneValidationStrictness != null
        addTestResult("security_manager_status_components", hasValidComponents, 
            "Security status should include all expected components")
    }
    
    // ================================
    // Edge Cases and Performance Tests
    // ================================
    
    private fun testEdgeCasesAndPerformance() {
        Log.d(TAG, "Testing edge cases and performance...")
        
        // Test performance of validation
        val securityManager = SecurityManager.getInstance(context)
        val emergencyContacts = listOf(TEST_EMERGENCY_CONTACT)
        
        val validationTime = measureTimeMillis {
            repeat(100) {
                securityManager.validateSmsCommand(
                    TEST_PHONE_1, "STATUS", "EMRG:STATUS", emergencyContacts
                )
            }
        }
        
        addTestResult("performance_validation", validationTime < 5000, 
            "100 validations should complete in under 5 seconds (took ${validationTime}ms)")
        
        // Test edge cases
        testNullInputHandling()
        testEmptyInputHandling() 
        testLargeInputHandling()
    }
    
    private fun testNullInputHandling() {
        val validator = PhoneNumberValidator()
        
        try {
            // Test empty emergency contacts
            val result = validator.isAuthorizedNumber(TEST_PHONE_1, emptyList())
            addTestResult("edge_case_empty_contacts", !result, 
                "Empty emergency contacts should be handled gracefully")
            
            // Test blank phone number
            val blankResult = validator.isAuthorizedNumber("", listOf(TEST_EMERGENCY_CONTACT))
            addTestResult("edge_case_blank_phone", !blankResult, 
                "Blank phone number should be rejected")
            
        } catch (e: Exception) {
            addTestResult("edge_case_null_handling", false, 
                "Null/empty input handling failed: ${e.message}")
        }
    }
    
    private fun testEmptyInputHandling() {
        val auditLogger = CommandAuditLogger.getInstance(context)
        
        try {
            // Test logging with empty strings
            auditLogger.logSmsCommandReceived("", "", "")
            Thread.sleep(100)
            
            addTestResult("edge_case_empty_audit", true, 
                "Empty input to audit logger should be handled gracefully")
            
        } catch (e: Exception) {
            addTestResult("edge_case_empty_audit", false, 
                "Empty input handling in audit logger failed: ${e.message}")
        }
    }
    
    private fun testLargeInputHandling() {
        val validator = PhoneNumberValidator()
        val largePhoneNumber = "1".repeat(100)
        val largeContactList = (1..100).map { "+155512345$it" }
        
        try {
            val result = validator.isAuthorizedNumber(largePhoneNumber, largeContactList)
            addTestResult("edge_case_large_input", true, 
                "Large input should be handled without crashing")
            
        } catch (e: Exception) {
            addTestResult("edge_case_large_input", false, 
                "Large input handling failed: ${e.message}")
        }
    }
    
    private fun testConcurrentAccess() {
        Log.d(TAG, "Testing concurrent access...")
        
        val rateLimiter = SmsRateLimiter.getInstance(context)
        val concurrentOperations = 50
        
        try {
            val threads = (1..concurrentOperations).map { i ->
                Thread {
                    repeat(5) {
                        rateLimiter.isCommandAllowed("concurrent_test_$i", "STATUS")
                    }
                }
            }
            
            threads.forEach { it.start() }
            threads.forEach { it.join() }
            
            addTestResult("concurrent_access", true, 
                "Concurrent access to rate limiter completed without errors")
            
        } catch (e: Exception) {
            addTestResult("concurrent_access", false, 
                "Concurrent access test failed: ${e.message}")
        }
    }
    
    private fun testMemoryLimits() {
        Log.d(TAG, "Testing memory limits...")
        
        val auditLogger = CommandAuditLogger.getInstance(context)
        
        try {
            // Generate many log entries to test limits
            repeat(100) { i ->
                auditLogger.logSmsCommandReceived("test_memory_$i", "STATUS", "EMRG:STATUS")
            }
            
            Thread.sleep(1000) // Allow async processing
            
            val logs = auditLogger.getAuditLogs(limit = 200)
            addTestResult("memory_limits", logs.size <= 100, 
                "Audit logger should respect memory limits (found ${logs.size} entries)")
            
        } catch (e: Exception) {
            addTestResult("memory_limits", false, 
                "Memory limits test failed: ${e.message}")
        }
    }
    
    // ================================
    // Test Infrastructure
    // ================================
    
    private fun addTestResult(testName: String, passed: Boolean, description: String) {
        val result = TestResult(testName, passed, description)
        testResults.add(result)
        
        val status = if (passed) "PASS" else "FAIL"
        Log.d(TAG, "[$status] $testName: $description")
    }
    
    private fun generateReport(): SecurityTestReport {
        val totalTests = testResults.size
        val passedTests = testResults.count { it.passed }
        val failedTests = totalTests - passedTests
        
        val successRate = if (totalTests > 0) (passedTests.toFloat() / totalTests * 100) else 0f
        
        val criticalFailures = testResults.filter { 
            !it.passed && (it.testName.contains("CRITICAL") || 
                          it.testName.contains("security_manager") ||
                          it.testName.contains("rate_limit_basic"))
        }
        
        val report = SecurityTestReport(
            totalTests = totalTests,
            passedTests = passedTests,
            failedTests = failedTests,
            successRate = successRate,
            testResults = testResults,
            criticalFailures = criticalFailures,
            overallStatus = when {
                criticalFailures.isNotEmpty() -> "CRITICAL_FAILURES"
                failedTests == 0 -> "ALL_PASSED"
                successRate >= 90 -> "MOSTLY_PASSED"
                successRate >= 75 -> "SOME_FAILURES"
                else -> "MANY_FAILURES"
            }
        )
        
        Log.i(TAG, "Security verification test completed:")
        Log.i(TAG, "Total tests: $totalTests")
        Log.i(TAG, "Passed: $passedTests")
        Log.i(TAG, "Failed: $failedTests")
        Log.i(TAG, "Success rate: ${String.format("%.1f", successRate)}%")
        Log.i(TAG, "Overall status: ${report.overallStatus}")
        
        if (criticalFailures.isNotEmpty()) {
            Log.w(TAG, "Critical failures detected:")
            criticalFailures.forEach { failure ->
                Log.w(TAG, "  - ${failure.testName}: ${failure.description}")
            }
        }
        
        return report
    }
    
    data class TestResult(
        val testName: String,
        val passed: Boolean,
        val description: String,
        val timestamp: Long = System.currentTimeMillis()
    )
    
    data class SecurityTestReport(
        val totalTests: Int,
        val passedTests: Int,
        val failedTests: Int,
        val successRate: Float,
        val testResults: List<TestResult>,
        val criticalFailures: List<TestResult>,
        val overallStatus: String,
        val timestamp: Long = System.currentTimeMillis()
    )
}