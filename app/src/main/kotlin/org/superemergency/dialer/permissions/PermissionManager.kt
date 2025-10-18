package org.superemergency.dialer.permissions

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * Permission manager for handling all emergency dialer permissions
 */
class PermissionManager private constructor(private val context: Context) {

    companion object {
        // Required permissions for emergency functionality
        private val EMERGENCY_PERMISSIONS = arrayOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        // Optional permissions
        private val OPTIONAL_PERMISSIONS = arrayOf(
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.RECORD_AUDIO
        )

        @Volatile
        private var instance: PermissionManager? = null

        fun getInstance(context: Context): PermissionManager {
            return instance ?: synchronized(this) {
                instance ?: PermissionManager(context.applicationContext).also { instance = it }
            }
        }
    }

    /**
     * Checks if all required emergency permissions are granted
     */
    fun hasEmergencyPermissions(): Boolean {
        return EMERGENCY_PERMISSIONS.all { hasPermission(it) }
    }

    /**
     * Checks if all optional permissions are granted
     */
    fun hasOptionalPermissions(): Boolean {
        return OPTIONAL_PERMISSIONS.all { hasPermission(it) }
    }

    /**
     * Gets list of required permissions that are not granted
     */
    fun getMissingEmergencyPermissions(): List<String> {
        return EMERGENCY_PERMISSIONS.filter { !hasPermission(it) }
    }

    /**
     * Gets list of optional permissions that are not granted
     */
    fun getMissingOptionalPermissions(): List<String> {
        return OPTIONAL_PERMISSIONS.filter { !hasPermission(it) }
    }

    /**
     * Gets description for a permission
     */
    fun getPermissionDescription(permission: String): String {
        return when (permission) {
            Manifest.permission.CALL_PHONE -> "Required for making emergency calls"
            Manifest.permission.READ_CONTACTS -> "Required for selecting emergency contacts"
            Manifest.permission.SEND_SMS -> "Required for emergency SMS messages"
            Manifest.permission.ACCESS_FINE_LOCATION -> "Required for sharing location during emergency"
            Manifest.permission.ACCESS_COARSE_LOCATION -> "Required for sharing location during emergency"
            Manifest.permission.READ_CALL_LOG -> "Optional: For viewing call history"
            Manifest.permission.WRITE_CALL_LOG -> "Optional: For managing call history"
            Manifest.permission.ANSWER_PHONE_CALLS -> "Optional: For answering incoming calls"
            Manifest.permission.RECEIVE_SMS -> "Optional: For receiving SMS commands"
            Manifest.permission.READ_PHONE_STATE -> "Optional: For call status monitoring"
            Manifest.permission.RECORD_AUDIO -> "Optional: For call recording"
            else -> "Unknown permission"
        }
    }

    /**
     * Check if a specific permission is granted
     */
    fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Request required emergency permissions
     */
    fun requestEmergencyPermissions(activity: Activity, requestCode: Int) {
        val missingPermissions = getMissingEmergencyPermissions()
        if (missingPermissions.isNotEmpty()) {
            ActivityCompat.requestPermissions(activity, missingPermissions.toTypedArray(), requestCode)
        }
    }

    /**
     * Request optional permissions
     */
    fun requestOptionalPermissions(activity: Activity, requestCode: Int) {
        val missingPermissions = getMissingOptionalPermissions()
        if (missingPermissions.isNotEmpty()) {
            ActivityCompat.requestPermissions(activity, missingPermissions.toTypedArray(), requestCode)
        }
    }

    /**
     * Check if the user has denied any required permissions
     */
    fun hasAnyPermissionPermanentlyDenied(activity: Activity): Boolean {
        return EMERGENCY_PERMISSIONS.any { permission ->
            !hasPermission(permission) &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
        }
    }

    /**
     * Open settings to grant permissions manually
     */
    fun openSettings(activity: Activity) {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            activity.startActivity(this)
        }
    }
}