package org.superemergency.dialer.ui

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.superemergency.dialer.R
import org.superemergency.dialer.activities.EmergencySettingsActivity
import android.content.Intent

/**
 * UI tests for emergency features
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
@HiltAndroidTest
class EmergencyFeaturesUITest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @get:Rule
    val activityRule = ActivityScenarioRule(EmergencySettingsActivity::class.java)

    @Before
    fun setup() {
        hiltRule.inject()
        Intents.init()
    }

    @After
    fun teardown() {
        Intents.release()
    }

    @Test
    fun emergencySettings_displaysCorrectly() {
        // Verify emergency settings activity displays
        onView(withId(R.id.emergency_settings_container))
            .check(matches(isDisplayed()))
    }

    @Test
    fun emergencyContacts_canBeAdded() {
        // Test adding emergency contact
        onView(withId(R.id.add_emergency_contact_button))
            .check(matches(isDisplayed()))
            .perform(click())
        
        // Enter contact information
        onView(withId(R.id.contact_name_input))
            .perform(typeText("Emergency Contact"))
        
        onView(withId(R.id.contact_phone_input))
            .perform(typeText("5551234567"))
        
        // Save contact
        onView(withId(R.id.save_contact_button))
            .perform(click())
        
        // Verify contact appears in list
        onView(withText("Emergency Contact"))
            .check(matches(isDisplayed()))
    }

    @Test
    fun emergencyContacts_canBeEdited() {
        // Add a contact first (assuming test setup)
        onView(withId(R.id.add_emergency_contact_button))
            .perform(click())
        
        onView(withId(R.id.contact_name_input))
            .perform(typeText("Test Contact"))
        
        onView(withId(R.id.contact_phone_input))
            .perform(typeText("5551111111"))
        
        onView(withId(R.id.save_contact_button))
            .perform(click())
        
        // Edit the contact
        onView(withText("Test Contact"))
            .perform(longClick())
        
        onView(withText("Edit"))
            .perform(click())
        
        // Modify contact
        onView(withId(R.id.contact_name_input))
            .perform(clearText(), typeText("Modified Contact"))
        
        onView(withId(R.id.save_contact_button))
            .perform(click())
        
        // Verify changes
        onView(withText("Modified Contact"))
            .check(matches(isDisplayed()))
    }

    @Test
    fun emergencyContacts_canBeDeleted() {
        // Add a contact first
        onView(withId(R.id.add_emergency_contact_button))
            .perform(click())
        
        onView(withId(R.id.contact_name_input))
            .perform(typeText("Delete Me"))
        
        onView(withId(R.id.contact_phone_input))
            .perform(typeText("5552222222"))
        
        onView(withId(R.id.save_contact_button))
            .perform(click())
        
        // Delete the contact
        onView(withText("Delete Me"))
            .perform(longClick())
        
        onView(withText("Delete"))
            .perform(click())
        
        // Confirm deletion
        onView(withText("Yes"))
            .perform(click())
        
        // Verify contact is removed
        onView(withText("Delete Me"))
            .check(doesNotExist())
    }

    @Test
    fun emergencyCall_quickAccess() {
        // Test emergency call quick access
        onView(withId(R.id.emergency_call_button))
            .check(matches(isDisplayed()))
            .perform(click())
        
        // Verify call intent is triggered
        intended(hasAction(Intent.ACTION_CALL))
    }

    @Test
    fun emergencyMessage_functionality() {
        // Test emergency message sending
        onView(withId(R.id.emergency_message_button))
            .check(matches(isDisplayed()))
            .perform(click())
        
        // Verify message composition or sending
        onView(withId(R.id.emergency_message_text))
            .check(matches(isDisplayed()))
    }

    @Test
    fun locationSharing_settings() {
        // Test location sharing settings
        onView(withId(R.id.location_sharing_switch))
            .check(matches(isDisplayed()))
            .perform(click())
        
        // Verify location permission request or settings change
        onView(withText("Allow location access"))
            .check(matches(isDisplayed()))
    }

    @Test
    fun emergencyMode_activation() {
        // Test emergency mode activation
        onView(withId(R.id.activate_emergency_mode_button))
            .check(matches(isDisplayed()))
            .perform(click())
        
        // Verify emergency mode UI changes
        onView(withId(R.id.emergency_mode_indicator))
            .check(matches(isDisplayed()))
    }

    @Test
    fun emergencyMode_deactivation() {
        // First activate emergency mode
        onView(withId(R.id.activate_emergency_mode_button))
            .perform(click())
        
        // Then deactivate
        onView(withId(R.id.deactivate_emergency_mode_button))
            .perform(click())
        
        // Verify normal mode is restored
        onView(withId(R.id.emergency_mode_indicator))
            .check(doesNotExist())
    }

    @Test
    fun smsCommands_configurationUI() {
        // Test SMS commands configuration
        onView(withText("SMS Commands"))
            .perform(click())
        
        onView(withId(R.id.sms_commands_enabled_switch))
            .check(matches(isDisplayed()))
        
        // Test enabling/disabling SMS commands
        onView(withId(R.id.sms_commands_enabled_switch))
            .perform(click())
        
        // Verify security warning if disabling
        onView(withText("Warning"))
            .check(matches(isDisplayed()))
    }

    @Test
    fun securitySettings_phoneValidation() {
        // Navigate to security settings
        onView(withText("Security Settings"))
            .perform(click())
        
        // Test phone validation settings
        onView(withId(R.id.phone_validation_strictness_spinner))
            .check(matches(isDisplayed()))
            .perform(click())
        
        // Select different strictness level
        onView(withText("Strict"))
            .perform(click())
        
        // Verify setting is applied
        onView(withText("Strict"))
            .check(matches(isDisplayed()))
    }

    @Test
    fun securitySettings_rateLimiting() {
        // Navigate to security settings
        onView(withText("Security Settings"))
            .perform(click())
        
        // Test rate limiting settings
        onView(withId(R.id.rate_limiting_enabled_switch))
            .check(matches(isDisplayed()))
            .perform(click())
        
        // Verify warning about disabling rate limiting
        onView(withText("Security Warning"))
            .check(matches(isDisplayed()))
    }

    @Test
    fun securitySettings_auditLogging() {
        // Navigate to security settings
        onView(withText("Security Settings"))
            .perform(click())
        
        // Test audit logging settings
        onView(withId(R.id.audit_logging_enabled_switch))
            .check(matches(isDisplayed()))
        
        // View audit logs
        onView(withId(R.id.view_audit_logs_button))
            .perform(click())
        
        onView(withId(R.id.audit_logs_list))
            .check(matches(isDisplayed()))
    }

    @Test
    fun emergencyWidget_configuration() {
        // Test emergency widget configuration
        onView(withText("Widget Settings"))
            .perform(click())
        
        onView(withId(R.id.widget_enabled_switch))
            .check(matches(isDisplayed()))
        
        // Configure widget appearance
        onView(withId(R.id.widget_theme_spinner))
            .perform(click())
        
        onView(withText("Dark"))
            .perform(click())
    }

    @Test
    fun emergencyTile_configuration() {
        // Test quick settings tile configuration
        onView(withText("Quick Settings Tile"))
            .perform(click())
        
        onView(withId(R.id.tile_enabled_switch))
            .check(matches(isDisplayed()))
            .perform(click())
        
        // Verify tile is configured
        onView(withText("Tile added to Quick Settings"))
            .check(matches(isDisplayed()))
    }

    @Test
    fun backup_restore_functionality() {
        // Test backup and restore functionality
        onView(withText("Backup & Restore"))
            .perform(click())
        
        // Test backup
        onView(withId(R.id.backup_settings_button))
            .perform(click())
        
        onView(withText("Backup created successfully"))
            .check(matches(isDisplayed()))
        
        // Test restore
        onView(withId(R.id.restore_settings_button))
            .perform(click())
        
        onView(withText("Restore"))
            .perform(click())
    }

    @Test
    fun help_documentation_access() {
        // Test help and documentation access
        onView(withId(R.id.help_button))
            .perform(click())
        
        onView(withId(R.id.help_content))
            .check(matches(isDisplayed()))
        
        // Test specific help topics
        onView(withText("Emergency Contacts"))
            .perform(click())
        
        onView(withText("How to add emergency contacts"))
            .check(matches(isDisplayed()))
    }

    @Test
    fun accessibility_features() {
        // Test accessibility features
        onView(withText("Accessibility"))
            .perform(click())
        
        // Test large text support
        onView(withId(R.id.large_text_switch))
            .perform(click())
        
        // Test high contrast mode
        onView(withId(R.id.high_contrast_switch))
            .perform(click())
        
        // Verify UI changes for accessibility
        onView(withId(R.id.emergency_settings_container))
            .check(matches(isDisplayed()))
    }
}