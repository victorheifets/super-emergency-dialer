package org.superemergency.dialer.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SmsMessage
import android.util.Log
import org.superemergency.dialer.emergency.EmergencyManager
import org.superemergency.dialer.security.SecurityManager
import org.superemergency.dialer.services.LocationService
import java.util.concurrent.atomic.AtomicBoolean

/**
 * SmsCommandReceiver handles incoming SMS commands for emergency features.
 * Supports commands like volume control, ring activation, location sharing, and callback requests.
 * Enhanced with security features: rate limiting, strict phone validation, and audit logging.
 */
class SmsCommandReceiver : BroadcastReceiver() {
    companion object {
        private const val TAG = "SmsCommandReceiver"
        
        // SMS Commands
        private const val CMD_VOLUME_MAX = "VOLUME_MAX"
        private const val CMD_VOLUME_UP = "VOLUME_UP"
        private const val CMD_VOLUME_DOWN = "VOLUME_DOWN"
        private const val CMD_RING = "RING"
        private const val CMD_STOP_RING = "STOP_RING"
        private const val CMD_LOCATION = "LOCATION"
        private const val CMD_CALLBACK = "CALLBACK"
        private const val CMD_EMERGENCY = "EMERGENCY"
        private const val CMD_STATUS = "STATUS"
        
        // Command prefix for security
        private const val COMMAND_PREFIX = "EMRG:"
        
        private var isRinging = AtomicBoolean(false)
        private var ringtonPlayer: MediaPlayer? = null
        
        // Security components
        private var securityManager: SecurityManager? = null
    }
    
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            return
        }
        
        try {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            for (message in messages) {
                processMessage(context, message)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error processing SMS", e)
        }
    }
    
    /**
     * Process incoming SMS message for commands with enhanced security
     */
    private fun processMessage(context: Context, message: SmsMessage) {
        val messageBody = message.messageBody ?: return
        val senderNumber = message.originatingAddress ?: return
        
        // Initialize security manager if needed
        if (securityManager == null) {
            securityManager = SecurityManager.getInstance(context)
        }
        
        Log.d(TAG, "Received SMS from $senderNumber: [message content hidden for security]")
        
        // Check if SMS commands are enabled
        val emergencyManager = EmergencyManager.getInstance(context)
        if (!emergencyManager.isSmsCommandsEnabled()) {
            Log.d(TAG, "SMS commands disabled, ignoring message")
            return
        }
        
        // Check if message contains emergency command
        if (!messageBody.uppercase().startsWith(COMMAND_PREFIX)) {
            Log.d(TAG, "SMS does not contain emergency command prefix, ignoring")
            return
        }
        
        // Extract command
        val command = messageBody.uppercase().substring(COMMAND_PREFIX.length).trim()
        
        // Perform comprehensive security validation
        val emergencyContacts = emergencyManager.getEmergencyContacts()
        val validationResult = securityManager?.validateSmsCommand(senderNumber, command, messageBody, emergencyContacts)
        
        if (validationResult?.isValid != true) {
            Log.w(TAG, "Security validation failed: ${validationResult?.reason}")
            
            // Send appropriate response based on validation failure
            val responseMessage = when {
                validationResult?.reason?.contains("Phone number validation failed") == true -> 
                    "Access denied: Not an authorized emergency contact"
                validationResult?.reason?.contains("Rate limit exceeded") == true -> 
                    "Rate limit exceeded. Please wait before sending another command."
                validationResult?.reason?.contains("Invalid command format") == true -> 
                    "Invalid command format. Use EMRG: prefix followed by a valid command."
                else -> "Command rejected for security reasons"
            }
            
            sendResponse(context, senderNumber, responseMessage)
            return
        }
        
        Log.i(TAG, "Security validation passed: Processing command $command from $senderNumber")
        
        processCommand(context, command, senderNumber)
    }
    
    
    /**
     * Process emergency command with execution timing and audit logging
     */
    private fun processCommand(context: Context, command: String, senderNumber: String) {
        val startTime = System.currentTimeMillis()
        
        try {
            when {
                command == CMD_VOLUME_MAX -> handleVolumeMax(context, senderNumber)
                command == CMD_VOLUME_UP -> handleVolumeUp(context, senderNumber)
                command == CMD_VOLUME_DOWN -> handleVolumeDown(context, senderNumber)
                command == CMD_RING -> handleRing(context, senderNumber)
                command == CMD_STOP_RING -> handleStopRing(context, senderNumber)
                command == CMD_LOCATION -> handleLocationRequest(context, senderNumber)
                command == CMD_CALLBACK -> handleCallbackRequest(context, senderNumber)
                command == CMD_EMERGENCY -> handleEmergencyTrigger(context, senderNumber)
                command == CMD_STATUS -> handleStatusRequest(context, senderNumber)
                else -> {
                    Log.w(TAG, "Unknown command: $command")
                    sendResponse(context, senderNumber, "Unknown command: $command")
                    return
                }
            }
            
            val executionTime = System.currentTimeMillis() - startTime
            Log.d(TAG, "Command $command executed successfully in ${executionTime}ms")
            
        } catch (e: Exception) {
            val executionTime = System.currentTimeMillis() - startTime
            Log.e(TAG, "Error executing command $command", e)
            Log.e(TAG, "Command execution failed after ${executionTime}ms")
            sendResponse(context, senderNumber, "Error executing command")
        }
    }
    
    /**
     * Handle volume max command
     */
    private fun handleVolumeMax(context: Context, senderNumber: String) {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING)
            audioManager.setStreamVolume(AudioManager.STREAM_RING, maxVolume, 0)
            audioManager.setStreamVolume(AudioManager.STREAM_NOTIFICATION, maxVolume, 0)
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxVolume, 0)
            
            Log.i(TAG, "Volume set to maximum by $senderNumber")
            sendResponse(context, senderNumber, "Volume set to maximum")
        } catch (e: Exception) {
            Log.e(TAG, "Error setting volume to max", e)
            sendResponse(context, senderNumber, "Error setting volume")
        }
    }
    
    /**
     * Handle volume up command
     */
    private fun handleVolumeUp(context: Context, senderNumber: String) {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_RAISE, 0)
            audioManager.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_RAISE, 0)
            
            val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_RING)
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING)
            
            Log.i(TAG, "Volume increased by $senderNumber to $currentVolume/$maxVolume")
            sendResponse(context, senderNumber, "Volume: $currentVolume/$maxVolume")
        } catch (e: Exception) {
            Log.e(TAG, "Error increasing volume", e)
            sendResponse(context, senderNumber, "Error adjusting volume")
        }
    }
    
    /**
     * Handle volume down command
     */
    private fun handleVolumeDown(context: Context, senderNumber: String) {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_LOWER, 0)
            audioManager.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_LOWER, 0)
            
            val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_RING)
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING)
            
            Log.i(TAG, "Volume decreased by $senderNumber to $currentVolume/$maxVolume")
            sendResponse(context, senderNumber, "Volume: $currentVolume/$maxVolume")
        } catch (e: Exception) {
            Log.e(TAG, "Error decreasing volume", e)
            sendResponse(context, senderNumber, "Error adjusting volume")
        }
    }
    
    /**
     * Handle ring command
     */
    private fun handleRing(context: Context, senderNumber: String) {
        if (isRinging.get()) {
            sendResponse(context, senderNumber, "Already ringing")
            return
        }
        
        try {
            val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtonPlayer = MediaPlayer().apply {
                setDataSource(context, ringtoneUri)
                isLooping = true
                prepare()
                start()
            }
            
            isRinging.set(true)
            
            // Auto-stop after 2 minutes
            Handler(Looper.getMainLooper()).postDelayed({
                handleStopRing(context, "AUTO_STOP")
            }, 120000)
            
            Log.i(TAG, "Ring started by $senderNumber")
            sendResponse(context, senderNumber, "Phone is now ringing")
        } catch (e: Exception) {
            Log.e(TAG, "Error starting ring", e)
            sendResponse(context, senderNumber, "Error starting ring")
        }
    }
    
    /**
     * Handle stop ring command
     */
    private fun handleStopRing(context: Context, senderNumber: String) {
        if (!isRinging.get()) {
            if (senderNumber != "AUTO_STOP") {
                sendResponse(context, senderNumber, "Not currently ringing")
            }
            return
        }
        
        try {
            ringtonPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
            ringtonPlayer = null
            isRinging.set(false)
            
            Log.i(TAG, "Ring stopped by $senderNumber")
            if (senderNumber != "AUTO_STOP") {
                sendResponse(context, senderNumber, "Ring stopped")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping ring", e)
            if (senderNumber != "AUTO_STOP") {
                sendResponse(context, senderNumber, "Error stopping ring")
            }
        }
    }
    
    /**
     * Handle location request command
     */
    private fun handleLocationRequest(context: Context, senderNumber: String) {
        try {
            LocationService.startLocationSharing(context)
            Log.i(TAG, "Location sharing requested by $senderNumber")
            sendResponse(context, senderNumber, "Location sharing initiated")
        } catch (e: Exception) {
            Log.e(TAG, "Error starting location sharing", e)
            sendResponse(context, senderNumber, "Error sharing location")
        }
    }
    
    /**
     * Handle callback request command
     */
    private fun handleCallbackRequest(context: Context, senderNumber: String) {
        try {
            val emergencyManager = EmergencyManager.getInstance(context)
            
            // Start emergency calling sequence
            val success = emergencyManager.startEmergency()
            
            if (success) {
                Log.i(TAG, "Emergency callback initiated by $senderNumber")
                sendResponse(context, senderNumber, "Emergency callback initiated")
            } else {
                Log.w(TAG, "Emergency callback already active or failed")
                sendResponse(context, senderNumber, "Emergency system busy or no contacts configured")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error initiating callback", e)
            sendResponse(context, senderNumber, "Error initiating callback")
        }
    }
    
    /**
     * Handle emergency trigger command
     */
    private fun handleEmergencyTrigger(context: Context, senderNumber: String) {
        try {
            // Start location sharing
            LocationService.startLocationSharing(context)
            
            // Start emergency calling
            val emergencyManager = EmergencyManager.getInstance(context)
            emergencyManager.startEmergency()
            
            Log.i(TAG, "Full emergency triggered by $senderNumber")
            sendResponse(context, senderNumber, "Full emergency mode activated")
        } catch (e: Exception) {
            Log.e(TAG, "Error triggering emergency", e)
            sendResponse(context, senderNumber, "Error activating emergency mode")
        }
    }
    
    /**
     * Handle status request command
     */
    private fun handleStatusRequest(context: Context, senderNumber: String) {
        try {
            val emergencyManager = EmergencyManager.getInstance(context)
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            
            val isEmergencyActive = emergencyManager.isEmergencyActive()
            val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_RING)
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING)
            val isRingingNow = isRinging.get()
            
            val status = "Status: Emergency=${if (isEmergencyActive) "ACTIVE" else "INACTIVE"}, " +
                        "Volume=$currentVolume/$maxVolume, " +
                        "Ringing=${if (isRingingNow) "YES" else "NO"}"
            
            Log.i(TAG, "Status requested by $senderNumber: $status")
            sendResponse(context, senderNumber, status)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting status", e)
            sendResponse(context, senderNumber, "Error getting status")
        }
    }
    
    /**
     * Send response SMS
     */
    private fun sendResponse(context: Context, phoneNumber: String, message: String) {
        try {
            val smsManager = SmsManager.getDefault()
            smsManager.sendTextMessage(phoneNumber, null, "EMRG_RESPONSE: $message", null, null)
            Log.d(TAG, "Response sent to $phoneNumber: $message")
        } catch (e: Exception) {
            Log.e(TAG, "Error sending response SMS to $phoneNumber", e)
        }
    }
}