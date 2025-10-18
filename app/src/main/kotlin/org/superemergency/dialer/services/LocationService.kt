package org.superemergency.dialer.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import androidx.core.app.NotificationCompat
import org.superemergency.dialer.R
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.telephony.SmsManager
import android.util.Log
import androidx.core.app.ActivityCompat
import org.superemergency.dialer.emergency.EmergencyManager
import java.util.concurrent.atomic.AtomicBoolean

/**
 * LocationService handles emergency location sharing functionality.
 * Provides location to emergency contacts via SMS when emergency is triggered.
 */
class LocationService : Service() {
    companion object {
        private const val TAG = "LocationService"
        private const val LOCATION_TIMEOUT_MS = 30000L // 30 seconds
        private const val MIN_TIME_BETWEEN_UPDATES = 5000L // 5 seconds
        private const val MIN_DISTANCE_CHANGE = 10f // 10 meters
        
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "emergency_location_channel"
        
        // Action to start location sharing
        const val ACTION_SHARE_LOCATION = "org.superemergency.dialer.SHARE_LOCATION"
        
        fun startLocationSharing(context: Context) {
            val intent = Intent(context, LocationService::class.java).apply {
                action = ACTION_SHARE_LOCATION
            }
            context.startService(intent)
        }
    }
    
