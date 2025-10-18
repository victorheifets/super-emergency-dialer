package org.superemergency.dialer.emergency

import android.content.Context
import android.content.SharedPreferences
import android.telecom.Call
import io.mockk.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.superemergency.dialer.security.EncryptedPreferencesHelper
import com.google.common.truth.Truth.assertThat

/**
 * Comprehensive tests for EmergencyManager
 * Tests round-robin logic, timeout handling, and emergency sequence
 */
class EmergencyManagerTest {

    private lateinit var context: Context
    private lateinit var sharedPrefs: SharedPreferences
    private lateinit var editor: SharedPreferences.Editor
    private lateinit var emergencyManager: EmergencyManager
    private lateinit var mockEncryptedPrefs: EncryptedPreferencesHelper

    @Before
    fun setup() {
        // Mock Android context and SharedPreferences
        context = mockk(relaxed = true)
        sharedPrefs = mockk(relaxed = true)
        editor = mockk(relaxed = true)

        every { context.applicationContext } returns context
        every { context.getSharedPreferences(any(), any()) } returns sharedPrefs
        every { sharedPrefs.edit() } returns editor
        every { editor.putString(any(), any()) } returns editor
        every { editor.putInt(any(), any()) } returns editor
        every { editor.putBoolean(any(), any()) } returns editor
        every { editor.apply() } just Runs
        every { editor.commit() } returns true

        // Mock EncryptedPreferencesHelper
        mockEncryptedPrefs = mockk(relaxed = true)
        mockkObject(EncryptedPreferencesHelper)
        every { EncryptedPreferencesHelper.getInstance(any()) } returns mockEncryptedPrefs
        every { mockEncryptedPrefs.isPinSetupComplete() } returns false
        every { mockEncryptedPrefs.getEmergencyContacts() } returns emptyList()

        // Reset singleton
        resetEmergencyManagerSingleton()
    }

    @After
    fun tearDown() {
        clearAllMocks()
        resetEmergencyManagerSingleton()
    }

    private fun resetEmergencyManagerSingleton() {
        // Use reflection to reset singleton for testing
        val instanceField = EmergencyManager::class.java.getDeclaredField("INSTANCE")
        instanceField.isAccessible = true
        instanceField.set(null, null)
    }

    @Test
    fun `getEmergencyContacts returns empty list when no contacts configured`() {
        every { sharedPrefs.getString("emergency_contacts", "") } returns ""

        val manager = EmergencyManager.getInstance(context)
        val contacts = manager.getEmergencyContacts()

        assertThat(contacts).isEmpty()
    }

    @Test
    fun `getEmergencyContacts returns contacts from regular storage`() {
        val contactsString = "+15551234567,+15559876543"
        every { sharedPrefs.getString("emergency_contacts", "") } returns contactsString

        val manager = EmergencyManager.getInstance(context)
        val contacts = manager.getEmergencyContacts()

        assertThat(contacts).hasSize(2)
        assertThat(contacts[0]).isEqualTo("+15551234567")
        assertThat(contacts[1]).isEqualTo("+15559876543")
    }

    @Test
    fun `getEmergencyContacts prefers encrypted storage over regular`() {
        val encryptedContacts = listOf("+15551111111", "+15552222222")
        every { mockEncryptedPrefs.isPinSetupComplete() } returns true
        every { mockEncryptedPrefs.getEmergencyContacts() } returns encryptedContacts
        every { sharedPrefs.getString("emergency_contacts", "") } returns "+15553333333"

        val manager = EmergencyManager.getInstance(context)
        val contacts = manager.getEmergencyContacts()

        assertThat(contacts).hasSize(2)
        assertThat(contacts).isEqualTo(encryptedContacts)
    }

    @Test
    fun `startEmergency returns false when no contacts configured`() {
        every { sharedPrefs.getString("emergency_contacts", "") } returns ""
        every { sharedPrefs.getBoolean("emergency_functionality_enabled", true) } returns true
        every { context.checkSelfPermission(any()) } returns android.content.pm.PackageManager.PERMISSION_GRANTED

        val manager = EmergencyManager.getInstance(context)
        val result = manager.startEmergency()

        assertThat(result).isFalse()
    }

