package org.superemergency.dialer.dialogs

import android.app.Activity
import android.app.AlertDialog
import android.text.SpannableStringBuilder
import android.text.style.StyleSpan
import android.graphics.Typeface
import android.text.Spannable
import android.content.pm.PackageManager
import org.superemergency.dialer.permissions.PermissionManager
import org.fossify.commons.extensions.showErrorToast

/**
 * Dialog for showing permission information and status
 */
class PermissionInfoDialog(private val activity: Activity) {

    private val permissionManager = PermissionManager.getInstance(activity)

    /**
     * Shows permission information dialog
     */
    fun show() {
        val missingEmergencyPermissions = permissionManager.getMissingEmergencyPermissions()
        val missingOptionalPermissions = permissionManager.getMissingOptionalPermissions()

        val message = SpannableStringBuilder().apply {
            if (missingEmergencyPermissions.isEmpty() && missingOptionalPermissions.isEmpty()) {
                appendBold("All permissions are granted\n\n")
                append("The app has all required and optional permissions to function properly.")
                return@apply
            }

            if (missingEmergencyPermissions.isNotEmpty()) {
                appendBold("Missing Required Permissions:\n")
                missingEmergencyPermissions.forEach { permission ->
                    append("• ${permissionManager.getPermissionDescription(permission)}\n")
                }
                append("\n")
            }

            if (missingOptionalPermissions.isNotEmpty()) {
                appendBold("Missing Optional Permissions:\n")
                missingOptionalPermissions.forEach { permission ->
                    append("• ${permissionManager.getPermissionDescription(permission)}\n")
                }
                append("\n")
            }

            if (permissionManager.hasAnyPermissionPermanentlyDenied(activity)) {
                appendBold("Some permissions were permanently denied.\n")
                append("Please grant them in Settings to enable all features.")
            }
        }

        AlertDialog.Builder(activity).apply {
            setTitle("Permissions")
            setMessage(message)
            setPositiveButton("Grant Required") { dialog, _ ->
                try {
                    if (permissionManager.hasAnyPermissionPermanentlyDenied(activity)) {
                        permissionManager.openSettings(activity)
                    } else {
                        permissionManager.requestEmergencyPermissions(activity, REQUEST_EMERGENCY_PERMISSIONS)
                    }
                } catch (e: Exception) {
                    activity.showErrorToast(e)
                }
                dialog.dismiss()
            }
            if (missingOptionalPermissions.isNotEmpty()) {
                setNeutralButton("Grant Optional") { dialog, _ ->
                    try {
                        permissionManager.requestOptionalPermissions(activity, REQUEST_OPTIONAL_PERMISSIONS)
                    } catch (e: Exception) {
                        activity.showErrorToast(e)
                    }
                    dialog.dismiss()
                }
            }
            setNegativeButton("Close", null)
        }.create().apply {
            setOnShowListener {
                getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = missingEmergencyPermissions.isNotEmpty()
            }
            show()
        }
    }

    private fun SpannableStringBuilder.appendBold(text: String) {
        val start = length
        append(text)
        setSpan(StyleSpan(Typeface.BOLD), start, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    companion object {
        const val REQUEST_EMERGENCY_PERMISSIONS = 100
        const val REQUEST_OPTIONAL_PERMISSIONS = 101
    }
}