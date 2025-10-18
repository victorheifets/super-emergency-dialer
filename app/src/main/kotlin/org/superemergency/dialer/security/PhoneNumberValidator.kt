package org.superemergency.dialer.security

import android.util.Log

/**
 * PhoneNumberValidator provides enhanced phone number validation and matching
 * with configurable strictness levels for emergency contact verification.
 */
class PhoneNumberValidator {
    companion object {
        private const val TAG = "PhoneNumberValidator"
        
        // Validation strictness levels
        enum class StrictnessLevel {
            LENIENT,    // Basic normalization and suffix matching
            MODERATE,   // E.164 format validation with country codes
            STRICT      // Exact format matching with comprehensive validation
        }
        
        // Default configuration
        private val DEFAULT_STRICTNESS = StrictnessLevel.MODERATE
        private const val MIN_PHONE_LENGTH = 7
        private const val MAX_PHONE_LENGTH = 15
        
        // Common country codes for enhanced validation
        private val COMMON_COUNTRY_CODES = setOf(
            "1",    // US/Canada
            "44",   // UK
            "49",   // Germany
            "33",   // France
            "39",   // Italy
            "34",   // Spain
            "31",   // Netherlands
            "46",   // Sweden
            "47",   // Norway
            "45",   // Denmark
            "358",  // Finland
            "91",   // India
            "86",   // China
            "81",   // Japan
            "82",   // South Korea
            "61",   // Australia
            "64"    // New Zealand
        )
    }
    
    private val strictnessLevel: StrictnessLevel
    
    constructor(strictnessLevel: StrictnessLevel = DEFAULT_STRICTNESS) {
        this.strictnessLevel = strictnessLevel
    }
    
    /**
     * Validate if a phone number matches an emergency contact with enhanced security
     */
    fun isAuthorizedNumber(incomingNumber: String, emergencyContacts: List<String>): Boolean {
        if (incomingNumber.isBlank() || emergencyContacts.isEmpty()) {
            return false
        }
        
        val normalizedIncoming = normalizePhoneNumber(incomingNumber)
        
        // Validate incoming number format
        if (!isValidPhoneNumberFormat(normalizedIncoming)) {
            Log.w(TAG, "Invalid incoming phone number format: $incomingNumber")
            return false
        }
        
        return emergencyContacts.any { contact ->
            val normalizedContact = normalizePhoneNumber(contact)
            
            // Validate contact format
            if (!isValidPhoneNumberFormat(normalizedContact)) {
                Log.w(TAG, "Invalid emergency contact format: $contact")
                return@any false
            }
            
            // Perform matching based on strictness level
            when (strictnessLevel) {
                StrictnessLevel.LENIENT -> isLenientMatch(normalizedIncoming, normalizedContact)
                StrictnessLevel.MODERATE -> isModerateMatch(normalizedIncoming, normalizedContact)
                StrictnessLevel.STRICT -> isStrictMatch(normalizedIncoming, normalizedContact)
            }
        }
    }
    
    /**
     * Normalize phone number by removing non-digits and applying basic formatting
     */
    fun normalizePhoneNumber(phoneNumber: String): String {
        // Remove all non-digit characters
        val digitsOnly = phoneNumber.replace(Regex("[^\\d]"), "")
        
        // Handle common prefixes
        return when {
            // Remove leading + and 00 international prefixes
            digitsOnly.startsWith("00") -> digitsOnly.substring(2)
            // Keep as is for other cases
            else -> digitsOnly
        }
    }
    
    /**
     * Validate phone number format based on international standards
     */
    fun isValidPhoneNumberFormat(phoneNumber: String): Boolean {
        val normalized = normalizePhoneNumber(phoneNumber)
        
        // Basic length check
        if (normalized.length < MIN_PHONE_LENGTH || normalized.length > MAX_PHONE_LENGTH) {
            return false
        }
        
        // Must contain only digits
        if (!normalized.matches(Regex("^\\d+$"))) {
            return false
        }
        
        // Enhanced validation based on strictness
        return when (strictnessLevel) {
            StrictnessLevel.LENIENT -> true // Basic checks passed
            StrictnessLevel.MODERATE -> isValidE164Format(normalized)
            StrictnessLevel.STRICT -> isValidE164Format(normalized) && hasValidCountryCode(normalized)
        }
    }
    
