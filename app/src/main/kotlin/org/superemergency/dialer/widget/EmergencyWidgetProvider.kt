package org.superemergency.dialer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import org.superemergency.dialer.R
import org.superemergency.dialer.activities.MainActivity
import org.superemergency.dialer.emergency.EmergencyManager

/**
 * Emergency Widget Provider for quick emergency activation from home screen
 */
class EmergencyWidgetProvider : AppWidgetProvider() {
    
    companion object {
        private const val TAG = "EmergencyWidgetProvider"
        private const val ACTION_EMERGENCY_BUTTON_CLICK = "org.superemergency.dialer.EMERGENCY_WIDGET_CLICK"
        private const val ACTION_OPEN_SETTINGS = "org.superemergency.dialer.OPEN_SETTINGS"
    }
    
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        Log.d(TAG, "onUpdate called for ${appWidgetIds.size} widgets")
        
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }
    
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        
        Log.d(TAG, "onReceive: ${intent.action}")
        
        when (intent.action) {
            ACTION_EMERGENCY_BUTTON_CLICK -> {
                handleEmergencyButtonClick(context)
            }
            ACTION_OPEN_SETTINGS -> {
                handleOpenSettings(context)
            }
        }
    }
    
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        Log.d(TAG, "Widget enabled")
    }
    
    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        Log.d(TAG, "Widget disabled")
    }
    
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateAppWidget(context, appWidgetManager, appWidgetId)
    }
    
    private fun updateAppWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int
    ) {
        Log.d(TAG, "Updating widget $appWidgetId")
        
        val emergencyManager = EmergencyManager.getInstance(context)
        val isEmergencyActive = emergencyManager.isEmergencyActive()
        val emergencyContacts = emergencyManager.getEmergencyContacts()
        
        // Create RemoteViews object for the widget
        val views = RemoteViews(context.packageName, R.layout.widget_emergency)
        
        // Update widget status based on current state
        if (isEmergencyActive) {
            // Get current emergency status
            val status = emergencyManager.getEmergencyStatus()
            status?.let {
                views.setTextViewText(R.id.status_text, 
                    "ACTIVE: ${it.currentContact} (${it.contactIndex}/${it.totalContacts})")
            } ?: run {
                views.setTextViewText(R.id.status_text, "EMERGENCY ACTIVE")
            }
        } else {
            if (emergencyContacts.isEmpty()) {
                views.setTextViewText(R.id.status_text, "No emergency contacts")
            } else {
                views.setTextViewText(R.id.status_text, "${emergencyContacts.size} contacts ready")
            }
        }
        
        // Set up emergency button click
        val emergencyIntent = Intent(context, EmergencyWidgetProvider::class.java).apply {
            action = ACTION_EMERGENCY_BUTTON_CLICK
        }
        val emergencyPendingIntent = PendingIntent.getBroadcast(
            context, 0, emergencyIntent, 
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.emergency_button, emergencyPendingIntent)
        
        // Set up settings button click
        val settingsIntent = Intent(context, EmergencyWidgetProvider::class.java).apply {
            action = ACTION_OPEN_SETTINGS
        }
        val settingsPendingIntent = PendingIntent.getBroadcast(
            context, 1, settingsIntent, 
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.settings_button, settingsPendingIntent)
        
        // Update the widget
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }
    
    private fun handleEmergencyButtonClick(context: Context) {
        Log.i(TAG, "Emergency button clicked from widget")
        
        val emergencyManager = EmergencyManager.getInstance(context)
        
        if (emergencyManager.isEmergencyActive()) {
            // Stop emergency if already active
            emergencyManager.stopEmergency()
            Log.i(TAG, "Emergency stopped via widget")
        } else {
            // Start emergency
            val started = emergencyManager.startEmergency()
            if (started) {
                Log.i(TAG, "Emergency started via widget")
            } else {
                Log.w(TAG, "Failed to start emergency via widget")
            }
        }
        
        // Update all widgets to reflect the new state
        updateAllWidgets(context)
    }
    
    private fun handleOpenSettings(context: Context) {
        Log.i(TAG, "Settings button clicked from widget")
        
        try {
            // Open main app with settings intent
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_emergency_settings", true)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Error opening settings from widget", e)
        }
    }
    
    /**
     * Update all widgets when emergency state changes
     */
    fun updateAllWidgets(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val componentName = ComponentName(context, EmergencyWidgetProvider::class.java)
        val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
        
        Log.d(TAG, "Updating ${appWidgetIds.size} widgets")
        
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }
}