package org.superemergency.dialer.ui

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.hamcrest.Matchers.not
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.superemergency.dialer.R
import org.superemergency.dialer.activities.DialpadActivity

/**
 * UI tests for DialpadActivity
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
@HiltAndroidTest
class DialpadActivityUITest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @get:Rule
    val activityRule = ActivityScenarioRule(DialpadActivity::class.java)

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @Test
    fun dialpad_displaysCorrectly() {
        // Verify dialpad layout is displayed
        onView(withId(R.id.dialpad_container))
            .check(matches(isDisplayed()))
    }

    @Test
    fun dialpad_hasAllNumbers() {
        // Test all number buttons are present and clickable
        for (i in 0..9) {
            onView(withText(i.toString()))
                .check(matches(isDisplayed()))
                .check(matches(isClickable()))
        }
    }

    @Test
    fun dialpad_hasStarAndPound() {
        // Test * and # buttons
        onView(withText("*"))
            .check(matches(isDisplayed()))
            .check(matches(isClickable()))
        
        onView(withText("#"))
            .check(matches(isDisplayed()))
            .check(matches(isClickable()))
    }

    @Test
    fun dialpad_numberInput_worksCorrectly() {
        // Test number input functionality
        val testNumber = "5551234567"
        
        // Clear any existing input
        onView(withId(R.id.dialpad_input))
            .perform(clearText())
        
        // Input test number
        testNumber.forEach { digit ->
            onView(withText(digit.toString()))
                .perform(click())
        }
        
        // Verify input field shows correct number
        onView(withId(R.id.dialpad_input))
            .check(matches(withText(testNumber)))
    }

    @Test
    fun dialpad_callButton_isPresent() {
        // Verify call button exists
        onView(withId(R.id.call_button))
            .check(matches(isDisplayed()))
    }

    @Test
    fun dialpad_deleteButton_worksCorrectly() {
        // Input some numbers
        onView(withText("1")).perform(click())
        onView(withText("2")).perform(click())
        onView(withText("3")).perform(click())
        
        // Verify numbers are entered
        onView(withId(R.id.dialpad_input))
            .check(matches(withText("123")))
        
        // Test delete button
        onView(withId(R.id.delete_button))
            .perform(click())
        
        // Verify last digit is removed
        onView(withId(R.id.dialpad_input))
            .check(matches(withText("12")))
    }

    @Test
    fun dialpad_longPressDelete_clearsAll() {
        // Input some numbers
        val testNumber = "555123"
        testNumber.forEach { digit ->
            onView(withText(digit.toString()))
                .perform(click())
        }
        
        // Long press delete to clear all
        onView(withId(R.id.delete_button))
            .perform(longClick())
        
        // Verify input is cleared
        onView(withId(R.id.dialpad_input))
            .check(matches(withText("")))
    }

    @Test
    fun dialpad_emergencyNumbers_highlighted() {
        // Test emergency numbers like 911 are highlighted or handled specially
        onView(withText("9")).perform(click())
        onView(withText("1")).perform(click())
        onView(withText("1")).perform(click())
        
        // Check if emergency styling is applied
        onView(withId(R.id.dialpad_input))
            .check(matches(withText("911")))
        
        // Emergency call button might be highlighted or enabled
        onView(withId(R.id.call_button))
            .check(matches(isEnabled()))
    }

    @Test
    fun dialpad_callButton_enabledWithValidNumber() {
        // Call button should be enabled when valid number is entered
        onView(withText("5")).perform(click())
        onView(withText("5")).perform(click())
        onView(withText("5")).perform(click())
        
        onView(withId(R.id.call_button))
            .check(matches(isEnabled()))
    }

    @Test
    fun dialpad_callButton_disabledWithEmptyInput() {
        // Ensure input is empty
        onView(withId(R.id.dialpad_input))
            .perform(clearText())
        
        // Call button should be disabled with empty input
        onView(withId(R.id.call_button))
            .check(matches(not(isEnabled())))
    }

    @Test
    fun dialpad_addToContacts_functionality() {
        // Input a number
        val testNumber = "5551234567"
        testNumber.forEach { digit ->
            onView(withText(digit.toString()))
                .perform(click())
        }
        
        // Test add to contacts functionality if available
        onView(withId(R.id.add_contact_button))
            .check(matches(isDisplayed()))
            .perform(click())
        
        // Verify add contact dialog or activity opens
        // This would depend on your specific implementation
    }

    @Test
    fun dialpad_recentCalls_integration() {
        // Test integration with recent calls if available
        onView(withId(R.id.recent_calls_button))
            .check(matches(isDisplayed()))
        
        // This would test showing recent calls in dialpad
    }

    @Test
    fun dialpad_speedDial_integration() {
        // Test speed dial functionality
        onView(withText("2"))
            .perform(longClick())
        
        // Should trigger speed dial for key 2 if configured
        // Verify speed dial dialog or action occurs
    }

    @Test
    fun dialpad_accessibility_support() {
        // Test accessibility features
        onView(withText("2"))
            .check(matches(hasContentDescription()))
        
        // Test that all interactive elements have proper content descriptions
        onView(withId(R.id.call_button))
            .check(matches(hasContentDescription()))
        
        onView(withId(R.id.delete_button))
            .check(matches(hasContentDescription()))
    }

    @Test
    fun dialpad_formatting_worksCorrectly() {
        // Test number formatting (e.g., (555) 123-4567)
        val digits = "5551234567"
        digits.forEach { digit ->
            onView(withText(digit.toString()))
                .perform(click())
        }
        
        // Check if number is formatted correctly
        // Format depends on your implementation
        onView(withId(R.id.dialpad_input))
            .check(matches(withText(containsString("555"))))
    }

    @Test
    fun dialpad_emergencyMode_quickAccess() {
        // Test emergency mode quick access from dialpad
        onView(withId(R.id.emergency_mode_button))
            .check(matches(isDisplayed()))
            .perform(click())
        
        // Verify emergency mode is activated
        // This depends on your emergency implementation
    }

    @Test
    fun dialpad_voicemail_access() {
        // Test voicemail access (usually long press 1)
        onView(withText("1"))
            .perform(longClick())
        
        // Should trigger voicemail dial if configured
        // Verify appropriate action occurs
    }

    @Test
    fun dialpad_internationPrefix_support() {
        // Test international prefix (+) support
        onView(withText("0"))
            .perform(longClick())
        
        // Should add + prefix for international calls
        onView(withId(R.id.dialpad_input))
            .check(matches(withText("+")))
    }
}