    /**
     * Get detailed validation result with diagnostic information
     */
    fun getValidationResult(incomingNumber: String, emergencyContacts: List<String>): ValidationResult {
        val normalizedIncoming = normalizePhoneNumber(incomingNumber)
        
        if (!isValidPhoneNumberFormat(normalizedIncoming)) {
            return ValidationResult(
                isValid = false,
                reason = "Invalid phone number format",
                normalizedNumber = normalizedIncoming,
                matchedContact = null
            )
        }
        
        for (contact in emergencyContacts) {
            val normalizedContact = normalizePhoneNumber(contact)
            
            if (!isValidPhoneNumberFormat(normalizedContact)) {
                Log.w(TAG, "Skipping invalid emergency contact: $contact")
                continue
            }
            
            val isMatch = when (strictnessLevel) {
                StrictnessLevel.LENIENT -> isLenientMatch(normalizedIncoming, normalizedContact)
                StrictnessLevel.MODERATE -> isModerateMatch(normalizedIncoming, normalizedContact)
                StrictnessLevel.STRICT -> isStrictMatch(normalizedIncoming, normalizedContact)
            }
            
            if (isMatch) {
                return ValidationResult(
                    isValid = true,
                    reason = "Matched emergency contact",
                    normalizedNumber = normalizedIncoming,
                    matchedContact = contact
                )
            }
        }
        
        return ValidationResult(
            isValid = false,
            reason = "No matching emergency contact found",
            normalizedNumber = normalizedIncoming,
            matchedContact = null
        )
    }
    
    private fun isLenientMatch(incoming: String, contact: String): Boolean {
        // Allow suffix matching (last 7-10 digits)
        val minMatchLength = 7
        val maxMatchLength = 10
        
        for (length in minMatchLength..maxMatchLength) {
            if (incoming.length >= length && contact.length >= length) {
                val incomingSuffix = incoming.takeLast(length)
                val contactSuffix = contact.takeLast(length)
                
                if (incomingSuffix == contactSuffix) {
                    Log.d(TAG, "Lenient match found: suffix $incomingSuffix")
                    return true
                }
            }
        }
        
        return false
    }
    
    private fun isModerateMatch(incoming: String, contact: String): Boolean {
        // Exact match after normalization OR suffix match with country code handling
        if (incoming == contact) {
            return true
        }
        
        // Handle country code variations
        val incomingVariants = generateCountryCodeVariants(incoming)
        val contactVariants = generateCountryCodeVariants(contact)
        
        for (incomingVariant in incomingVariants) {
            for (contactVariant in contactVariants) {
                if (incomingVariant == contactVariant) {
                    Log.d(TAG, "Moderate match found: $incomingVariant == $contactVariant")
                    return true
                }
            }
        }
        
        return false
    }
    
    private fun isStrictMatch(incoming: String, contact: String): Boolean {
        // Exact match only after full normalization
        return incoming == contact
    }
    
    private fun isValidE164Format(phoneNumber: String): Boolean {
        // E.164 format: up to 15 digits, starting with country code
        if (phoneNumber.length > 15) {
            return false
        }
        
        // Should not start with 0 (except for some specific cases)
        if (phoneNumber.startsWith("0") && phoneNumber.length > 1) {
            // Allow if it's a valid country code starting with 0
            return false
        }
        
        return true
    }
    
    private fun hasValidCountryCode(phoneNumber: String): Boolean {
        // Check if number starts with a known country code
        for (countryCode in COMMON_COUNTRY_CODES) {
            if (phoneNumber.startsWith(countryCode)) {
                // Ensure remaining digits form a valid national number
                val nationalNumber = phoneNumber.substring(countryCode.length)
                if (nationalNumber.length >= 6 && nationalNumber.length <= 12) {
                    return true
                }
            }
        }
        
        return false
    }
    
    private fun generateCountryCodeVariants(phoneNumber: String): Set<String> {
        val variants = mutableSetOf<String>()
        variants.add(phoneNumber)
        
        // If number doesn't start with country code, try adding common ones
        if (!hasValidCountryCode(phoneNumber)) {
            // Add US country code if it looks like a US number
            if (phoneNumber.length == 10) {
                variants.add("1$phoneNumber")
            }
        }
        
        // If number starts with country code, also try without it
        for (countryCode in COMMON_COUNTRY_CODES) {
            if (phoneNumber.startsWith(countryCode)) {
                val withoutCountryCode = phoneNumber.substring(countryCode.length)
                if (withoutCountryCode.length >= 7) {
                    variants.add(withoutCountryCode)
                }
                break
            }
        }
        
        return variants
    }
    
    data class ValidationResult(
        val isValid: Boolean,
        val reason: String,
        val normalizedNumber: String,
        val matchedContact: String?
    )
}