    @Test
    fun `startEmergency returns false when emergency functionality disabled`() {
        every { sharedPrefs.getString("emergency_contacts", "") } returns "+15551234567"
        every { sharedPrefs.getBoolean("emergency_functionality_enabled", true) } returns false

        val manager = EmergencyManager.getInstance(context)
        val result = manager.startEmergency()

        assertThat(result).isFalse()
    }

    @Test
    fun `startEmergency returns false without CALL_PHONE permission`() {
        every { sharedPrefs.getString("emergency_contacts", "") } returns "+15551234567"
        every { sharedPrefs.getBoolean("emergency_functionality_enabled", true) } returns true
        every { context.checkSelfPermission(android.Manifest.permission.CALL_PHONE) } returns
            android.content.pm.PackageManager.PERMISSION_DENIED

        val manager = EmergencyManager.getInstance(context)
        val result = manager.startEmergency()

        assertThat(result).isFalse()
    }

    @Test
    fun `getTimeout returns default when not configured`() {
        every { sharedPrefs.getInt("emergency_timeout", 15) } returns 15

        val manager = EmergencyManager.getInstance(context)
        val timeout = manager.getEmergencyTimeout()

        assertThat(timeout).isEqualTo(15)
    }

    @Test
    fun `setTimeout enforces minimum value`() {
        val manager = EmergencyManager.getInstance(context)
        manager.setEmergencyTimeout(3) // Below minimum of 5

        verify { editor.putInt("emergency_timeout", 5) }
    }

    @Test
    fun `setTimeout enforces maximum value`() {
        val manager = EmergencyManager.getInstance(context)
        manager.setEmergencyTimeout(40) // Above maximum of 35

        verify { editor.putInt("emergency_timeout", 35) }
    }

    @Test
    fun `setTimeout accepts valid value`() {
        val manager = EmergencyManager.getInstance(context)
        manager.setEmergencyTimeout(20)

        verify { editor.putInt("emergency_timeout", 20) }
    }

    @Test
    fun `getConferenceMode returns IMMEDIATE by default`() {
        every { sharedPrefs.getString("emergency_conference_mode", "immediate") } returns "immediate"

        val manager = EmergencyManager.getInstance(context)
        val mode = manager.getConferenceMode()

        assertThat(mode).isEqualTo(EmergencyManager.CONFERENCE_MODE_IMMEDIATE)
    }

    @Test
    fun `setConferenceMode stores MANUAL mode`() {
        val manager = EmergencyManager.getInstance(context)
        manager.setConferenceMode(EmergencyManager.CONFERENCE_MODE_MANUAL)

        verify { editor.putString("emergency_conference_mode", EmergencyManager.CONFERENCE_MODE_MANUAL) }
    }

    @Test
    fun `isLocationSharingEnabled returns false by default`() {
        every { sharedPrefs.getString("emergency_location_sharing", "off") } returns "off"

        val manager = EmergencyManager.getInstance(context)
        val enabled = manager.isLocationSharingEnabled()

        assertThat(enabled).isFalse()
    }

    @Test
    fun `isLocationSharingEnabled returns true when SMS mode set`() {
        every { sharedPrefs.getString("emergency_location_sharing", "off") } returns "sms"

        val manager = EmergencyManager.getInstance(context)
        val enabled = manager.isLocationSharingEnabled()

        assertThat(enabled).isTrue()
    }

    @Test
    fun `isRoundRobinEnabled returns true by default`() {
        every { sharedPrefs.getBoolean("emergency_round_robin", true) } returns true

        val manager = EmergencyManager.getInstance(context)
        val enabled = manager.isRoundRobinEnabled()

        assertThat(enabled).isTrue()
    }

    @Test
    fun `isSmsCommandsEnabled returns true by default`() {
        every { sharedPrefs.getBoolean("emergency_sms_commands", true) } returns true

        val manager = EmergencyManager.getInstance(context)
        val enabled = manager.isSmsCommandsEnabled()

        assertThat(enabled).isTrue()
    }

