package org.superemergency.dialer.tiles

import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import androidx.annotation.RequiresApi
import org.superemergency.dialer.R
import org.superemergency.dialer.activities.MainActivity
import org.superemergency.dialer.emergency.EmergencyManager

/**
 * Quick Settings Tile for emergency functionality
 * Available on Android 7.0 (API 24) and higher
 */
@RequiresApi(Build.VERSION_CODES.N)
class EmergencyTileService : TileService() {
    
    companion object {
        private const val TAG = "EmergencyTileService"
    }
    
    private lateinit var emergencyManager: EmergencyManager
    
    override fun onCreate() {
        super.onCreate()
        emergencyManager = EmergencyManager.getInstance(this)
        Log.d(TAG, "Emergency Tile Service created")
    }
    
    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "Emergency Tile Service destroyed")
    }
    
    override fun onTileAdded() {
        super.onTileAdded()
        Log.d(TAG, "Emergency tile added to Quick Settings")
        updateTile()
    }
    
    override fun onTileRemoved() {
        super.onTileRemoved()
        Log.d(TAG, "Emergency tile removed from Quick Settings")
    }
    
    override fun onStartListening() {
        super.onStartListening()
        Log.d(TAG, "Started listening to tile state")
        updateTile()
    }
    
    override fun onStopListening() {
        super.onStopListening()
        Log.d(TAG, "Stopped listening to tile state")
    }
    
    override fun onClick() {
        super.onClick()
        Log.d(TAG, "Emergency tile clicked")
        
        val emergencyContacts = emergencyManager.getEmergencyContacts()
        
        if (emergencyContacts.isEmpty()) {
            // No emergency contacts configured - open settings
            Log.i(TAG, "No emergency contacts - opening settings")
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_emergency_settings", true)
            }
            startActivityAndCollapse(intent)
        } else {
            // Emergency contacts available - toggle emergency state
            if (emergencyManager.isEmergencyActive()) {
                // Stop emergency
                emergencyManager.stopEmergency()
                Log.i(TAG, "Emergency stopped via Quick Settings tile")
            } else {
                // Start emergency
                val started = emergencyManager.startEmergency()
                if (started) {
                    Log.i(TAG, "Emergency started via Quick Settings tile")
                } else {
                    Log.w(TAG, "Failed to start emergency via Quick Settings tile")
                }
            }
        }
        
        // Update tile to reflect new state
        updateTile()
    }
    
    /**
     * Update the tile appearance based on current emergency state
     */
    private fun updateTile() {
        val tile = qsTile ?: return
        
        val isEmergencyActive = emergencyManager.isEmergencyActive()
        val emergencyContacts = emergencyManager.getEmergencyContacts()
        
        when {
            isEmergencyActive -> {
                // Emergency is active
                tile.state = Tile.STATE_ACTIVE
                tile.label = "Emergency Active"
                tile.contentDescription = "Emergency is currently active. Tap to stop."
                
                // Get current status for subtitle
                val status = emergencyManager.getEmergencyStatus()
                tile.subtitle = status?.let { 
                    "Calling ${it.currentContact} (${it.contactIndex}/${it.totalContacts})" 
                } ?: "Emergency Active"
                
                // Use red icon for active emergency
                tile.icon = Icon.createWithResource(this, R.drawable.ic_emergency_vector)
            }
            
            emergencyContacts.isEmpty() -> {
                // No emergency contacts configured
                tile.state = Tile.STATE_INACTIVE
                tile.label = "Emergency Setup"
                tile.subtitle = "Tap to configure"
                tile.contentDescription = "No emergency contacts configured. Tap to set up emergency contacts."
                tile.icon = Icon.createWithResource(this, R.drawable.ic_emergency_vector)
            }
            
            else -> {
                // Ready for emergency
                tile.state = Tile.STATE_INACTIVE
                tile.label = "Emergency"
                tile.subtitle = "${emergencyContacts.size} contacts ready"
                tile.contentDescription = "Emergency contacts configured. Tap to start emergency calling."
                tile.icon = Icon.createWithResource(this, R.drawable.ic_emergency_vector)
            }
        }
        
        tile.updateTile()
        Log.d(TAG, "Tile updated - State: ${tile.state}, Label: ${tile.label}")
    }
}