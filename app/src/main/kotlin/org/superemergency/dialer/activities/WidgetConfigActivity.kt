package org.superemergency.dialer.activities

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import org.superemergency.dialer.emergency.EmergencyManager
import org.superemergency.dialer.widget.EmergencyWidgetProvider

/**
 * Configuration activity for the Emergency Widget
 */
class WidgetConfigActivity : SimpleActivity() {
    
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Get the widget ID from the intent
        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        
        // If they gave us an invalid widget ID, finish
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        
        setupConfigurationUI()
    }
    
    private fun setupConfigurationUI() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 50, 50, 50)
        }
        
        // Title
        val titleText = TextView(this).apply {
            text = "Emergency Widget Configuration"
            textSize = 18f
            setPadding(0, 0, 0, 30)
        }
        layout.addView(titleText)
        
        // Information text
        val infoText = TextView(this).apply {
            text = "This widget provides quick access to emergency calling functionality.\n\n" +
                    "• Tap EMERGENCY to start emergency calling sequence\n" +
                    "• Tap Settings to configure emergency contacts\n\n" +
                    "Make sure you have configured emergency contacts in the app settings."
            setPadding(0, 0, 0, 30)
        }
        layout.addView(infoText)
        
        // Check current emergency configuration
        val emergencyManager = EmergencyManager.getInstance(this)
        val emergencyContacts = emergencyManager.getEmergencyContacts()
        
        val statusText = TextView(this).apply {
            text = if (emergencyContacts.isEmpty()) {
                "⚠️ No emergency contacts configured. Please set up emergency contacts before using the widget."
            } else {
                "✅ ${emergencyContacts.size} emergency contacts configured and ready."
            }
            setPadding(0, 0, 0, 30)
        }
        layout.addView(statusText)
        
        // Configure button
        if (emergencyContacts.isEmpty()) {
            val configureButton = Button(this).apply {
                text = "Configure Emergency Contacts"
                setOnClickListener {
                    // Open emergency settings
                    val intent = Intent(this@WidgetConfigActivity, EmergencySettingsActivity::class.java)
                    startActivity(intent)
                }
            }
            layout.addView(configureButton)
        }
        
        // Add widget button
        val addButton = Button(this).apply {
            text = "Add Widget"
            setOnClickListener {
                // Inform the AppWidgetManager that the configuration is done
                val resultValue = Intent().apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                setResult(Activity.RESULT_OK, resultValue)
                
                // Update the widget
                val appWidgetManager = AppWidgetManager.getInstance(this@WidgetConfigActivity)
                val provider = EmergencyWidgetProvider()
                provider.onUpdate(this@WidgetConfigActivity, appWidgetManager, intArrayOf(appWidgetId))
                
                finish()
            }
        }
        layout.addView(addButton)
        
        // Cancel button
        val cancelButton = Button(this).apply {
            text = "Cancel"
            setOnClickListener {
                setResult(Activity.RESULT_CANCELED)
                finish()
            }
        }
        layout.addView(cancelButton)
        
        setContentView(layout)
        
        // Set the result to CANCELED in case the user backs out
        setResult(Activity.RESULT_CANCELED)
    }
}