    private var locationManager: LocationManager? = null
    private val handler = Handler(Looper.getMainLooper())
    private val isLocationRequested = AtomicBoolean(false)
    private var locationTimeoutRunnable: Runnable? = null
    
    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            Log.d(TAG, "Location received: ${location.latitude}, ${location.longitude}")
            handleLocationReceived(location)
        }
        
        override fun onProviderEnabled(provider: String) {
            Log.d(TAG, "Location provider enabled: $provider")
        }
        
        override fun onProviderDisabled(provider: String) {
            Log.w(TAG, "Location provider disabled: $provider")
        }
        
        @Deprecated("Deprecated in API level 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {
            Log.d(TAG, "Location provider status changed: $provider, status: $status")
        }
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Start as foreground service for Android 8.0+
        startForeground()
        
        when (intent?.action) {
            ACTION_SHARE_LOCATION -> {
                Log.i(TAG, "Starting location sharing")
                requestCurrentLocation()
            }
        }
        
        // Don't restart automatically - emergency should explicitly trigger
        return START_NOT_STICKY
    }
    
    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        createNotificationChannel()
        Log.d(TAG, "LocationService created")
    }
    
    private fun createNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Emergency Location Sharing",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for emergency location sharing"
            }
            
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }
    
    private fun startForeground() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Emergency Location Sharing")
            .setContentText("Acquiring location for emergency contacts...")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        
        startForeground(NOTIFICATION_ID, notification)
    }
    
    override fun onDestroy() {
        super.onDestroy()
        stopLocationUpdates()
        Log.d(TAG, "LocationService destroyed")
    }
    
    /**
     * Request current location for emergency sharing
     */
    private fun requestCurrentLocation() {
        if (isLocationRequested.get()) {
            Log.w(TAG, "Location request already in progress")
            return
        }
        
        if (!hasLocationPermissions()) {
            Log.e(TAG, "Location permissions not granted")
            stopSelf()
            return
        }
        
        val locationManager = this.locationManager
        if (locationManager == null) {
            Log.e(TAG, "LocationManager not available")
            stopSelf()
            return
        }
        
        isLocationRequested.set(true)
        
        // Set up timeout for location request
        locationTimeoutRunnable = Runnable {
            Log.w(TAG, "Location request timed out")
            handleLocationTimeout()
        }
        handler.postDelayed(locationTimeoutRunnable!!, LOCATION_TIMEOUT_MS)
        
        try {
            // Try GPS first for accuracy
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                Log.d(TAG, "Requesting GPS location")
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    MIN_TIME_BETWEEN_UPDATES,
                    MIN_DISTANCE_CHANGE,
                    locationListener
                )
            }
            
            // Also try network provider as backup
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                Log.d(TAG, "Requesting network location")
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    MIN_TIME_BETWEEN_UPDATES,
                    MIN_DISTANCE_CHANGE,
                    locationListener
                )
            }
            
            // Try to get last known location immediately
            val lastKnownGps = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val lastKnownNetwork = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            
            // Use the more recent/accurate last known location
            val lastKnown = when {
                lastKnownGps != null && lastKnownNetwork != null -> {
                    if (lastKnownGps.time > lastKnownNetwork.time) lastKnownGps else lastKnownNetwork
                }
                lastKnownGps != null -> lastKnownGps
                lastKnownNetwork != null -> lastKnownNetwork
                else -> null
            }
            
            if (lastKnown != null && isRecentLocation(lastKnown)) {
                Log.d(TAG, "Using recent last known location")
                handleLocationReceived(lastKnown)
            }
            
        } catch (e: SecurityException) {
            Log.e(TAG, "Security exception requesting location", e)
            stopSelf()
        } catch (e: Exception) {
            Log.e(TAG, "Error requesting location", e)
            stopSelf()
        }
    }
    
    /**
     * Handle when location is successfully received
     */
    private fun handleLocationReceived(location: Location) {
        if (!isLocationRequested.get()) {
            return // Already handled or cancelled
        }
        
        Log.i(TAG, "Location obtained: lat=${location.latitude}, lng=${location.longitude}, accuracy=${location.accuracy}m")
        
        // Cancel timeout and stop location updates
        locationTimeoutRunnable?.let { handler.removeCallbacks(it) }
        stopLocationUpdates()
        isLocationRequested.set(false)
        
        // Share location with emergency contacts
        shareLocationWithContacts(location)
        
        // Stop service
        stopSelf()
    }
    
    /**
     * Handle when location request times out
     */
    private fun handleLocationTimeout() {
        Log.w(TAG, "Location request timed out")
        stopLocationUpdates()
        isLocationRequested.set(false)
        
        // Send message indicating location unavailable
        sendLocationUnavailableMessage()
        
        stopSelf()
    }
    
    /**
     * Stop location updates
     */
    private fun stopLocationUpdates() {
        try {
            locationManager?.removeUpdates(locationListener)
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping location updates", e)
        }
    }
    
    /**
     * Share location with emergency contacts via SMS
     */
    private fun shareLocationWithContacts(location: Location) {
        val emergencyManager = EmergencyManager.getInstance(this)
        val emergencyContacts = emergencyManager.getEmergencyContacts()
        
        if (emergencyContacts.isEmpty()) {
            Log.w(TAG, "No emergency contacts to share location with")
            return
        }
        
        val locationMessage = buildLocationMessage(location)
        val smsManager = SmsManager.getDefault()
        
        for (contact in emergencyContacts) {
            try {
                Log.d(TAG, "Sending location to: $contact")
                smsManager.sendTextMessage(contact, null, locationMessage, null, null)
            } catch (e: Exception) {
                Log.e(TAG, "Error sending location SMS to $contact", e)
            }
        }
        
        Log.i(TAG, "Location shared with ${emergencyContacts.size} emergency contacts")
    }
    
    /**
     * Send message when location is unavailable
     */
    private fun sendLocationUnavailableMessage() {
        val emergencyManager = EmergencyManager.getInstance(this)
        val emergencyContacts = emergencyManager.getEmergencyContacts()
        
        if (emergencyContacts.isEmpty()) {
            return
        }
        
        val message = "EMERGENCY: Location sharing requested but location unavailable. Please call immediately."
        val smsManager = SmsManager.getDefault()
        
        for (contact in emergencyContacts) {
            try {
                smsManager.sendTextMessage(contact, null, message, null, null)
            } catch (e: Exception) {
                Log.e(TAG, "Error sending location unavailable SMS to $contact", e)
            }
        }
    }
    
    /**
     * Build location message for SMS
     */
    private fun buildLocationMessage(location: Location): String {
        val googleMapsUrl = "https://maps.google.com/?q=${location.latitude},${location.longitude}"
        val accuracy = if (location.hasAccuracy()) "±${location.accuracy.toInt()}m" else "unknown accuracy"
        
        return "EMERGENCY LOCATION: $googleMapsUrl (Accuracy: $accuracy) - Please respond immediately!"
    }
    
    /**
     * Check if location is recent enough to use
     */
    private fun isRecentLocation(location: Location): Boolean {
        val age = System.currentTimeMillis() - location.time
        return age < 5 * 60 * 1000 // 5 minutes
    }
    
    /**
     * Check if location permissions are granted
     */
    private fun hasLocationPermissions(): Boolean {
        return ActivityCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED &&
        ActivityCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
}