    @Test
    fun `isEmergencyFunctionalityEnabled returns true by default`() {
        every { sharedPrefs.getBoolean("emergency_functionality_enabled", true) } returns true

        val manager = EmergencyManager.getInstance(context)
        val enabled = manager.isEmergencyFunctionalityEnabled()

        assertThat(enabled).isTrue()
    }

    @Test
    fun `emergency listener is notified on startEmergency`() {
        every { sharedPrefs.getString("emergency_contacts", "") } returns "+15551234567"
        every { sharedPrefs.getBoolean("emergency_functionality_enabled", true) } returns true
        every { sharedPrefs.getBoolean("emergency_round_robin", true) } returns true
        every { sharedPrefs.getString("emergency_location_sharing", "off") } returns "off"
        every { sharedPrefs.getInt("emergency_timeout", 15) } returns 15
        every { context.checkSelfPermission(any()) } returns android.content.pm.PackageManager.PERMISSION_GRANTED
        every { context.startActivity(any()) } just Runs

        val listener = mockk<EmergencyManager.EmergencyListener>(relaxed = true)
        val manager = EmergencyManager.getInstance(context)
        manager.addEmergencyListener(listener)

        manager.startEmergency()

        verify { listener.onEmergencyStarted() }
    }

    @Test
    fun `stopEmergency notifies listeners`() {
        val listener = mockk<EmergencyManager.EmergencyListener>(relaxed = true)
        val manager = EmergencyManager.getInstance(context)
        manager.addEmergencyListener(listener)

        // First start emergency
        every { sharedPrefs.getString("emergency_contacts", "") } returns "+15551234567"
        every { sharedPrefs.getBoolean("emergency_functionality_enabled", true) } returns true
        every { sharedPrefs.getBoolean("emergency_round_robin", true) } returns true
        every { sharedPrefs.getString("emergency_location_sharing", "off") } returns "off"
        every { context.checkSelfPermission(any()) } returns android.content.pm.PackageManager.PERMISSION_GRANTED
        every { context.startActivity(any()) } just Runs

        manager.startEmergency()
        clearMocks(listener, answers = false)

        // Then stop it
        manager.stopEmergency()

        verify { listener.onEmergencyCompleted() }
    }

    @Test
    fun `removeEmergencyListener prevents notifications`() {
        val listener = mockk<EmergencyManager.EmergencyListener>(relaxed = true)
        val manager = EmergencyManager.getInstance(context)

        manager.addEmergencyListener(listener)
        manager.removeEmergencyListener(listener)

        every { sharedPrefs.getString("emergency_contacts", "") } returns "+15551234567"
        every { sharedPrefs.getBoolean("emergency_functionality_enabled", true) } returns true
        every { context.checkSelfPermission(any()) } returns android.content.pm.PackageManager.PERMISSION_GRANTED
        every { context.startActivity(any()) } just Runs

        manager.startEmergency()

        verify(exactly = 0) { listener.onEmergencyStarted() }
    }

    @Test
    fun `onEmergencyCallAnswered cancels timeout and notifies stop`() {
        val call = mockk<Call>(relaxed = true)
        val listener = mockk<EmergencyManager.EmergencyListener>(relaxed = true)

        // Setup for starting emergency
        every { sharedPrefs.getString("emergency_contacts", "") } returns "+15551234567"
        every { sharedPrefs.getBoolean("emergency_functionality_enabled", true) } returns true
        every { sharedPrefs.getBoolean("emergency_round_robin", true) } returns true
        every { sharedPrefs.getString("emergency_conference_mode", "immediate") } returns "immediate"
        every { sharedPrefs.getString("emergency_location_sharing", "off") } returns "off"
        every { context.checkSelfPermission(any()) } returns android.content.pm.PackageManager.PERMISSION_GRANTED
        every { context.startActivity(any()) } just Runs

        val manager = EmergencyManager.getInstance(context)
        manager.addEmergencyListener(listener)

        manager.startEmergency()
        clearMocks(listener, answers = false)

        // Call answered
        manager.onEmergencyCallAnswered(call)

        // Should stop emergency (immediate mode)
        verify { listener.onEmergencyCompleted() }
    }
}
