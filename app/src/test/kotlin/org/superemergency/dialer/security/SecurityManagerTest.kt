package org.superemergency.dialer.security

import android.content.Context
import android.content.SharedPreferences
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Unit tests for SecurityManager
 */
@RunWith(RobolectricTestRunner::class)
class SecurityManagerTest {

    private lateinit var context: Context
    private lateinit var mockPrefs: SharedPreferences
    private lateinit var mockEditor: SharedPreferences.Editor
    private lateinit var securityManager: SecurityManager

    @Before
    fun setup() {
        context = RuntimeEnvironment.getApplication()
        mockPrefs = mockk(relaxed = true)
        mockEditor = mockk(relaxed = true)
        
        every { mockPrefs.edit() } returns mockEditor
        every { mockEditor.putString(any(), any()) } returns mockEditor
        every { mockEditor.putBoolean(any(), any()) } returns mockEditor
        every { mockEditor.apply() } returns Unit
        
        // Create SecurityManager with mocked preferences
        securityManager = SecurityManager.getInstance(context)
    }

    @Test
    fun `getPhoneValidationStrictness returns correct default value`() {
        every { mockPrefs.getString("phone_validation_strictness", "MODERATE") } returns "MODERATE"
        
        val strictness = securityManager.getPhoneValidationStrictness()
        
        assertThat(strictness).isEqualTo(PhoneNumberValidator.Companion.StrictnessLevel.MODERATE)
    }

    @Test
    fun `setPhoneValidationStrictness saves preference correctly`() {
        securityManager.setPhoneValidationStrictness(PhoneNumberValidator.Companion.StrictnessLevel.STRICT)
        
        // Note: With singleton pattern, we can't easily mock the prefs after instance creation
        // This test would need refactoring to use dependency injection
        assertThat(securityManager.getPhoneValidationStrictness()).isEqualTo(PhoneNumberValidator.Companion.StrictnessLevel.STRICT)
    }

    @Test
    fun `isRateLimitingEnabled returns correct default value`() {
        assertThat(securityManager.isRateLimitingEnabled()).isTrue()
    }

    @Test
    fun `isAuditLoggingEnabled returns correct default value`() {
        assertThat(securityManager.isAuditLoggingEnabled()).isTrue()
    }

    @Test
    fun `validateSmsCommand rejects when security disabled`() {
        securityManager.setSmsCommandSecurityEnabled(false)
        
        val result = securityManager.validateSmsCommand(
            "+15551234567", 
            "STATUS", 
            "EMRG:STATUS", 
            listOf("+15551234567")
        )
        
        assertThat(result.isValid).isFalse()
        assertThat(result.reason).contains("disabled")
    }

    @Test
    fun `validateSmsCommand accepts valid command`() {
        securityManager.setSmsCommandSecurityEnabled(true)
        
        val result = securityManager.validateSmsCommand(
            "+15551234567", 
            "STATUS", 
            "EMRG:STATUS", 
            listOf("+15551234567")
        )
        
        assertThat(result.isValid).isTrue()
        assertThat(result.validationSteps).isNotEmpty()
    }

    @Test
    fun `validateSmsCommand rejects unauthorized phone number`() {
        securityManager.setSmsCommandSecurityEnabled(true)
        
        val result = securityManager.validateSmsCommand(
            "+15550000000", 
            "STATUS", 
            "EMRG:STATUS", 
            listOf("+15551234567")
        )
        
        assertThat(result.isValid).isFalse()
        assertThat(result.reason).contains("Phone number validation failed")
    }

    @Test
    fun `validateSmsCommand rejects invalid command format`() {
        securityManager.setSmsCommandSecurityEnabled(true)
        
        val result = securityManager.validateSmsCommand(
            "+15551234567", 
            "INVALID_COMMAND", 
            "EMRG:INVALID_COMMAND", 
            listOf("+15551234567")
        )
        
        assertThat(result.isValid).isFalse()
        assertThat(result.reason).contains("Invalid command format")
    }

    @Test
    fun `getSecurityStatus returns complete status`() {
        val status = securityManager.getSecurityStatus()
        
        assertThat(status.rateLimitingEnabled).isNotNull()
        assertThat(status.auditLoggingEnabled).isNotNull()
        assertThat(status.smsCommandSecurityEnabled).isNotNull()
        assertThat(status.phoneValidationStrictness).isNotNull()
        assertThat(status.systemHealth).isNotEmpty()
    }

    @Test
    fun `getSecurityRecommendations returns recommendations when issues exist`() {
        securityManager.setRateLimitingEnabled(false)
        securityManager.setAuditLoggingEnabled(false)
        
        val recommendations = securityManager.getSecurityRecommendations()
        
        assertThat(recommendations).isNotEmpty()
        assertThat(recommendations.any { it.title.contains("Rate Limiting") }).isTrue()
        assertThat(recommendations.any { it.title.contains("Audit Logging") }).isTrue()
    }

    @Test
    fun `getSecurityRecommendations handles lenient validation warning`() {
        securityManager.setPhoneValidationStrictness(PhoneNumberValidator.Companion.StrictnessLevel.LENIENT)
        
        val recommendations = securityManager.getSecurityRecommendations()
        
        assertThat(recommendations.any { it.title.contains("Lenient Phone Validation") }).isTrue()
    }

    @Test
    fun `resetSecurityCounters executes without error`() {
        // This is mainly testing that no exceptions are thrown
        securityManager.resetSecurityCounters()
        
        // If we get here without exception, the test passes
        assertThat(true).isTrue()
    }
}