package org.superemergency.dialer.security

import android.app.AlertDialog
import android.content.Context
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.util.Log
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * PIN input dialog with security validation and rate limiting
 */
class PinInputDialog(
    private val context: Context,
    private val mode: Mode,
    private val callback: PinCallback
) {
    
    companion object {
        private const val TAG = "PinInputDialog"
        private const val MIN_PIN_LENGTH = 4
        private const val MAX_PIN_LENGTH = 8
        private const val MAX_FAILED_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MS = 5 * 60 * 1000L // 5 minutes
    }
    
    enum class Mode {
        SETUP,      // Setting up PIN for the first time
        VERIFY,     // Verifying existing PIN
        CHANGE      // Changing existing PIN
    }
    
    interface PinCallback {
        fun onPinSuccess()
        fun onPinFailure(reason: String)
        fun onPinCancelled()
    }
    
    private val encryptedPrefs = EncryptedPreferencesHelper.getInstance(context)
    private var currentDialog: AlertDialog? = null
    
    fun show() {
        when (mode) {
            Mode.SETUP -> showSetupDialog()
            Mode.VERIFY -> showVerifyDialog()
            Mode.CHANGE -> showChangeDialog()
        }
    }
    
    private fun showSetupDialog() {
        val layout = createDialogLayout("Set up PIN", 
            "Create a secure PIN to protect emergency settings")
        
        val pinInput = layout.findViewById<EditText>(android.R.id.edit)
        val confirmLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 20, 0, 0)
        }
        
        val confirmLabel = TextView(context).apply {
            text = "Confirm PIN:"
            setPadding(0, 0, 0, 8)
        }
        confirmLayout.addView(confirmLabel)
        
        val confirmInput = EditText(context).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            transformationMethod = PasswordTransformationMethod.getInstance()
            hint = "Confirm PIN"
        }
        confirmLayout.addView(confirmInput)
        
        layout.addView(confirmLayout)
        
        val dialog = AlertDialog.Builder(context)
            .setTitle("Setup Emergency PIN")
            .setView(layout)
            .setPositiveButton("Setup") { _, _ ->
                val pin = pinInput.text.toString()
                val confirmPin = confirmInput.text.toString()
                handleSetupPin(pin, confirmPin)
            }
            .setNegativeButton("Cancel") { _, _ ->
                callback.onPinCancelled()
            }
            .setCancelable(false)
            .create()
        
        currentDialog = dialog
        dialog.show()
    }
    
    private fun showVerifyDialog() {
        // Check for lockout
        if (isLockedOut()) {
            val remainingTime = getRemainingLockoutTime()
            callback.onPinFailure("Too many failed attempts. Try again in ${remainingTime / 1000} seconds.")
            return
        }
        
        val layout = createDialogLayout("Enter PIN", 
            "Enter your PIN to access emergency settings")
        
        val pinInput = layout.findViewById<EditText>(android.R.id.edit)
        
        val dialog = AlertDialog.Builder(context)
            .setTitle("Enter PIN")
            .setView(layout)
            .setPositiveButton("Verify") { _, _ ->
                val pin = pinInput.text.toString()
                handleVerifyPin(pin)
            }
            .setNegativeButton("Cancel") { _, _ ->
                callback.onPinCancelled()
            }
            .setCancelable(false)
            .create()
        
        currentDialog = dialog
        dialog.show()
    }
    
    private fun showChangeDialog() {
        // First verify current PIN
        showVerifyDialog()
        // After successful verification, show setup dialog for new PIN
        // This is handled in the callback
    }
    
    private fun createDialogLayout(title: String, description: String): LinearLayout {
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 50, 50, 50)
        }
        
        val titleText = TextView(context).apply {
            text = title
            textSize = 18f
            setPadding(0, 0, 0, 10)
        }
        layout.addView(titleText)
        
        val descText = TextView(context).apply {
            text = description
            setPadding(0, 0, 0, 20)
        }
        layout.addView(descText)
        
        val pinLabel = TextView(context).apply {
            text = "PIN (${MIN_PIN_LENGTH}-${MAX_PIN_LENGTH} digits):"
            setPadding(0, 0, 0, 8)
        }
        layout.addView(pinLabel)
        
        val pinInput = EditText(context).apply {
            id = android.R.id.edit
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            transformationMethod = PasswordTransformationMethod.getInstance()
            hint = "Enter PIN"
            maxLines = 1
        }
        layout.addView(pinInput)
        
        // Show failed attempts warning if applicable
        val failedAttempts = encryptedPrefs.getFailedPinAttempts()
        if (failedAttempts > 0) {
            val warningText = TextView(context).apply {
                text = "⚠️ $failedAttempts failed attempts. ${MAX_FAILED_ATTEMPTS - failedAttempts} remaining before lockout."
                setTextColor(context.resources.getColor(android.R.color.holo_red_dark, null))
                setPadding(0, 10, 0, 0)
                textSize = 12f
            }
            layout.addView(warningText)
        }
        
        return layout
    }
    
    private fun handleSetupPin(pin: String, confirmPin: String) {
        // Validate PIN format
        if (!isValidPinFormat(pin)) {
            callback.onPinFailure("PIN must be ${MIN_PIN_LENGTH}-${MAX_PIN_LENGTH} digits")
            return
        }
        
        // Check PIN confirmation
        if (pin != confirmPin) {
            callback.onPinFailure("PINs do not match")
            return
        }
        
        // Generate salt and hash PIN
        val salt = generateSalt()
        val hashedPin = hashPin(pin, salt)
        
        // Store securely
        if (encryptedPrefs.storePinHash(hashedPin, salt)) {
            Log.i(TAG, "PIN setup completed successfully")
            callback.onPinSuccess()
        } else {
            callback.onPinFailure("Failed to store PIN securely")
        }
    }
    
    private fun handleVerifyPin(pin: String) {
        if (!isValidPinFormat(pin)) {
            encryptedPrefs.recordPinAttempt(false)
            callback.onPinFailure("Invalid PIN format")
            return
        }
        
        val (storedHash, salt) = encryptedPrefs.getPinHashAndSalt()
        
        if (storedHash == null || salt == null) {
            callback.onPinFailure("PIN not set up")
            return
        }
        
        val inputHash = hashPin(pin, salt)
        
        if (inputHash == storedHash) {
            Log.i(TAG, "PIN verification successful")
            encryptedPrefs.recordPinAttempt(true)
            
            if (mode == Mode.CHANGE) {
                // Show setup dialog for new PIN
                PinInputDialog(context, Mode.SETUP, object : PinCallback {
                    override fun onPinSuccess() {
                        callback.onPinSuccess()
                    }
                    
                    override fun onPinFailure(reason: String) {
                        callback.onPinFailure("Failed to set new PIN: $reason")
                    }
                    
                    override fun onPinCancelled() {
                        callback.onPinCancelled()
                    }
                }).show()
            } else {
                callback.onPinSuccess()
            }
        } else {
            Log.w(TAG, "PIN verification failed")
            encryptedPrefs.recordPinAttempt(false)
            
            val failedAttempts = encryptedPrefs.getFailedPinAttempts()
            if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
                callback.onPinFailure("Too many failed attempts. Access locked for ${LOCKOUT_DURATION_MS / 60000} minutes.")
            } else {
                callback.onPinFailure("Incorrect PIN. ${MAX_FAILED_ATTEMPTS - failedAttempts} attempts remaining.")
            }
        }
    }
    
    private fun isValidPinFormat(pin: String): Boolean {
        return pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it.isDigit() }
    }
    
    private fun generateSalt(): String {
        val random = SecureRandom()
        val saltBytes = ByteArray(32)
        random.nextBytes(saltBytes)
        return android.util.Base64.encodeToString(saltBytes, android.util.Base64.DEFAULT)
    }
    
    private fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val saltedPin = "$pin$salt"
        val hashBytes = digest.digest(saltedPin.toByteArray())
        return android.util.Base64.encodeToString(hashBytes, android.util.Base64.DEFAULT)
    }
    
    private fun isLockedOut(): Boolean {
        val failedAttempts = encryptedPrefs.getFailedPinAttempts()
        val lastAttemptTime = encryptedPrefs.getLastPinAttemptTime()
        
        return failedAttempts >= MAX_FAILED_ATTEMPTS && 
               (System.currentTimeMillis() - lastAttemptTime) < LOCKOUT_DURATION_MS
    }
    
    private fun getRemainingLockoutTime(): Long {
        val lastAttemptTime = encryptedPrefs.getLastPinAttemptTime()
        val elapsedTime = System.currentTimeMillis() - lastAttemptTime
        return maxOf(0, LOCKOUT_DURATION_MS - elapsedTime)
    }
    
    fun dismiss() {
        currentDialog?.dismiss()
        currentDialog = null
    }
}