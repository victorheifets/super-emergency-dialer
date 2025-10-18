package org.superemergency.dialer.security

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Instrumented security tests that run on Android device/emulator
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class SecurityInstrumentedTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var securityManager: SecurityManager

    @Inject
    lateinit var rateLimiter: SmsRateLimiter

    @Inject
    lateinit var auditLogger: CommandAuditLogger

    @Inject
    lateinit var phoneValidator: PhoneNumberValidator

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setup() {
        hiltRule.inject()
        
        // Reset security state
        securityManager.setSmsCommandSecurityEnabled(true)
        securityManager.setRateLimitingEnabled(true)
        securityManager.setAuditLoggingEnabled(true)
        rateLimiter.resetRateLimit("security_test_phone")
    }

    @Test
    fun securityManager_fullValidationWorkflow() = runTest {
        val phoneNumber = "+15551234567"
        val emergencyContacts = listOf(phoneNumber, "+15559876543")
        val command = "STATUS"
        val messageBody = "EMRG:STATUS"

        // Test successful validation
        val result = securityManager.validateSmsCommand(phoneNumber, command, messageBody, emergencyContacts)

        assertThat(result.isValid).isTrue()
        assertThat(result.validationSteps).hasSize(4)
        assertThat(result.validationSteps.all { it.passed }).isTrue()

        // Verify audit log creation with timeout
        val latch = CountDownLatch(1)
        Thread {
            Thread.sleep(1000) // Allow async logging
            val logs = auditLogger.getAuditLogs(limit = 10)
            if (logs.any { it.phoneNumber == phoneNumber && it.command == command }) {
                latch.countDown()
            }
        }.start()

        assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue()
    }

    @Test
    fun rateLimiter_deviceSpecificBehavior() = runTest {
        val phoneNumber = "+15551234567"
        val command = "STATUS"

        // Test rate limiting on actual device
        val results = mutableListOf<Boolean>()
        repeat(10) {
            results.add(rateLimiter.isCommandAllowed(phoneNumber, command))
        }

        // Should have exactly 5 allowed commands (minute limit)
        assertThat(results.count { it }).isEqualTo(5)
        assertThat(results.count { !it }).isEqualTo(5)
    }

    @Test
    fun auditLogger_persistenceOnDevice() = runTest {
        val phoneNumber = "+15551234567"
        val command = "DEVICE_TEST"
        val messageBody = "EMRG:DEVICE_TEST"

        // Log a unique event
        auditLogger.logSmsCommandReceived(phoneNumber, command, messageBody)

        // Wait for async persistence
        Thread.sleep(2000)

        // Verify persistence across app restarts by creating new instance
        val newAuditLogger = CommandAuditLogger.getInstance(context)
        val logs = newAuditLogger.getAuditLogs(limit = 100)

        assertThat(logs.any { it.command == command && it.phoneNumber == phoneNumber }).isTrue()
    }

    @Test
    fun phoneValidator_realDevicePhoneFormats() = runTest {
        val emergencyContacts = listOf("+15551234567", "+447700900123", "+33123456789")

        // Test various real-world phone formats
        val testCases = mapOf(
            "+1 (555) 123-4567" to true,
            "555-123-4567" to true,
            "+44 77 0090 0123" to true,
            "07700 900123" to false, // UK local format without country code
            "+33 1 23 45 67 89" to true,
            "01 23 45 67 89" to false, // French local format
            "not-a-phone" to false,
            "" to false
        )

        testCases.forEach { (phoneNumber, shouldBeValid) ->
            val result = phoneValidator.isAuthorizedNumber(phoneNumber, emergencyContacts)
            assertThat(result).withMessage("Phone: $phoneNumber").isEqualTo(shouldBeValid)
        }
    }

    @Test
    fun securityManager_configurationPersistence() = runTest {
        // Change security settings
        securityManager.setPhoneValidationStrictness(PhoneNumberValidator.Companion.StrictnessLevel.STRICT)
        securityManager.setRateLimitingEnabled(false)
        securityManager.setAuditLoggingEnabled(false)

        // Create new instance to test persistence
        val newSecurityManager = SecurityManager.getInstance(context)

        assertThat(newSecurityManager.getPhoneValidationStrictness())
            .isEqualTo(PhoneNumberValidator.Companion.StrictnessLevel.STRICT)
        assertThat(newSecurityManager.isRateLimitingEnabled()).isFalse()
        assertThat(newSecurityManager.isAuditLoggingEnabled()).isFalse()

        // Restore defaults
        securityManager.setPhoneValidationStrictness(PhoneNumberValidator.Companion.StrictnessLevel.MODERATE)
        securityManager.setRateLimitingEnabled(true)
        securityManager.setAuditLoggingEnabled(true)
    }

    @Test
    fun rateLimiter_concurrentAccessOnDevice() = runTest {
        val phoneNumber = "+15551234567"
        val command = "CONCURRENT_TEST"
        val threadCount = 20
        val results = mutableListOf<Boolean>()
        val latch = CountDownLatch(threadCount)

        // Create concurrent threads
        repeat(threadCount) {
            Thread {
                val allowed = rateLimiter.isCommandAllowed(phoneNumber, command)
                synchronized(results) {
                    results.add(allowed)
                }
                latch.countDown()
            }.start()
        }

        // Wait for all threads to complete
        assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue()

        // Should have limited allowed requests
        assertThat(results).hasSize(threadCount)
        assertThat(results.count { it }).isAtMost(5)
    }

    @Test
    fun auditLogger_largeVolumeHandling() = runTest {
        val phoneNumber = "+15551234567"
        val baseCommand = "VOLUME_TEST"

        // Generate large volume of audit logs
        repeat(200) { i ->
            auditLogger.logSmsCommandReceived(phoneNumber, "$baseCommand$i", "EMRG:$baseCommand$i")
            if (i % 10 == 0) {
                Thread.sleep(10) // Small delay to prevent overwhelming
            }
        }

        // Wait for async processing
        Thread.sleep(5000)

        // Verify logs are properly limited and managed
        val logs = auditLogger.getAuditLogs(limit = 300)
        assertThat(logs.size).isAtMost(100) // Should respect internal limits

        // Verify most recent logs are preserved
        val recentCommands = logs.map { it.command }
        assertThat(recentCommands).contains("${baseCommand}199")
    }

    @Test
    fun securityManager_performanceUnderLoad() = runTest {
        val phoneNumber = "+15551234567"
        val emergencyContacts = listOf(phoneNumber)
        val command = "PERFORMANCE_TEST"
        val messageBody = "EMRG:PERFORMANCE_TEST"

        val startTime = System.currentTimeMillis()
        var successCount = 0
        
        // Perform many validations rapidly
        repeat(100) {
            val result = securityManager.validateSmsCommand(phoneNumber, command, messageBody, emergencyContacts)
            if (result.isValid || result.reason.contains("Rate limit")) {
                successCount++
            }
        }
        
        val endTime = System.currentTimeMillis()
        val duration = endTime - startTime

        // Performance expectations
        assertThat(duration).isLessThan(10000) // Should complete in under 10 seconds
        assertThat(successCount).isEqualTo(100) // All should be valid or rate limited
    }

    @Test
    fun phoneValidator_edgeCasesOnDevice() = runTest {
        val emergencyContacts = listOf("+15551234567")

        // Test edge cases specific to device environment
        val edgeCases = listOf(
            "0", // Single digit
            "00000000000000000000", // Very long number
            "+", // Just plus sign
            "++15551234567", // Double plus
            "+1-555-123-4567-ext123", // With extension
            "+1.555.123.4567", // Period separators
            "+1 555 123 4567", // Space separators
            "+1(555)123-4567", // Mixed formatting
            "tel:+15551234567", // URI format
            "sms:+15551234567" // SMS URI format
        )

        edgeCases.forEach { phoneNumber ->
            // Should not crash on any input
            try {
                val result = phoneValidator.isAuthorizedNumber(phoneNumber, emergencyContacts)
                assertThat(result).isNotNull()
            } catch (e: Exception) {
                // Should not throw unhandled exceptions
                assertThat(e).isInstanceOf(IllegalArgumentException::class.java)
            }
        }
    }

    @Test
    fun auditLogger_statisticsAccuracy() = runTest {
        val phoneNumber = "+15551234567"
        val unauthorizedPhone = "+15550000000"
        val emergencyContacts = listOf(phoneNumber)

        // Generate known audit events
        repeat(3) {
            auditLogger.logSmsCommandReceived(phoneNumber, "STATUS", "EMRG:STATUS")
        }
        
        repeat(2) {
            auditLogger.logUnauthorizedSender(unauthorizedPhone, "STATUS", "EMRG:STATUS")
        }
        
        repeat(1) {
            auditLogger.logRateLimitExceeded(phoneNumber, "STATUS", 6, "per_minute")
        }

        // Wait for async processing
        Thread.sleep(2000)

        val stats = auditLogger.getSecurityStatistics(1)

        assertThat(stats.totalCommands).isAtLeast(3)
        assertThat(stats.unauthorizedAttempts).isAtLeast(2)
        assertThat(stats.rateLimitViolations).isAtLeast(1)
    }

    @Test
    fun securityManager_systemHealthCalculation() = runTest {
        // Start with clean state for accurate health calculation
        rateLimiter.resetRateLimit("health_test_phone")
        
        val status = securityManager.getSecurityStatus()
        
        // Verify health calculation components
        assertThat(status.systemHealth).isIn(listOf("EXCELLENT", "GOOD", "FAIR", "POOR", "CRITICAL"))
        assertThat(status.rateLimitStatistics).isNotNull()
        assertThat(status.securityStatistics).isNotNull()
        
        // Generate some security issues
        val phoneNumber = "+15551234567"
        val emergencyContacts = listOf(phoneNumber)
        
        // Create unauthorized attempts
        repeat(5) {
            securityManager.validateSmsCommand("+15550000000", "STATUS", "EMRG:STATUS", emergencyContacts)
        }
        
        // Wait for processing
        Thread.sleep(1000)
        
        val degradedStatus = securityManager.getSecurityStatus()
        // Health should be impacted by unauthorized attempts
        assertThat(degradedStatus.securityStatistics?.unauthorizedAttempts).isAtLeast(5)
    }
}