package org.superemergency.dialer.activities

import android.app.AlertDialog
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.fossify.commons.extensions.*
import org.superemergency.dialer.R
import org.superemergency.dialer.emergency.EmergencyManager
import org.superemergency.dialer.security.EncryptedPreferencesHelper
import org.superemergency.dialer.security.PinInputDialog

class EmergencySettingsActivity : SimpleActivity() {
    
    private lateinit var emergencyManager: EmergencyManager
    private lateinit var encryptedPrefs: EncryptedPreferencesHelper
    private var pinVerified = false
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        emergencyManager = EmergencyManager.getInstance(this)
        encryptedPrefs = EncryptedPreferencesHelper.getInstance(this)
        
        // Check if PIN is set up and verify before showing settings
        if (encryptedPrefs.isPinSetupComplete()) {
            verifyPinBeforeAccess()
        } else {
            // First time - offer to set up PIN
            showPinSetupDialog()
        }
    }
    
    private fun showPinSetupDialog() {
        val dialog = AlertDialog.Builder(this)
            .setTitle("Secure Emergency Settings")
            .setMessage("To protect your emergency settings, you can set up a PIN. This is optional but recommended for security.")
            .setPositiveButton("Set up PIN") { _, _ ->
                setupPin()
            }
            .setNegativeButton("Skip for now") { _, _ ->
                showEmergencySettingsDialog()
            }
            .setNeutralButton("Cancel") { _, _ ->
                finish()
            }
            .create()
        
        dialog.show()
    }
    
    private fun setupPin() {
        val pinDialog = PinInputDialog(this, PinInputDialog.Mode.SETUP, object : PinInputDialog.PinCallback {
            override fun onPinSuccess() {
                Toast.makeText(this@EmergencySettingsActivity, "PIN set up successfully", Toast.LENGTH_SHORT).show()
                pinVerified = true
                showEmergencySettingsDialog()
            }
            
            override fun onPinFailure(reason: String) {
                Toast.makeText(this@EmergencySettingsActivity, "PIN setup failed: $reason", Toast.LENGTH_LONG).show()
                showPinSetupDialog()
            }
            
            override fun onPinCancelled() {
                finish()
            }
        })
        pinDialog.show()
    }
    
    private fun verifyPinBeforeAccess() {
        val pinDialog = PinInputDialog(this, PinInputDialog.Mode.VERIFY, object : PinInputDialog.PinCallback {
            override fun onPinSuccess() {
                pinVerified = true
                showEmergencySettingsDialog()
            }
            
            override fun onPinFailure(reason: String) {
                Toast.makeText(this@EmergencySettingsActivity, "Access denied: $reason", Toast.LENGTH_LONG).show()
                finish()
            }
            
            override fun onPinCancelled() {
                finish()
            }
        })
        pinDialog.show()
    }
    
    private fun showEmergencySettingsDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 50, 50, 50)
        }
        
        // Emergency contacts field
        val contactsEdit = EditText(this).apply {
            hint = "Emergency contacts (comma-separated phone numbers)"
            // Load from encrypted storage if PIN is set up, otherwise from regular storage
            val contacts = if (encryptedPrefs.isPinSetupComplete()) {
                encryptedPrefs.getEmergencyContacts()
            } else {
                emergencyManager.getEmergencyContacts()
            }
            setText(contacts.joinToString(", "))
        }
        layout.addView(contactsEdit)
        
        // Add spacing
        layout.addView(TextView(this).apply { text = "" })
        
        // Timeout field
        val timeoutEdit = EditText(this).apply {
            hint = "Timeout in seconds (5-35)"
            setText(emergencyManager.getEmergencyTimeout().toString())
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        layout.addView(timeoutEdit)
        
        // Add spacing
        layout.addView(TextView(this).apply { text = "" })
        
        // Location sharing checkbox
        val locationSharingCheck = CheckBox(this).apply {
            text = "Enable location sharing during emergency"
            isChecked = emergencyManager.isLocationSharingEnabled()
        }
        layout.addView(locationSharingCheck)
        
        // SMS commands checkbox
        val smsCommandsCheck = CheckBox(this).apply {
            text = "Enable SMS commands from emergency contacts"
            isChecked = emergencyManager.isSmsCommandsEnabled()
        }
        layout.addView(smsCommandsCheck)
        
        // Add spacing and info text
        layout.addView(TextView(this).apply { 
            text = "\nSMS Commands:\nEMRG:VOLUME_MAX, EMRG:RING, EMRG:LOCATION, EMRG:CALLBACK, EMRG:EMERGENCY, EMRG:STATUS"
            textSize = 12f
        })
        
        // PIN management section
        layout.addView(TextView(this).apply { 
            text = "\n--- PIN Security ---"
            textSize = 14f
            setTypeface(null, android.graphics.Typeface.BOLD)
        })
        
        if (encryptedPrefs.isPinSetupComplete()) {
            val changePinButton = Button(this).apply {
                text = "Change PIN"
                setOnClickListener {
                    changePinClicked()
                }
            }
            layout.addView(changePinButton)
            
            val removePinButton = Button(this).apply {
                text = "Remove PIN"
                setOnClickListener {
                    removePinClicked()
                }
            }
            layout.addView(removePinButton)
        } else {
            val setupPinButton = Button(this).apply {
                text = "Set up PIN Protection"
                setOnClickListener {
                    setupPin()
                }
            }
            layout.addView(setupPinButton)
        }
        
        AlertDialog.Builder(this)
            .setTitle("Emergency Settings")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                saveEmergencySettings(
                    contactsEdit.text.toString(), 
                    timeoutEdit.text.toString(),
                    locationSharingCheck.isChecked,
                    smsCommandsCheck.isChecked
                )
            }
            .setNegativeButton("Cancel") { _, _ ->
                finish()
            }
            .setOnDismissListener {
                finish()
            }
            .show()
    }
    
    private fun saveEmergencySettings(contactsText: String, timeoutText: String, locationSharing: Boolean, smsCommands: Boolean) {
        try {
            // Parse and save contacts
            val contacts = contactsText.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            
            // Save to encrypted storage if PIN is set up, otherwise use regular storage
            if (encryptedPrefs.isPinSetupComplete()) {
                encryptedPrefs.storeEmergencyContacts(contacts)
                // Also update the regular storage for backward compatibility
                emergencyManager.setEmergencyContacts(contacts)
            } else {
                emergencyManager.setEmergencyContacts(contacts)
            }
            
            // Parse and save timeout
            val timeout = timeoutText.toIntOrNull() ?: emergencyManager.getEmergencyTimeout()
            emergencyManager.setEmergencyTimeout(timeout)
            
            // Save location sharing setting
            emergencyManager.setLocationSharingEnabled(locationSharing)
            
            // Save SMS commands setting
            emergencyManager.setSmsCommandsEnabled(smsCommands)
            
            Toast.makeText(this, "Emergency settings saved", Toast.LENGTH_SHORT).show()
            
        } catch (e: Exception) {
            Toast.makeText(this, "Error saving settings: ${e.message}", Toast.LENGTH_LONG).show()
        } finally {
            finish()
        }
    }
    
    private fun changePinClicked() {
        val pinDialog = PinInputDialog(this, PinInputDialog.Mode.CHANGE, object : PinInputDialog.PinCallback {
            override fun onPinSuccess() {
                Toast.makeText(this@EmergencySettingsActivity, "PIN changed successfully", Toast.LENGTH_SHORT).show()
                // Refresh the dialog to show updated PIN status
                showEmergencySettingsDialog()
            }
            
            override fun onPinFailure(reason: String) {
                Toast.makeText(this@EmergencySettingsActivity, "Failed to change PIN: $reason", Toast.LENGTH_LONG).show()
            }
            
            override fun onPinCancelled() {
                // Stay on current dialog
            }
        })
        pinDialog.show()
    }
    
    private fun removePinClicked() {
        AlertDialog.Builder(this)
            .setTitle("Remove PIN Protection")
            .setMessage("Are you sure you want to remove PIN protection? This will make your emergency settings less secure.")
            .setPositiveButton("Remove") { _, _ ->
                // First verify current PIN
                val pinDialog = PinInputDialog(this, PinInputDialog.Mode.VERIFY, object : PinInputDialog.PinCallback {
                    override fun onPinSuccess() {
                        // Move contacts from encrypted to regular storage
                        val encryptedContacts = encryptedPrefs.getEmergencyContacts()
                        emergencyManager.setEmergencyContacts(encryptedContacts)
                        
                        // Clear encrypted data
                        encryptedPrefs.clearPinData()
                        
                        Toast.makeText(this@EmergencySettingsActivity, "PIN protection removed", Toast.LENGTH_SHORT).show()
                        showEmergencySettingsDialog()
                    }
                    
                    override fun onPinFailure(reason: String) {
                        Toast.makeText(this@EmergencySettingsActivity, "Cannot remove PIN: $reason", Toast.LENGTH_LONG).show()
                    }
                    
                    override fun onPinCancelled() {
                        // Stay on current dialog
                    }
                })
                pinDialog.show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}