package org.superemergency.dialer.emergency

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.util.Log
import androidx.core.content.ContextCompat
import org.fossify.commons.helpers.MINUTE_SECONDS
import org.superemergency.dialer.extensions.startCallWithConfirmationCheck
import org.superemergency.dialer.helpers.CallManager
import org.superemergency.dialer.security.EncryptedPreferencesHelper
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * EmergencyManager handles emergency calling functionality with round-robin logic
 * and configurable timeouts without dependency injection frameworks.
 */
class EmergencyManager private constructor(
    private val context: Context,
    private val prefs: SharedPreferences
) {
    companion object {
        private const val TAG = "EmergencyManager"
        private const val PREF_EMERGENCY_CONTACTS = "emergency_contacts"
        private const val PREF_EMERGENCY_TIMEOUT = "emergency_timeout"
        private const val PREF_CONFERENCE_MODE = "emergency_conference_mode"
        private const val PREF_LOCATION_SHARING = "emergency_location_sharing"
        private const val PREF_ROUND_ROBIN = "emergency_round_robin"
        private const val PREF_SMS_COMMANDS = "emergency_sms_commands"
        private const val PREF_EMERGENCY_ENABLED = "emergency_functionality_enabled"
        private const val DEFAULT_TIMEOUT_SECONDS = 15
        private const val MIN_TIMEOUT_SECONDS = 5
        private const val MAX_TIMEOUT_SECONDS = 35
        
        // Conference modes
        const val CONFERENCE_MODE_IMMEDIATE = "immediate"
        const val CONFERENCE_MODE_MANUAL = "manual"
        
        // Location sharing modes
        const val LOCATION_MODE_OFF = "off"
        const val LOCATION_MODE_SMS = "sms"
        const val LOCATION_MODE_WHATSAPP = "whatsapp"
        
        @Volatile
        private var INSTANCE: EmergencyManager? = null
        
        fun getInstance(context: Context): EmergencyManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: EmergencyManager(
                    context.applicationContext,
                    context.getSharedPreferences("emergency_prefs", Context.MODE_PRIVATE)
                ).also { INSTANCE = it }
            }
        }
    }
    
    private val handler = Handler(Looper.getMainLooper())
    private val isEmergencyActive = AtomicBoolean(false)
    private val currentContactIndex = AtomicInteger(0)
    private var emergencyTimeoutRunnable: Runnable? = null
    private var currentEmergencyCall: Call? = null
    private var emergencyStartTime: Long = 0
    
    // Emergency contact listeners
    private val emergencyListeners = mutableSetOf<EmergencyListener>()
    
    interface EmergencyListener {
        fun onEmergencyStarted()
        fun onEmergencyContactCalled(contact: String, index: Int, total: Int)
        fun onEmergencyCompleted()
        fun onEmergencyTimeout(contact: String)
    }
    
    fun addEmergencyListener(listener: EmergencyListener) {
        emergencyListeners.add(listener)
    }
    
    fun removeEmergencyListener(listener: EmergencyListener) {
        emergencyListeners.remove(listener)
    }
    
    /**
     * Get emergency contacts from SharedPreferences or encrypted storage
     */
    fun getEmergencyContacts(): List<String> {
        // Check if encrypted storage is available and has contacts
        val encryptedPrefs = EncryptedPreferencesHelper.getInstance(context)
        if (encryptedPrefs.isPinSetupComplete()) {
            val encryptedContacts = encryptedPrefs.getEmergencyContacts()
            if (encryptedContacts.isNotEmpty()) {
                return encryptedContacts
            }
        }
        
        // Fall back to regular storage
        val contactsString = prefs.getString(PREF_EMERGENCY_CONTACTS, "") ?: ""
        return if (contactsString.isBlank()) {
            emptyList()
        } else {
            contactsString.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }
    }
    
    /**
     * Migrate emergency contacts to encrypted storage
     */
    fun migrateToEncryptedStorage(): Boolean {
        try {
            val encryptedPrefs = EncryptedPreferencesHelper.getInstance(context)
            if (!encryptedPrefs.isPinSetupComplete()) {
                Log.w(TAG, "Cannot migrate - PIN not set up")
                return false
            }
            
            // Get current contacts from regular storage
            val contactsString = prefs.getString(PREF_EMERGENCY_CONTACTS, "") ?: ""
            val contacts = if (contactsString.isBlank()) {
                emptyList()
            } else {
                contactsString.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            }
            
            if (contacts.isNotEmpty()) {
                // Store in encrypted storage
                val success = encryptedPrefs.storeEmergencyContacts(contacts)
                if (success) {
                    Log.i(TAG, "Successfully migrated ${contacts.size} contacts to encrypted storage")
                    return true
                } else {
                    Log.e(TAG, "Failed to migrate contacts to encrypted storage")
                    return false
                }
            } else {
                Log.d(TAG, "No contacts to migrate")
                return true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error migrating contacts to encrypted storage", e)
            return false
        }
    }
    
    /**
     * Save emergency contacts to SharedPreferences
     */
    fun setEmergencyContacts(contacts: List<String>) {
        val contactsString = contacts.joinToString(",")
        prefs.edit().putString(PREF_EMERGENCY_CONTACTS, contactsString).apply()
        Log.d(TAG, "Emergency contacts saved: ${contacts.size} contacts")
    }
    
    /**
     * Get emergency timeout in seconds
     */
    fun getEmergencyTimeout(): Int {
        return prefs.getInt(PREF_EMERGENCY_TIMEOUT, DEFAULT_TIMEOUT_SECONDS)
            .coerceIn(MIN_TIMEOUT_SECONDS, MAX_TIMEOUT_SECONDS)
    }
    
    /**
     * Set emergency timeout in seconds
     */
    fun setEmergencyTimeout(seconds: Int) {
        val validTimeout = seconds.coerceIn(MIN_TIMEOUT_SECONDS, MAX_TIMEOUT_SECONDS)
        prefs.edit().putInt(PREF_EMERGENCY_TIMEOUT, validTimeout).apply()
        Log.d(TAG, "Emergency timeout set to: $validTimeout seconds")
    }
    
    /**
     * Get conference mode setting
     */
    fun getConferenceMode(): String {
        return prefs.getString(PREF_CONFERENCE_MODE, CONFERENCE_MODE_MANUAL) 
            ?: CONFERENCE_MODE_MANUAL
    }
    
    /**
     * Set conference mode
     */
    fun setConferenceMode(mode: String) {
        val validMode = if (mode == CONFERENCE_MODE_IMMEDIATE) CONFERENCE_MODE_IMMEDIATE else CONFERENCE_MODE_MANUAL
        prefs.edit().putString(PREF_CONFERENCE_MODE, validMode).apply()
        Log.d(TAG, "Conference mode set to: $validMode")
    }
    
    /**
     * Get location sharing mode
     */
    fun getLocationSharingMode(): String {
        return prefs.getString(PREF_LOCATION_SHARING, LOCATION_MODE_OFF) ?: LOCATION_MODE_OFF
    }
    
    /**
     * Check if location sharing is enabled (backward compatibility)
     */
    @Deprecated("Use getLocationSharingMode instead")
    fun isLocationSharingEnabled(): Boolean {
        return getLocationSharingMode() != LOCATION_MODE_OFF
    }
    
    /**
     * Set location sharing mode
     */
    fun setLocationSharingMode(mode: String) {
        prefs.edit().putString(PREF_LOCATION_SHARING, mode).apply()
        Log.d(TAG, "Location sharing mode set to: $mode")
    }
    
    /**
     * Set location sharing enabled state (backward compatibility)
     */
    @Deprecated("Use setLocationSharingMode instead")
    fun setLocationSharingEnabled(enabled: Boolean) {
        setLocationSharingMode(if (enabled) LOCATION_MODE_SMS else LOCATION_MODE_OFF)
    }

    /**
     * Check if round-robin calling is enabled
     */
    fun isRoundRobinEnabled(): Boolean {
        return prefs.getBoolean(PREF_ROUND_ROBIN, true) // Default enabled
    }

    /**
     * Set round-robin calling enabled state
     */
    fun setRoundRobinEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_ROUND_ROBIN, enabled).apply()
        Log.d(TAG, "Round-robin calling set to: $enabled")
    }
    
    /**
     * Check if SMS commands are enabled
     */
    fun isSmsCommandsEnabled(): Boolean {
        return prefs.getBoolean(PREF_SMS_COMMANDS, true) // Default enabled
    }
    
    /**
     * Set SMS commands enabled state
     */
    fun setSmsCommandsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_SMS_COMMANDS, enabled).apply()
        Log.d(TAG, "SMS commands set to: $enabled")
    }
    
    /**
     * Check if emergency functionality is globally enabled
     */
    fun isEmergencyFunctionalityEnabled(): Boolean {
        return prefs.getBoolean(PREF_EMERGENCY_ENABLED, true) // Default enabled
    }
    
    /**
     * Set emergency functionality globally enabled/disabled
     */
    fun setEmergencyFunctionalityEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_EMERGENCY_ENABLED, enabled).apply()
        Log.d(TAG, "Emergency functionality set to: $enabled")
        
        // If disabling, stop any active emergency
        if (!enabled && isEmergencyActive.get()) {
            stopEmergency()
        }
    }
    
    /**
     * Check if emergency mode is currently active
     */
    fun isEmergencyActive(): Boolean {
        return isEmergencyActive.get()
    }
    
    /**
     * Start emergency calling sequence with round-robin logic
     */
    fun startEmergency(): Boolean {
        // Check if emergency functionality is globally enabled
        if (!isEmergencyFunctionalityEnabled()) {
            Log.w(TAG, "Emergency functionality is disabled, ignoring request")
            return false
        }
        
        if (isEmergencyActive.get()) {
            Log.w(TAG, "Emergency already active, ignoring request")
            return false
        }
        
        val emergencyContacts = getEmergencyContacts()
        if (emergencyContacts.isEmpty()) {
            Log.e(TAG, "No emergency contacts configured")
            return false
        }
        
        // Check if we have CALL_PHONE permission
        if (!hasCallPermission()) {
            Log.e(TAG, "CALL_PHONE permission not granted, cannot start emergency")
            return false
        }
        
        Log.i(TAG, "Starting emergency sequence with ${emergencyContacts.size} contacts")
        isEmergencyActive.set(true)
        currentContactIndex.set(0)
        emergencyStartTime = System.currentTimeMillis()
        
        // Notify listeners
        emergencyListeners.forEach { it.onEmergencyStarted() }
        
        // Start location sharing if enabled
        if (isLocationSharingEnabled()) {
            try {
                val intent = android.content.Intent(context, org.superemergency.dialer.services.LocationService::class.java).apply {
                    action = org.superemergency.dialer.services.LocationService.ACTION_SHARE_LOCATION
                }
                context.startService(intent)
                Log.i(TAG, "Location sharing initiated")
            } catch (e: Exception) {
                Log.e(TAG, "Error starting location sharing", e)
            }
        }
        
        // Start calling first contact
        callNextEmergencyContact()
        
        return true
    }
    
    /**
     * Stop emergency sequence
     */
    fun stopEmergency() {
        if (!isEmergencyActive.get()) {
            return
        }
        
        Log.i(TAG, "Stopping emergency sequence")
        isEmergencyActive.set(false)
        
        // Cancel any pending timeout
        emergencyTimeoutRunnable?.let { handler.removeCallbacks(it) }
        emergencyTimeoutRunnable = null
        
        // End current emergency call if any
        currentEmergencyCall?.let { call ->
            try {
                call.disconnect()
            } catch (e: Exception) {
                Log.e(TAG, "Error disconnecting emergency call", e)
            }
        }
        currentEmergencyCall = null
        
        // Notify listeners
        emergencyListeners.forEach { it.onEmergencyCompleted() }
        
        Log.i(TAG, "Emergency sequence stopped")
    }
    
    /**
     * Handle when an emergency call is answered
     */
    fun onEmergencyCallAnswered(call: Call) {
        if (!isEmergencyActive.get()) return
        
        currentEmergencyCall = call
        
        // Cancel timeout since call was answered
        emergencyTimeoutRunnable?.let { handler.removeCallbacks(it) }
        emergencyTimeoutRunnable = null
        
        Log.i(TAG, "Emergency call answered")
        
        // Check conference mode
        when (getConferenceMode()) {
            CONFERENCE_MODE_IMMEDIATE -> {
                // In immediate mode, we continue calling other contacts to create conference
                // For now, just log - full conference implementation would be more complex
                Log.i(TAG, "Immediate conference mode - emergency call established")
                stopEmergency()
            }
            CONFERENCE_MODE_MANUAL -> {
                // In manual mode, we stop the emergency sequence
                Log.i(TAG, "Manual conference mode - emergency call established")
                stopEmergency()
            }
        }
    }
    
    /**
     * Handle when an emergency call is disconnected
     */
    fun onEmergencyCallDisconnected(call: Call) {
        if (!isEmergencyActive.get() || call != currentEmergencyCall) return
        
        Log.i(TAG, "Emergency call disconnected")
        currentEmergencyCall = null
        
        // If emergency is still active, try next contact
        if (isEmergencyActive.get()) {
            callNextEmergencyContact()
        }
    }
    
    /**
     * Call next emergency contact in round-robin fashion
     */
    private fun callNextEmergencyContact() {
        if (!isEmergencyActive.get()) return
        
        val emergencyContacts = getEmergencyContacts()
        if (emergencyContacts.isEmpty()) {
            Log.e(TAG, "No emergency contacts available")
            stopEmergency()
            return
        }
        
        val contactIndex = currentContactIndex.get()
        val contact = emergencyContacts[contactIndex % emergencyContacts.size]
        
        Log.i(TAG, "Calling emergency contact $contact (${contactIndex + 1}/${emergencyContacts.size})")
        
        // Notify listeners
        emergencyListeners.forEach { 
            it.onEmergencyContactCalled(contact, contactIndex + 1, emergencyContacts.size) 
        }
        
        try {
            // Use Intent to make emergency call instead of requiring SimpleActivity context
            val callIntent = android.content.Intent(android.content.Intent.ACTION_CALL).apply {
                data = android.net.Uri.parse("tel:$contact")
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
            }
            
            try {
                context.startActivity(callIntent)
                Log.i(TAG, "Emergency call initiated to $contact")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start call activity", e)
                // Move to next contact on error
                currentContactIndex.incrementAndGet()
                handler.postDelayed({ callNextEmergencyContact() }, 1000)
                return
            }
            
            // Set up timeout for this call
            scheduleEmergencyTimeout(contact)
            
        } catch (e: Exception) {
            Log.e(TAG, "Error initiating emergency call to $contact", e)
            // Move to next contact immediately on error
            currentContactIndex.incrementAndGet()
            handler.postDelayed({ callNextEmergencyContact() }, 1000)
        }
    }
    
    /**
     * Schedule timeout for current emergency call
     */
    private fun scheduleEmergencyTimeout(contact: String) {
        // Cancel any existing timeout
        emergencyTimeoutRunnable?.let { handler.removeCallbacks(it) }
        
        val timeoutMs = getEmergencyTimeout() * 1000L
        emergencyTimeoutRunnable = Runnable {
            Log.i(TAG, "Emergency call to $contact timed out after ${getEmergencyTimeout()}s")
            
            // Notify listeners about timeout
            emergencyListeners.forEach { it.onEmergencyTimeout(contact) }
            
            // Move to next contact
            currentContactIndex.incrementAndGet()
            
            // End current call if still active
            currentEmergencyCall?.let { call ->
                try {
                    call.disconnect()
                } catch (e: Exception) {
                    Log.e(TAG, "Error disconnecting timed out call", e)
                }
            }
            currentEmergencyCall = null
            
            // Try next contact
            callNextEmergencyContact()
        }
        
        handler.postDelayed(emergencyTimeoutRunnable!!, timeoutMs)
    }
    
    /**
     * Get current emergency status for UI display
     */
    fun getEmergencyStatus(): EmergencyStatus? {
        if (!isEmergencyActive.get()) return null
        
        val contacts = getEmergencyContacts()
        val currentIndex = currentContactIndex.get()
        val currentContact = if (contacts.isNotEmpty()) {
            contacts[currentIndex % contacts.size]
        } else {
            null
        }
        
        return EmergencyStatus(
            isActive = true,
            currentContact = currentContact,
            contactIndex = currentIndex + 1,
            totalContacts = contacts.size,
            elapsedTimeMs = System.currentTimeMillis() - emergencyStartTime
        )
    }
    
    /**
     * Check if CALL_PHONE permission is granted
     */
    private fun hasCallPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context, 
            android.Manifest.permission.CALL_PHONE
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    
    /**
     * Get emergency manager status for debugging
     */
    fun getEmergencyManagerStatus(): EmergencyManagerStatus {
        return EmergencyManagerStatus(
            isActive = isEmergencyActive.get(),
            contactsConfigured = getEmergencyContacts().size,
            hasCallPermission = hasCallPermission(),
            currentTimeout = getEmergencyTimeout(),
            locationSharingEnabled = isLocationSharingEnabled(),
            smsCommandsEnabled = isSmsCommandsEnabled(),
            emergencyFunctionalityEnabled = isEmergencyFunctionalityEnabled()
        )
    }
    
    data class EmergencyStatus(
        val isActive: Boolean,
        val currentContact: String?,
        val contactIndex: Int,
        val totalContacts: Int,
        val elapsedTimeMs: Long
    )
    
    data class EmergencyManagerStatus(
        val isActive: Boolean,
        val contactsConfigured: Int,
        val hasCallPermission: Boolean,
        val currentTimeout: Int,
        val locationSharingEnabled: Boolean,
        val smsCommandsEnabled: Boolean,
        val emergencyFunctionalityEnabled: Boolean
    )
}