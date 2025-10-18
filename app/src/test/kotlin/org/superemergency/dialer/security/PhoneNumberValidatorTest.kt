package org.superemergency.dialer.security

import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for PhoneNumberValidator
 */
class PhoneNumberValidatorTest {

    private lateinit var lenientValidator: PhoneNumberValidator
    private lateinit var moderateValidator: PhoneNumberValidator
    private lateinit var strictValidator: PhoneNumberValidator

    @Before
    fun setup() {
        lenientValidator = PhoneNumberValidator(PhoneNumberValidator.Companion.StrictnessLevel.LENIENT)
        moderateValidator = PhoneNumberValidator(PhoneNumberValidator.Companion.StrictnessLevel.MODERATE)
        strictValidator = PhoneNumberValidator(PhoneNumberValidator.Companion.StrictnessLevel.STRICT)
    }

    @Test
    fun `normalizePhoneNumber handles various formats correctly`() {
        val testCases = mapOf(
            "+1-555-123-4567" to "15551234567",
            "(555) 123-4567" to "5551234567",
            "555.123.4567" to "5551234567",
            "555 123 4567" to "5551234567",
            "+15551234567" to "15551234567",
            "5551234567" to "5551234567"
        )

        testCases.forEach { (input, expected) ->
            val result = moderateValidator.normalizePhoneNumber(input)
            assertThat(result).isEqualTo(expected)
        }
    }

    @Test
    fun `normalizePhoneNumber handles invalid input gracefully`() {
        val invalidInputs = listOf("", "abc", "123", "+++", "not-a-phone")
        
        invalidInputs.forEach { input ->
            val result = moderateValidator.normalizePhoneNumber(input)
            // Should return original string if normalization fails
            assertThat(result).isEqualTo(input)
        }
    }

    @Test
    fun `lenient validator matches partial numbers`() {
        val emergencyContacts = listOf("+15551234567", "+15559876543")
        
        // Should match suffix
        assertThat(lenientValidator.isAuthorizedNumber("1234567", emergencyContacts)).isTrue()
        assertThat(lenientValidator.isAuthorizedNumber("5551234567", emergencyContacts)).isTrue()
        assertThat(lenientValidator.isAuthorizedNumber("9876543", emergencyContacts)).isTrue()
        
        // Should not match unrelated numbers
        assertThat(lenientValidator.isAuthorizedNumber("1111111", emergencyContacts)).isFalse()
    }

    @Test
    fun `moderate validator handles country codes`() {
        val emergencyContacts = listOf("+15551234567", "+15559876543")
        
        // Should match with different formats
        assertThat(moderateValidator.isAuthorizedNumber("+15551234567", emergencyContacts)).isTrue()
        assertThat(moderateValidator.isAuthorizedNumber("15551234567", emergencyContacts)).isTrue()
        assertThat(moderateValidator.isAuthorizedNumber("5551234567", emergencyContacts)).isTrue()
        
        // Should not match different numbers
        assertThat(moderateValidator.isAuthorizedNumber("+15551111111", emergencyContacts)).isFalse()
    }

    @Test
    fun `strict validator requires exact match`() {
        val emergencyContacts = listOf("+15551234567", "+15559876543")
        
        // Should match exact format only
        assertThat(strictValidator.isAuthorizedNumber("+15551234567", emergencyContacts)).isTrue()
        assertThat(strictValidator.isAuthorizedNumber("+15559876543", emergencyContacts)).isTrue()
        
        // Should not match different formats or numbers
        assertThat(strictValidator.isAuthorizedNumber("15551234567", emergencyContacts)).isFalse()
        assertThat(strictValidator.isAuthorizedNumber("5551234567", emergencyContacts)).isFalse()
        assertThat(strictValidator.isAuthorizedNumber("+15551111111", emergencyContacts)).isFalse()
    }

    @Test
    fun `getValidationResult provides detailed information`() {
        val emergencyContacts = listOf("+15551234567", "+15559876543")
        
        // Valid number
        val validResult = moderateValidator.getValidationResult("+15551234567", emergencyContacts)
        assertThat(validResult.isValid).isTrue()
        assertThat(validResult.matchedContact).isEqualTo("+15551234567")
        assertThat(validResult.reason).contains("authorized")
        
        // Invalid number
        val invalidResult = moderateValidator.getValidationResult("+15551111111", emergencyContacts)
        assertThat(invalidResult.isValid).isFalse()
        assertThat(invalidResult.matchedContact).isNull()
        assertThat(invalidResult.reason).contains("not authorized")
    }

    @Test
    fun `validation handles empty contact list`() {
        val emptyContacts = emptyList<String>()
        
        val result = moderateValidator.isAuthorizedNumber("+15551234567", emptyContacts)
        assertThat(result).isFalse()
        
        val detailedResult = moderateValidator.getValidationResult("+15551234567", emptyContacts)
        assertThat(detailedResult.isValid).isFalse()
        assertThat(detailedResult.reason).contains("No emergency contacts")
    }

    @Test
    fun `validation handles blank phone number`() {
        val emergencyContacts = listOf("+15551234567")
        
        val blankResult = moderateValidator.isAuthorizedNumber("", emergencyContacts)
        assertThat(blankResult).isFalse()
        
        val detailedResult = moderateValidator.getValidationResult("", emergencyContacts)
        assertThat(detailedResult.isValid).isFalse()
        assertThat(detailedResult.reason).contains("empty")
    }

    @Test
    fun `validation handles special characters and formatting`() {
        val emergencyContacts = listOf("+1 (555) 123-4567")
        
        // Should normalize and match
        assertThat(moderateValidator.isAuthorizedNumber("+15551234567", emergencyContacts)).isTrue()
        assertThat(moderateValidator.isAuthorizedNumber("(555) 123-4567", emergencyContacts)).isTrue()
        assertThat(moderateValidator.isAuthorizedNumber("555.123.4567", emergencyContacts)).isTrue()
    }

    @Test
    fun `validation handles international formats`() {
        val emergencyContacts = listOf("+447700900123", "+33123456789")
        
        // UK number
        assertThat(moderateValidator.isAuthorizedNumber("+447700900123", emergencyContacts)).isTrue()
        assertThat(moderateValidator.isAuthorizedNumber("447700900123", emergencyContacts)).isTrue()
        
        // French number
        assertThat(moderateValidator.isAuthorizedNumber("+33123456789", emergencyContacts)).isTrue()
        assertThat(moderateValidator.isAuthorizedNumber("33123456789", emergencyContacts)).isTrue()
        
        // Non-matching international number
        assertThat(moderateValidator.isAuthorizedNumber("+49123456789", emergencyContacts)).isFalse()
    }

    @Test
    fun `validation handles multiple contact matches`() {
        val emergencyContacts = listOf(
            "+15551234567",
            "+15551234567", // Duplicate
            "+15559876543"
        )
        
        val result = moderateValidator.getValidationResult("+15551234567", emergencyContacts)
        assertThat(result.isValid).isTrue()
        assertThat(result.matchedContact).isEqualTo("+15551234567")
    }
}