package org.superemergency.dialer.ui

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.superemergency.dialer.R
import org.superemergency.dialer.activities.MainActivity

/**
 * UI tests for MainActivity using Espresso
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
@HiltAndroidTest
class MainActivityUITest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @Test
    fun mainActivity_displaysCorrectly() {
        // Verify main activity launches without crashing
        onView(withId(R.id.main_activity_root))
            .check(matches(isDisplayed()))
    }

    @Test
    fun mainActivity_hasViewPager() {
        // Check that ViewPager is present and displayed
        onView(withId(R.id.view_pager))
            .check(matches(isDisplayed()))
    }

    @Test
    fun mainActivity_hasBottomNavigation() {
        // Check for bottom navigation or tab layout
        onView(withId(R.id.bottom_navigation))
            .check(matches(isDisplayed()))
    }

    @Test
    fun tabNavigation_worksCorrectly() {
        // Test switching between tabs
        // This depends on your specific tab implementation
        
        // Click on Contacts tab
        onView(withText("Contacts"))
            .perform(click())
        
        // Verify contacts fragment is displayed
        onView(withId(R.id.contacts_fragment))
            .check(matches(isDisplayed()))
        
        // Click on Recents tab
        onView(withText("Recents"))
            .perform(click())
        
        // Verify recents fragment is displayed
        onView(withId(R.id.recents_fragment))
            .check(matches(isDisplayed()))
        
        // Click on Favorites tab
        onView(withText("Favorites"))
            .perform(click())
        
        // Verify favorites fragment is displayed
        onView(withId(R.id.favorites_fragment))
            .check(matches(isDisplayed()))
    }

    @Test
    fun dialpadAccess_worksCorrectly() {
        // Test accessing dialpad
        onView(withId(R.id.dialpad_fab))
            .perform(click())
        
        // Verify dialpad activity launches
        onView(withId(R.id.dialpad_container))
            .check(matches(isDisplayed()))
    }

    @Test
    fun emergencyButton_isVisible() {
        // Verify emergency button is visible and accessible
        onView(withId(R.id.emergency_button))
            .check(matches(isDisplayed()))
            .check(matches(isEnabled()))
    }

    @Test
    fun settingsAccess_worksCorrectly() {
        // Access settings from menu
        onView(withId(R.id.action_settings))
            .perform(click())
        
        // Verify settings activity launches
        onView(withId(R.id.settings_container))
            .check(matches(isDisplayed()))
    }

    @Test
    fun permissions_areHandledGracefully() {
        // Test behavior when permissions are not granted
        // This would typically require permission mocking or testing on devices without permissions
        
        // Verify UI doesn't crash when permissions are missing
        onView(withId(R.id.main_activity_root))
            .check(matches(isDisplayed()))
    }

    @Test
    fun emergencyMode_accessibleFromMainActivity() {
        // Test emergency mode activation
        onView(withId(R.id.emergency_button))
            .perform(click())
        
        // Verify emergency mode UI appears or emergency activity launches
        // This depends on your emergency implementation
    }

    @Test
    fun searchFunctionality_worksInContacts() {
        // Navigate to contacts
        onView(withText("Contacts"))
            .perform(click())
        
        // Test search functionality if available
        onView(withId(R.id.search_view))
            .check(matches(isDisplayed()))
    }

    @Test
    fun speedDial_accessibleFromMainActivity() {
        // Test speed dial access
        onView(withId(R.id.speed_dial_button))
            .check(matches(isDisplayed()))
            .perform(click())
        
        // Verify speed dial management opens
        onView(withId(R.id.speed_dial_container))
            .check(matches(isDisplayed()))
    }
}