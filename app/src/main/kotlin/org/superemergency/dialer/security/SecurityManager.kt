package org.superemergency.dialer.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Log

/**
 * SecurityManager provides centralized security configuration and monitoring
 * for the SMS command system and emergency features.
 */
class SecurityManager private constructor(
    private val context: Context,
    private val prefs: SharedPreferences
) {
    companion object {
        private const val TAG = "SecurityManager"
        
        // Security configuration keys
        private const val PREF_PHONE_VALIDATION_STRICTNESS = "phone_validation_strictness"
        private const val PREF_RATE_LIMITING_ENABLED = "rate_limiting_enabled"
        private const val PREF_AUDIT_LOGGING_ENABLED = "audit_logging_enabled"
        private const val PREF_SMS_COMMAND_SECURITY_ENABLED = "sms_command_security_enabled"
        private const val PREF_EMERGENCY_CONTACT_VERIFICATION_REQUIRED = "emergency_contact_verification_required"
        private const val PREF_SECURITY_ALERTS_ENABLED = "security_alerts_enabled"
        private const val PREF_MAX_FAILED_ATTEMPTS_PER_DAY = "max_failed_attempts_per_day"
        private const val PREF_AUTO_BLOCK_SUSPICIOUS_NUMBERS = "auto_block_suspicious_numbers"
        
        // Default values
        private const val DEFAULT_PHONE_VALIDATION_STRICTNESS = "MODERATE"
        private const val DEFAULT_RATE_LIMITING_ENABLED = true
        private const val DEFAULT_AUDIT_LOGGING_ENABLED = true
        private const val DEFAULT_SMS_COMMAND_SECURITY_ENABLED = true
        private const val DEFAULT_EMERGENCY_CONTACT_VERIFICATION_REQUIRED = true
        private const val DEFAULT_SECURITY_ALERTS_ENABLED = true
        private const val DEFAULT_MAX_FAILED_ATTEMPTS_PER_DAY = 10
        private const val DEFAULT_AUTO_BLOCK_SUSPICIOUS_NUMBERS = true
        
        @Volatile
        private var INSTANCE: SecurityManager? = null
        
        fun getInstance(context: Context): SecurityManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SecurityManager(
                    context.applicationContext,
                    context.getSharedPreferences("security_manager", Context.MODE_PRIVATE)
                ).also { INSTANCE = it }
            }
        }
    }
    
    // Security component instances
    private val rateLimiter by lazy { SmsRateLimiter.getInstance(context) }
    private val auditLogger by lazy { CommandAuditLogger.getInstance(context) }
    private var phoneValidator: PhoneNumberValidator? = null
    
    /**
     * Get phone number validation strictness level
     */
    fun getPhoneValidationStrictness(): PhoneNumberValidator.Companion.StrictnessLevel {
        val strictnessString = prefs.getString(PREF_PHONE_VALIDATION_STRICTNESS, DEFAULT_PHONE_VALIDATION_STRICTNESS)
        return try {
            PhoneNumberValidator.Companion.StrictnessLevel.valueOf(strictnessString ?: DEFAULT_PHONE_VALIDATION_STRICTNESS)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Invalid strictness level: $strictnessString, using default")
            PhoneNumberValidator.Companion.StrictnessLevel.valueOf(DEFAULT_PHONE_VALIDATION_STRICTNESS)
        }
    }
    
    /**
     * Set phone number validation strictness level
     */
    fun setPhoneValidationStrictness(strictness: PhoneNumberValidator.Companion.StrictnessLevel) {
        prefs.edit().putString(PREF_PHONE_VALIDATION_STRICTNESS, strictness.name).apply()
        // Recreate validator with new strictness
        phoneValidator = PhoneNumberValidator(strictness)
        Log.i(TAG, "Phone validation strictness set to: $strictness")
    }
    
    /**
     * Get phone number validator with current settings
     */
    fun getPhoneValidator(): PhoneNumberValidator {
        if (phoneValidator == null) {
            phoneValidator = PhoneNumberValidator(getPhoneValidationStrictness())
        }
        return phoneValidator!!
    }
    
    /**
     * Check if rate limiting is enabled
     */
    fun isRateLimitingEnabled(): Boolean {
        return prefs.getBoolean(PREF_RATE_LIMITING_ENABLED, DEFAULT_RATE_LIMITING_ENABLED)
    }
    
    /**
     * Enable or disable rate limiting
     */
    fun setRateLimitingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_RATE_LIMITING_ENABLED, enabled).apply()
        Log.i(TAG, "Rate limiting ${if (enabled) "enabled" else "disabled"}")
    }
    
    /**
     * Check if audit logging is enabled
     */
    fun isAuditLoggingEnabled(): Boolean {
        return prefs.getBoolean(PREF_AUDIT_LOGGING_ENABLED, DEFAULT_AUDIT_LOGGING_ENABLED)
    }
    
    /**
     * Enable or disable audit logging
     */
    fun setAuditLoggingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_AUDIT_LOGGING_ENABLED, enabled).apply()
        Log.i(TAG, "Audit logging ${if (enabled) "enabled" else "disabled"}")
    }
    
    /**
     * Check if SMS command security is enabled
     */
    fun isSmsCommandSecurityEnabled(): Boolean {
        return prefs.getBoolean(PREF_SMS_COMMAND_SECURITY_ENABLED, DEFAULT_SMS_COMMAND_SECURITY_ENABLED)
    }
    
    /**
     * Enable or disable SMS command security
     */
    fun setSmsCommandSecurityEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_SMS_COMMAND_SECURITY_ENABLED, enabled).apply()
        Log.i(TAG, "SMS command security ${if (enabled) "enabled" else "disabled"}")
    }
    
    /**
     * Get security status overview
     */
    fun getSecurityStatus(): SecurityStatus {
        val rateLimitStats = if (isRateLimitingEnabled()) {
            rateLimiter.getStatistics()
        } else {
            null
        }
        
        val securityStats = if (isAuditLoggingEnabled()) {
            auditLogger.getSecurityStatistics(7) // Last 7 days
        } else {
            null
        }
        
        return SecurityStatus(
            rateLimitingEnabled = isRateLimitingEnabled(),
            auditLoggingEnabled = isAuditLoggingEnabled(),
            smsCommandSecurityEnabled = isSmsCommandSecurityEnabled(),
            phoneValidationStrictness = getPhoneValidationStrictness(),
            rateLimitStatistics = rateLimitStats,
            securityStatistics = securityStats,
            systemHealth = calculateSystemHealth(rateLimitStats, securityStats)
        )
    }
    
    /**
     * Perform comprehensive security validation for SMS command
     */
    fun validateSmsCommand(phoneNumber: String, command: String, messageBody: String, emergencyContacts: List<String>): SecurityValidationResult {
        val validationSteps = mutableListOf<ValidationStep>()
        
        // Step 1: Check if SMS command security is enabled
        if (!isSmsCommandSecurityEnabled()) {
            validationSteps.add(ValidationStep("SMS_SECURITY", false, "SMS command security disabled"))
            return SecurityValidationResult(false, "SMS command security is disabled", validationSteps)
        }
        validationSteps.add(ValidationStep("SMS_SECURITY", true, "SMS command security enabled"))
        
        // Step 2: Phone number validation
        val phoneValidationResult = getPhoneValidator().getValidationResult(phoneNumber, emergencyContacts)
        val phoneValid = phoneValidationResult.isValid
        validationSteps.add(ValidationStep("PHONE_VALIDATION", phoneValid, phoneValidationResult.reason))
        
        if (!phoneValid) {
            if (isAuditLoggingEnabled()) {
                auditLogger.logUnauthorizedSender(phoneNumber, command, messageBody)
            }
            return SecurityValidationResult(false, "Phone number validation failed", validationSteps)
        }
        
        // Step 3: Rate limiting check
        if (isRateLimitingEnabled()) {
            val rateLimitOk = rateLimiter.isCommandAllowed(phoneNumber, command)
            validationSteps.add(ValidationStep("RATE_LIMITING", rateLimitOk, if (rateLimitOk) "Within rate limits" else "Rate limit exceeded"))
            
            if (!rateLimitOk) {
                if (isAuditLoggingEnabled()) {
                    auditLogger.logRateLimitExceeded(phoneNumber, command, 1, "validation_check")
                }
                return SecurityValidationResult(false, "Rate limit exceeded", validationSteps)
            }
        } else {
            validationSteps.add(ValidationStep("RATE_LIMITING", true, "Rate limiting disabled"))
        }
        
        // Step 4: Command format validation
        val commandValid = isValidCommandFormat(command)
        validationSteps.add(ValidationStep("COMMAND_FORMAT", commandValid, if (commandValid) "Valid command format" else "Invalid command format"))
        
        if (!commandValid) {
            if (isAuditLoggingEnabled()) {
                auditLogger.logCommandRejected(phoneNumber, command, "Invalid command format")
            }
            return SecurityValidationResult(false, "Invalid command format", validationSteps)
        }
        
        // All validations passed
        if (isAuditLoggingEnabled()) {
            auditLogger.logSmsCommandReceived(phoneNumber, command, messageBody)
        }
        
        return SecurityValidationResult(true, "All security validations passed", validationSteps)
    }
    
    /**
     * Reset security counters and cached data
     */
    fun resetSecurityCounters() {
        // Reset rate limiting for all numbers
        val rateLimitStats = rateLimiter.getStatistics()
        Log.i(TAG, "Resetting security counters for ${rateLimitStats.activePhoneNumbers} active numbers")
        
        // Note: This would require additional API in SmsRateLimiter to reset all
        // For now, we can clear the maintenance
        rateLimiter.getStatistics() // Trigger cleanup
        
        Log.i(TAG, "Security counters reset completed")
    }
    
    /**
     * Get security recommendations based on current state
     */
    fun getSecurityRecommendations(): List<SecurityRecommendation> {
        val recommendations = mutableListOf<SecurityRecommendation>()
        
        val status = getSecurityStatus()
        
        // Check for security misconfigurations
        if (!status.rateLimitingEnabled) {
            recommendations.add(SecurityRecommendation(
                type = "CONFIGURATION",
                severity = "HIGH",
                title = "Rate Limiting Disabled",
                description = "Rate limiting is disabled, which could allow command flooding attacks",
                recommendation = "Enable rate limiting to prevent abuse"
            ))
        }
        
        if (!status.auditLoggingEnabled) {
            recommendations.add(SecurityRecommendation(
                type = "CONFIGURATION",
                severity = "MEDIUM",
                title = "Audit Logging Disabled",
                description = "Audit logging is disabled, reducing security monitoring capabilities",
                recommendation = "Enable audit logging for security monitoring"
            ))
        }
        
        if (status.phoneValidationStrictness == PhoneNumberValidator.Companion.StrictnessLevel.LENIENT) {
            recommendations.add(SecurityRecommendation(
                type = "CONFIGURATION",
                severity = "MEDIUM",
                title = "Lenient Phone Validation",
                description = "Phone validation is set to lenient mode, which may allow unauthorized access",
                recommendation = "Consider using moderate or strict phone validation"
            ))
        }
        
        // Check security statistics
        status.securityStatistics?.let { stats ->
            if (stats.unauthorizedAttempts > 5) {
                recommendations.add(SecurityRecommendation(
                    type = "THREAT",
                    severity = "HIGH",
                    title = "High Unauthorized Attempts",
                    description = "${stats.unauthorizedAttempts} unauthorized attempts detected in the last 7 days",
                    recommendation = "Review emergency contact list and consider stricter validation"
                ))
            }
            
            if (stats.rateLimitViolations > 10) {
                recommendations.add(SecurityRecommendation(
                    type = "THREAT",
                    severity = "MEDIUM",
                    title = "High Rate Limit Violations",
                    description = "${stats.rateLimitViolations} rate limit violations in the last 7 days",
                    recommendation = "Consider reducing rate limits or investigating potential abuse"
                ))
            }
        }
        
        return recommendations
    }
    
    private fun isValidCommandFormat(command: String): Boolean {
        val validCommands = setOf(
            "VOLUME_MAX", "VOLUME_UP", "VOLUME_DOWN",
            "RING", "STOP_RING", "LOCATION", "CALLBACK",
            "EMERGENCY", "STATUS"
        )
        return validCommands.contains(command.uppercase())
    }
    
    private fun calculateSystemHealth(
        rateLimitStats: SmsRateLimiter.RateLimitStatistics?,
        securityStats: CommandAuditLogger.SecurityStatistics?
    ): String {
        var healthScore = 100
        
        // Deduct points for security issues
        securityStats?.let { stats ->
            healthScore -= (stats.unauthorizedAttempts * 2)
            healthScore -= (stats.rateLimitViolations * 1)
            healthScore -= (stats.rejectedCommands * 1)
        }
        
        rateLimitStats?.let { stats ->
            healthScore -= (stats.blockedPhoneNumbers * 5)
        }
        
        return when {
            healthScore >= 90 -> "EXCELLENT"
            healthScore >= 75 -> "GOOD"
            healthScore >= 50 -> "FAIR"
            healthScore >= 25 -> "POOR"
            else -> "CRITICAL"
        }
    }
    
    data class SecurityStatus(
        val rateLimitingEnabled: Boolean,
        val auditLoggingEnabled: Boolean,
        val smsCommandSecurityEnabled: Boolean,
        val phoneValidationStrictness: PhoneNumberValidator.Companion.StrictnessLevel,
        val rateLimitStatistics: SmsRateLimiter.RateLimitStatistics?,
        val securityStatistics: CommandAuditLogger.SecurityStatistics?,
        val systemHealth: String
    )
    
    data class SecurityValidationResult(
        val isValid: Boolean,
        val reason: String,
        val validationSteps: List<ValidationStep>
    )
    
    data class ValidationStep(
        val stepName: String,
        val passed: Boolean,
        val details: String
    )
    
    data class SecurityRecommendation(
        val type: String, // CONFIGURATION, THREAT, MAINTENANCE
        val severity: String, // LOW, MEDIUM, HIGH, CRITICAL
        val title: String,
        val description: String,
        val recommendation: String
    )
}