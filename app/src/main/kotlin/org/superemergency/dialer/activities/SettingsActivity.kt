package org.superemergency.dialer.activities

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.widget.EditText
import androidx.activity.result.contract.ActivityResultContracts
import org.superemergency.dialer.emergency.EmergencyManager
import org.superemergency.dialer.security.EncryptedPreferencesHelper
import org.superemergency.dialer.security.PinInputDialog
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.fossify.commons.activities.ManageBlockedNumbersActivity
import org.fossify.commons.dialogs.ChangeDateTimeFormatDialog
import org.fossify.commons.dialogs.FeatureLockedDialog
import org.fossify.commons.dialogs.RadioGroupDialog
import org.fossify.commons.extensions.addLockedLabelIfNeeded
import org.fossify.commons.extensions.baseConfig
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getFontSizeText
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.isOrWasThankYouInstalled
import org.fossify.commons.extensions.showErrorToast
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.FONT_SIZE_EXTRA_LARGE
import org.fossify.commons.helpers.FONT_SIZE_LARGE
import org.fossify.commons.helpers.FONT_SIZE_MEDIUM
import org.fossify.commons.helpers.FONT_SIZE_SMALL
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.commons.helpers.TAB_CALL_HISTORY
import org.fossify.commons.helpers.TAB_CONTACTS
import org.fossify.commons.helpers.TAB_FAVORITES
import org.fossify.commons.helpers.TAB_LAST_USED
import org.fossify.commons.helpers.isNougatPlus
import org.fossify.commons.helpers.isQPlus
import org.superemergency.dialer.permissions.PermissionManager
import org.superemergency.dialer.dialogs.PermissionInfoDialog
import org.fossify.commons.helpers.isTiramisuPlus
import org.fossify.commons.models.RadioItem
import org.superemergency.dialer.R
import org.superemergency.dialer.BuildConfig
import org.superemergency.dialer.databinding.ActivitySettingsBinding
import org.superemergency.dialer.dialogs.ExportCallHistoryDialog
import org.superemergency.dialer.dialogs.ManageVisibleTabsDialog
import org.superemergency.dialer.extensions.canLaunchAccountsConfiguration
import org.superemergency.dialer.extensions.config
import org.superemergency.dialer.extensions.launchAccountsConfiguration
import org.superemergency.dialer.extensions.startCallIntent
import org.superemergency.dialer.helpers.RecentsHelper
import org.superemergency.dialer.models.RecentCall
import java.util.Locale
import kotlin.system.exitProcess

class SettingsActivity : SimpleActivity() {
    companion object {
        private const val CALL_HISTORY_FILE_TYPE = "application/json"
        private val IMPORT_CALL_HISTORY_FILE_TYPES = buildList {
            add("application/json")
            if (!isQPlus()) {
                // Workaround for https://github.com/FossifyOrg/Messages/issues/88
                add("application/octet-stream")
            }
        }
    }

    private val binding by viewBinding(ActivitySettingsBinding::inflate)
    private val getContent =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                toast(R.string.importing)
                importCallHistory(uri)
            }
        }

    private val saveDocument = registerForActivityResult(ActivityResultContracts.CreateDocument(CALL_HISTORY_FILE_TYPE)) { uri ->
        if (uri != null) {
            toast(R.string.exporting)
            RecentsHelper(this).getRecentCalls(queryLimit = Int.MAX_VALUE) { recents ->
                exportCallHistory(recents, uri)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        isMaterialActivity = true
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupOptionsMenu()
        refreshMenuItems()

        // Check required permissions on startup
        val permissionManager = PermissionManager.getInstance(this)
        if (!permissionManager.hasEmergencyPermissions()) {
            PermissionInfoDialog(this).show()
        }

        binding.apply {
            updateMaterialActivityViews(settingsCoordinator, settingsHolder, useTransparentNavigation = true, useTopSearchMenu = false)
            setupMaterialScrollListener(settingsNestedScrollview, settingsToolbar)

            // Set version info
            try {
                val versionName = BuildConfig.VERSION_NAME
                val versionCode = BuildConfig.VERSION_CODE
                settingsVersionInfo.text = "Version $versionName ($versionCode)"
            } catch (e: Exception) {
                settingsVersionInfo.text = "Version info unavailable"
            }
        }
    }

    override fun onResume() {
        super.onResume()
        setupToolbar(binding.settingsToolbar, NavigationIcon.Arrow)

        setupCustomizeColors()
        setupEmergencySettings()
        setupAppearance()
        setupUseEnglish()
        setupLanguage()
        setupManageBlockedNumbers()
        setupManageSpeedDial()
        setupChangeDateTimeFormat()
        setupFontSize()
        setupManageShownTabs()
        setupDefaultTab()
        setupDialPadOpen()
        setupGroupSubsequentCalls()
        setupStartNameWithSurname()
        setupFormatPhoneNumbers()
        setupDialpadVibrations()
        setupDialpadNumbers()
        setupDialpadBeeps()
        setupShowCallConfirmation()
        setupDisableProximitySensor()
        setupDisableSwipeToAnswer()
        setupAlwaysShowFullscreen()
        setupCallsExport()
        setupCallsImport()
        setupTestFunctionality()
        updateTextColors(binding.settingsHolder)

        binding.apply {
            arrayOf(
                settingsColorCustomizationSectionLabel,
                settingsGeneralSettingsLabel,
                settingsStartupLabel,
                settingsCallsLabel,
                settingsMigrationSectionLabel,
                settingsEmergencySectionLabel
            ).forEach {
                it.setTextColor(getProperPrimaryColor())
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        updateMenuItemColors(menu)
        return super.onCreateOptionsMenu(menu)
    }


    private fun setupOptionsMenu() {
        binding.settingsToolbar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.calling_accounts -> launchAccountsConfiguration()
                else -> return@setOnMenuItemClickListener false
            }
            return@setOnMenuItemClickListener true
        }
    }

    private fun refreshMenuItems() {
        binding.settingsToolbar.menu.apply {
            findItem(R.id.calling_accounts).isVisible = canLaunchAccountsConfiguration()
        }
    }

    private fun setupAppearance() {
        // Nothing to set up for appearance currently
    }

    private fun setupEmergencySettings() {
        val emergencyManager = EmergencyManager.getInstance(this)
        val permissionManager = PermissionManager.getInstance(this)

        // Emergency functionality toggle
        fun updateEmergencyEnabled(enabled: Boolean) {
            binding.settingsEmergencyEnable.isChecked = enabled
            binding.settingsEmergencyContactsHolder.isEnabled = enabled
            binding.settingsEmergencyTimeoutHolder.isEnabled = enabled
            binding.settingsEmergencyRoundRobinHolder.isEnabled = enabled
            binding.settingsEmergencyLocationHolder.isEnabled = enabled
            binding.settingsEmergencySmsHolder.isEnabled = enabled
            binding.settingsTestCallHolder.isEnabled = enabled
            binding.settingsTestMessageHolder.isEnabled = enabled
            binding.settingsEmergencyHelpHolder.isEnabled = enabled

            binding.settingsEmergencyContactsHolder.alpha = if (enabled) 1.0f else 0.5f
            binding.settingsEmergencyTimeoutHolder.alpha = if (enabled) 1.0f else 0.5f
            binding.settingsEmergencyRoundRobinHolder.alpha = if (enabled) 1.0f else 0.5f
            binding.settingsEmergencyLocationHolder.alpha = if (enabled) 1.0f else 0.5f
            binding.settingsEmergencySmsHolder.alpha = if (enabled) 1.0f else 0.5f
            binding.settingsTestCallHolder.alpha = if (enabled) 1.0f else 0.5f
            binding.settingsTestMessageHolder.alpha = if (enabled) 1.0f else 0.5f
            binding.settingsEmergencyHelpHolder.alpha = if (enabled) 1.0f else 0.5f
        }

        updateEmergencyEnabled(emergencyManager.isEmergencyFunctionalityEnabled())

        binding.settingsEmergencyEnable.setOnClickListener {
            if (!binding.settingsEmergencyEnable.isChecked && emergencyManager.isEmergencyActive()) {
                AlertDialog.Builder(this)
                    .setTitle("Stop Active Emergency")
                    .setMessage("There is currently an active emergency. Disabling emergency functionality will cancel it. Are you sure?")
                    .setPositiveButton("Disable") { _, _ ->
                        emergencyManager.setEmergencyFunctionalityEnabled(false)
                        updateEmergencyEnabled(false)
                    }
                    .setNegativeButton("Cancel") { _, _ ->
                        binding.settingsEmergencyEnable.isChecked = true
                        updateEmergencyEnabled(true)
                    }
                    .show()
            } else {
                emergencyManager.setEmergencyFunctionalityEnabled(binding.settingsEmergencyEnable.isChecked)
                updateEmergencyEnabled(binding.settingsEmergencyEnable.isChecked)
            }
        }

        // Required permissions
        binding.settingsPermissionsHolder.setOnClickListener {
            PermissionInfoDialog(this).show()
        }

        // Only enable emergency settings if required permissions granted
        fun updateEmergencySettingsEnabled() {
            val hasPermissions = permissionManager.hasEmergencyPermissions()
            binding.settingsEmergencyContactsHolder.isEnabled = hasPermissions
            binding.settingsEmergencyTimeoutHolder.isEnabled = hasPermissions 
            binding.settingsEmergencyRoundRobinHolder.isEnabled = hasPermissions
            binding.settingsEmergencyLocationHolder.isEnabled = hasPermissions
            binding.settingsEmergencyLocationHolder.alpha = if (hasPermissions) 1.0f else 0.5f
            binding.settingsEmergencySmsHolder.isEnabled = hasPermissions
            binding.settingsEmergencySmsHolder.alpha = if (hasPermissions) 1.0f else 0.5f
            binding.settingsTestCallHolder.isEnabled = hasPermissions
            binding.settingsTestMessageHolder.isEnabled = hasPermissions
            binding.settingsEmergencyHelpHolder.isEnabled = hasPermissions
        }
        updateEmergencySettingsEnabled()
        
        // Emergency contacts
        binding.settingsEmergencyContactsHolder.setOnClickListener {
            editEmergencyContacts()
        }
        updateEmergencyContactsDisplay()
        
        // Emergency timeout
        binding.settingsEmergencyTimeoutHolder.setOnClickListener {
            editEmergencyTimeout()
        }
        binding.settingsEmergencyTimeout.text = "${emergencyManager.getEmergencyTimeout()} seconds"
        
        // Round-robin calling
        binding.settingsEmergencyRoundRobinHolder.setOnClickListener {
            binding.settingsEmergencyRoundRobin.toggle()
            emergencyManager.setRoundRobinEnabled(binding.settingsEmergencyRoundRobin.isChecked)
        }
        binding.settingsEmergencyRoundRobin.isChecked = emergencyManager.isRoundRobinEnabled()
        
        // Location sharing (dropdown)
        binding.settingsEmergencyLocationHolder.setOnClickListener {
            showLocationSharingDialog()
        }
        updateLocationSharingDisplay()
        
        // SMS commands
        binding.settingsEmergencySmsHolder.setOnClickListener {
            binding.settingsEmergencySms.toggle()
            emergencyManager.setSmsCommandsEnabled(binding.settingsEmergencySms.isChecked)
        }
        binding.settingsEmergencySms.isChecked = emergencyManager.isSmsCommandsEnabled()
        
        // Help
        binding.settingsEmergencyHelpHolder.setOnClickListener {
            showEmergencyHelpDialog()
        }
    }
    
    private fun updateEmergencyContactsDisplay() {
        val emergencyManager = EmergencyManager.getInstance(this)
        val contacts = emergencyManager.getEmergencyContacts()
        binding.settingsEmergencyContacts.text = when {
            contacts.isEmpty() -> getString(R.string.emergency_no_contacts)
            contacts.size == 1 -> {
                val name = getContactName(contacts[0])
                if (name == contacts[0]) contacts[0] else "$name (${contacts[0]})"
            }
            else -> {
                val firstContactName = getContactName(contacts[0])
                "$firstContactName + ${contacts.size - 1} more"
            }
        }
    }
    
    private val pickContactsLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result -> 
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val data = result.data
            val emergencyManager = EmergencyManager.getInstance(this)
            val currentContacts = emergencyManager.getEmergencyContacts().toMutableList()
            
            // Validate max 4 contacts
            if (currentContacts.size >= 4) {
                toast(getString(R.string.emergency_contacts_max_reached))
                return@registerForActivityResult
            }
            
            val contact = data?.data?.let { uri ->
                contentResolver.query(uri, 
                    arrayOf(
                        android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER,
                        android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
                    ), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val phoneNumber = cursor.getString(cursor.getColumnIndexOrThrow(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER))
                        val displayName = cursor.getString(cursor.getColumnIndexOrThrow(android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)) ?: ""
                        phoneNumber
                    } else null
                }
            }
            
            if (contact != null) {
                if (currentContacts.contains(contact)) {
                    toast("Contact already added to emergency contacts")
                    return@registerForActivityResult
                }
                currentContacts.add(contact)
                emergencyManager.setEmergencyContacts(currentContacts)
                updateEmergencyContactsDisplay()
                toast("Added emergency contact: $contact")
                
                // If first contact, suggest testing
                if (currentContacts.size == 1) {
                    AlertDialog.Builder(this)
                        .setTitle("Test Emergency Contact?")
                        .setMessage("Would you like to test calling or messaging this emergency contact?")
                        .setPositiveButton("Test Call") { _, _ -> testEmergencyCall() }
                        .setNeutralButton("Test Message") { _, _ -> testEmergencyMessage() }
                        .setNegativeButton("Later", null)
                        .show()
                }
            }
        }
    }

    private fun editEmergencyContacts() {
        val permissionManager = PermissionManager.getInstance(this)
        if (!permissionManager.hasPermission(android.Manifest.permission.READ_CONTACTS)) {
            PermissionInfoDialog(this).show()
            return
        }

        val emergencyManager = EmergencyManager.getInstance(this)
        val contacts = emergencyManager.getEmergencyContacts().toMutableList()

        // Build contact list with names and remove buttons
        val dialogView = layoutInflater.inflate(android.R.layout.simple_list_item_1, null)
        val messageBuilder = StringBuilder()
        
        if (contacts.isEmpty()) {
            messageBuilder.append("No emergency contacts configured yet.\n\n")
            messageBuilder.append("Emergency contacts will be called in sequence.\n")
            messageBuilder.append("Maximum: 4 contacts")
        } else {
            messageBuilder.append("Emergency Contacts (called in order):\n\n")
            contacts.forEachIndexed { index, phoneNumber ->
                val contactName = getContactName(phoneNumber)
                messageBuilder.append("${index + 1}. $contactName\n   $phoneNumber\n\n")
            }
            messageBuilder.append("Maximum: 4 contacts")
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Emergency Contacts")
            .setMessage(messageBuilder.toString())
            .setPositiveButton(if (contacts.size >= 4) null else "Add from Contacts") { _, _ ->
                val intent = Intent(Intent.ACTION_PICK, android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                pickContactsLauncher.launch(intent)
            }
            .setNeutralButton(if (contacts.size >= 4) null else "Enter Manually") { _, _ ->
                showManualContactEntry()
            }
            .setNegativeButton("Done", null)
            .create()

        // Add individual remove buttons
        if (contacts.isNotEmpty()) {
            dialog.setButton(AlertDialog.BUTTON_NEUTRAL, "Remove Contact") { _, _ ->
                showRemoveContactDialog(contacts)
            }
        }
        
        dialog.show()
    }
    
    private fun showManualContactEntry() {
        val emergencyManager = EmergencyManager.getInstance(this)
        val currentContacts = emergencyManager.getEmergencyContacts().toMutableList()
        
        if (currentContacts.size >= 4) {
            toast(getString(R.string.emergency_contacts_max_reached))
            return
        }
        
        val input = EditText(this).apply {
            hint = "Phone number (e.g., +1234567890)"
            inputType = android.text.InputType.TYPE_CLASS_PHONE
        }
        
        AlertDialog.Builder(this)
            .setTitle("Add Emergency Contact")
            .setMessage("Enter phone number:")
            .setView(input)
            .setPositiveButton("Add") { _, _ ->
                val phoneNumber = input.text.toString().trim()
                if (phoneNumber.isNotEmpty()) {
                    currentContacts.add(phoneNumber)
                    emergencyManager.setEmergencyContacts(currentContacts)
                    updateEmergencyContactsDisplay()
                    toast("Emergency contact added")
                } else {
                    toast("Please enter a valid phone number")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun showRemoveContactDialog(contacts: MutableList<String>) {
        val emergencyManager = EmergencyManager.getInstance(this)
        
        val items = ArrayList<RadioItem>().apply {
            contacts.forEachIndexed { index, phoneNumber ->
                val contactName = getContactName(phoneNumber)
                add(RadioItem(index, "$contactName - $phoneNumber"))
            }
        }
        
        RadioGroupDialog(this, items, 0) { selectedIndex ->
            val contactToRemove = contacts[selectedIndex as Int]
            AlertDialog.Builder(this)
                .setTitle("Remove Contact")
                .setMessage("Remove this emergency contact?\n\n${getContactName(contactToRemove)}\n$contactToRemove")
                .setPositiveButton("Remove") { _, _ ->
                    contacts.removeAt(selectedIndex)
                    emergencyManager.setEmergencyContacts(contacts)
                    updateEmergencyContactsDisplay()
                    toast("Emergency contact removed")
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }
    
    private fun getContactName(phoneNumber: String): String {
        try {
            val uri = android.net.Uri.withAppendedPath(
                android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                android.net.Uri.encode(phoneNumber)
            )
            val cursor = contentResolver.query(
                uri,
                arrayOf(android.provider.ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )
            cursor?.use {
                if (it.moveToFirst()) {
                    return it.getString(0) ?: phoneNumber
                }
            }
        } catch (e: Exception) {
            // If lookup fails, return phone number
        }
        return phoneNumber
    }
    
    private fun editEmergencyTimeout() {
        val emergencyManager = EmergencyManager.getInstance(this)
        val currentTimeout = emergencyManager.getEmergencyTimeout()
        
        // Timeout options: 5, 10, 15, 20, 25, 30, 35 seconds
        val timeoutOptions = listOf(5, 10, 15, 20, 25, 30, 35)
        val currentIndex = timeoutOptions.indexOf(currentTimeout).takeIf { it >= 0 } ?: 2 // Default to 15
        
        val items = ArrayList<RadioItem>().apply {
            timeoutOptions.forEachIndexed { index, timeout ->
                add(RadioItem(index, "$timeout seconds"))
            }
        }
        
        RadioGroupDialog(this, items, currentIndex) { selectedIndex ->
            val selectedTimeout = timeoutOptions[selectedIndex as Int]
            emergencyManager.setEmergencyTimeout(selectedTimeout)
            binding.settingsEmergencyTimeout.text = "$selectedTimeout seconds"
        }
    }

    private fun showLocationSharingDialog() {
        val emergencyManager = EmergencyManager.getInstance(this)
        val currentMode = emergencyManager.getLocationSharingMode()
        
        val items = arrayListOf(
            RadioItem(0, getString(R.string.emergency_location_off)),
            RadioItem(1, getString(R.string.emergency_location_sms)),
            RadioItem(2, getString(R.string.emergency_location_whatsapp))
        )
        
        val selected = when (currentMode) {
            EmergencyManager.LOCATION_MODE_OFF -> 0
            EmergencyManager.LOCATION_MODE_SMS -> 1
            EmergencyManager.LOCATION_MODE_WHATSAPP -> 2
            else -> 0
        }
        
        RadioGroupDialog(this, items, selected) { selectedIndex ->
            val mode = when (selectedIndex as Int) {
                0 -> EmergencyManager.LOCATION_MODE_OFF
                1 -> EmergencyManager.LOCATION_MODE_SMS
                2 -> EmergencyManager.LOCATION_MODE_WHATSAPP
                else -> EmergencyManager.LOCATION_MODE_OFF
            }
            emergencyManager.setLocationSharingMode(mode)
            updateLocationSharingDisplay()
        }
    }
    
    private fun updateLocationSharingDisplay() {
        val emergencyManager = EmergencyManager.getInstance(this)
        val mode = emergencyManager.getLocationSharingMode()
        binding.settingsEmergencyLocation.text = when (mode) {
            EmergencyManager.LOCATION_MODE_OFF -> getString(R.string.emergency_location_off)
            EmergencyManager.LOCATION_MODE_SMS -> getString(R.string.emergency_location_sms)
            EmergencyManager.LOCATION_MODE_WHATSAPP -> getString(R.string.emergency_location_whatsapp)
            else -> getString(R.string.emergency_location_off)
        }
    }
    
    private fun showEmergencyHelpDialog() {
        val helpText = """
            <h2>Emergency Features Help</h2>
            
            <h3>Enable Emergency Features</h3>
            <p>Main toggle to enable/disable all emergency functionality.</p>
            
            <h3>Emergency Contacts</h3>
            <p>Add up to 4 emergency contacts. They will be called in order during an emergency.</p>
            
            <h3>Emergency Button Timeout</h3>
            <p>How long to wait for each contact to answer before moving to the next (5-35 seconds).</p>
            
            <h3>Round-robin Calling</h3>
            <p>When enabled, if the current contact doesn't answer within the timeout, the system will automatically call the next contact in the list.</p>
            
            <h3>Send Location</h3>
            <p>Choose how to share your location during emergencies:</p>
            <ul>
                <li><b>Off:</b> Don't send location</li>
                <li><b>SMS:</b> Send location via text message</li>
                <li><b>WhatsApp:</b> Send location via WhatsApp</li>
            </ul>
            
            <h3>SMS Commands</h3>
            <p>Allow authorized contacts to send remote commands via SMS (volume, ring, call back).</p>
            
            <h3>Test Emergency Call</h3>
            <p>Test calling an emergency contact to verify the feature works correctly.</p>
            
            <h3>Test Emergency Message</h3>
            <p>Test sending a message with your real location to verify messaging works.</p>
            
            <h3>How to Use</h3>
            <ol>
                <li>Enable emergency features</li>
                <li>Add your emergency contacts</li>
                <li>Configure timeout and round-robin settings</li>
                <li>Test the functionality</li>
                <li>Press the emergency button during calls or use the home screen widget</li>
            </ol>
        """.trimIndent()
        
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.emergency_help))
            .setMessage(android.text.Html.fromHtml(helpText, android.text.Html.FROM_HTML_MODE_LEGACY))
            .setPositiveButton("OK", null)
            .show()
    }

    private fun setupCustomizeColors() {
        binding.settingsColorCustomizationHolder.setOnClickListener {
            startCustomizationActivity()
        }
    }

    private fun setupUseEnglish() {
        binding.apply {
            settingsUseEnglishHolder.beVisibleIf((config.wasUseEnglishToggled || Locale.getDefault().language != "en") && !isTiramisuPlus())
            settingsUseEnglish.isChecked = config.useEnglish
            settingsUseEnglishHolder.setOnClickListener {
                settingsUseEnglish.toggle()
                config.useEnglish = settingsUseEnglish.isChecked
                exitProcess(0)
            }
        }
    }

    private fun setupLanguage() {
        binding.apply {
            settingsLanguage.text = Locale.getDefault().displayLanguage
            settingsLanguageHolder.beVisibleIf(isTiramisuPlus())
            settingsLanguageHolder.setOnClickListener {
                launchChangeAppLanguageIntent()
            }
        }
    }

    private fun setupManageBlockedNumbers() {
        binding.apply {
            settingsManageBlockedNumbersLabel.text = addLockedLabelIfNeeded(R.string.manage_blocked_numbers)
            settingsManageBlockedNumbersHolder.beVisibleIf(isNougatPlus())
            settingsManageBlockedNumbersHolder.setOnClickListener {
                if (isOrWasThankYouInstalled()) {
                    Intent(this@SettingsActivity, ManageBlockedNumbersActivity::class.java).apply {
                        startActivity(this)
                    }
                } else {
                    FeatureLockedDialog(this@SettingsActivity) { }
                }
            }
        }
    }

    private fun setupManageSpeedDial() {
        binding.settingsManageSpeedDialHolder.setOnClickListener {
            Intent(this, ManageSpeedDialActivity::class.java).apply {
                startActivity(this)
            }
        }
    }

    private fun setupChangeDateTimeFormat() {
        binding.settingsChangeDateTimeFormatHolder.setOnClickListener {
            ChangeDateTimeFormatDialog(this) {}
        }
    }

    private fun setupFontSize() {
        binding.settingsFontSize.text = getFontSizeText()
        binding.settingsFontSizeHolder.setOnClickListener {
            val items = arrayListOf(
                RadioItem(FONT_SIZE_SMALL, getString(R.string.small)),
                RadioItem(FONT_SIZE_MEDIUM, getString(R.string.medium)),
                RadioItem(FONT_SIZE_LARGE, getString(R.string.large)),
                RadioItem(FONT_SIZE_EXTRA_LARGE, getString(R.string.extra_large))
            )

            RadioGroupDialog(this@SettingsActivity, items, config.fontSize) {
                config.fontSize = it as Int
                binding.settingsFontSize.text = getFontSizeText()
            }
        }
    }

    private fun setupManageShownTabs() {
        binding.settingsManageTabsHolder.setOnClickListener {
            ManageVisibleTabsDialog(this)
        }
    }

    private fun setupDefaultTab() {
        binding.settingsDefaultTab.text = getDefaultTabText()
        binding.settingsDefaultTabHolder.setOnClickListener {
            val items = arrayListOf(
                RadioItem(TAB_CONTACTS, getString(R.string.contacts_tab)),
                RadioItem(TAB_FAVORITES, getString(R.string.favorites_tab)),
                RadioItem(TAB_CALL_HISTORY, getString(R.string.call_history_tab)),
                RadioItem(TAB_LAST_USED, getString(R.string.last_used_tab))
            )

            RadioGroupDialog(this@SettingsActivity, items, config.defaultTab) {
                config.defaultTab = it as Int
                binding.settingsDefaultTab.text = getDefaultTabText()
            }
        }
    }

    private fun getDefaultTabText() = getString(
        when (baseConfig.defaultTab) {
            TAB_CONTACTS -> R.string.contacts_tab
            TAB_FAVORITES -> R.string.favorites_tab
            TAB_CALL_HISTORY -> R.string.call_history_tab
            else -> R.string.last_used_tab
        }
    )

    private fun setupDialPadOpen() {
        binding.apply {
            settingsOpenDialpadAtLaunch.isChecked = config.openDialPadAtLaunch
            settingsOpenDialpadAtLaunchHolder.setOnClickListener {
                settingsOpenDialpadAtLaunch.toggle()
                config.openDialPadAtLaunch = settingsOpenDialpadAtLaunch.isChecked
            }
        }
    }

    private fun setupGroupSubsequentCalls() {
        binding.apply {
            settingsGroupSubsequentCalls.isChecked = config.groupSubsequentCalls
            settingsGroupSubsequentCallsHolder.setOnClickListener {
                settingsGroupSubsequentCalls.toggle()
                config.groupSubsequentCalls = settingsGroupSubsequentCalls.isChecked
            }
        }
    }

    private fun setupStartNameWithSurname() {
        binding.apply {
            settingsStartNameWithSurname.isChecked = config.startNameWithSurname
            settingsStartNameWithSurnameHolder.setOnClickListener {
                settingsStartNameWithSurname.toggle()
                config.startNameWithSurname = settingsStartNameWithSurname.isChecked
            }
        }
    }

    private fun setupFormatPhoneNumbers() {
        binding.settingsFormatPhoneNumbers.isChecked = config.formatPhoneNumbers
        binding.settingsFormatPhoneNumbersHolder.setOnClickListener {
            binding.settingsFormatPhoneNumbers.toggle()
            config.formatPhoneNumbers = binding.settingsFormatPhoneNumbers.isChecked
        }
    }

    private fun setupDialpadVibrations() {
        binding.apply {
            settingsDialpadVibration.isChecked = config.dialpadVibration
            settingsDialpadVibrationHolder.setOnClickListener {
                settingsDialpadVibration.toggle()
                config.dialpadVibration = settingsDialpadVibration.isChecked
            }
        }
    }

    private fun setupDialpadNumbers() {
        binding.apply {
            settingsHideDialpadNumbers.isChecked = config.hideDialpadNumbers
            settingsHideDialpadNumbersHolder.setOnClickListener {
                settingsHideDialpadNumbers.toggle()
                config.hideDialpadNumbers = settingsHideDialpadNumbers.isChecked
            }
        }
    }

    private fun setupDialpadBeeps() {
        binding.apply {
            settingsDialpadBeeps.isChecked = config.dialpadBeeps
            settingsDialpadBeepsHolder.setOnClickListener {
                settingsDialpadBeeps.toggle()
                config.dialpadBeeps = settingsDialpadBeeps.isChecked
            }
        }
    }

    private fun setupShowCallConfirmation() {
        binding.apply {
            settingsShowCallConfirmation.isChecked = config.showCallConfirmation
            settingsShowCallConfirmationHolder.setOnClickListener {
                settingsShowCallConfirmation.toggle()
                config.showCallConfirmation = settingsShowCallConfirmation.isChecked
            }
        }
    }

    private fun setupDisableProximitySensor() {
        binding.apply {
            settingsDisableProximitySensor.isChecked = config.disableProximitySensor
            settingsDisableProximitySensorHolder.setOnClickListener {
                settingsDisableProximitySensor.toggle()
                config.disableProximitySensor = settingsDisableProximitySensor.isChecked
            }
        }
    }

    private fun setupDisableSwipeToAnswer() {
        binding.apply {
            settingsDisableSwipeToAnswer.isChecked = config.disableSwipeToAnswer
            settingsDisableSwipeToAnswerHolder.setOnClickListener {
                settingsDisableSwipeToAnswer.toggle()
                config.disableSwipeToAnswer = settingsDisableSwipeToAnswer.isChecked
            }
        }
    }

    private fun setupAlwaysShowFullscreen() {
        binding.apply {
            settingsAlwaysShowFullscreen.isChecked = config.alwaysShowFullscreen
            settingsAlwaysShowFullscreenHolder.setOnClickListener {
                settingsAlwaysShowFullscreen.toggle()
                config.alwaysShowFullscreen = settingsAlwaysShowFullscreen.isChecked
            }
        }
    }

    private fun setupCallsExport() {
        binding.settingsExportCallsHolder.setOnClickListener {
            ExportCallHistoryDialog(this) { filename ->
                saveDocument.launch("$filename.json")
            }
        }
    }

    private fun setupCallsImport() {
        binding.settingsImportCallsHolder.setOnClickListener {
            getContent.launch(IMPORT_CALL_HISTORY_FILE_TYPES.toTypedArray())
        }
    }

    private fun importCallHistory(uri: Uri) {
        try {
            val jsonString = contentResolver.openInputStream(uri)!!.use { inputStream ->
                inputStream.bufferedReader().readText()
            }

            val objects = Json.decodeFromString<List<RecentCall>>(jsonString)

            if (objects.isEmpty()) {
                toast(R.string.no_entries_for_importing)
                return
            }

            RecentsHelper(this).restoreRecentCalls(this, objects) {
                toast(R.string.importing_successful)
            }
        } catch (_: SerializationException) {
            toast(R.string.invalid_file_format)
        } catch (_: IllegalArgumentException) {
            toast(R.string.invalid_file_format)
        } catch (e: Exception) {
            showErrorToast(e)
        }
    }

    private fun exportCallHistory(recents: List<RecentCall>, uri: Uri) {
        if (recents.isEmpty()) {
            toast(R.string.no_entries_for_exporting)
        } else {
            try {
                val outputStream = contentResolver.openOutputStream(uri)!!

                val jsonString = Json.encodeToString(recents)
                outputStream.use {
                    it.write(jsonString.toByteArray())
                }
                toast(R.string.exporting_successful)
            } catch (e: Exception) {
                showErrorToast(e)
            }
        }
    }

    private fun setupTestFunctionality() {
        // Test emergency call
        binding.settingsTestCallHolder.setOnClickListener {
            testEmergencyCall()
        }

        // Test emergency message
        binding.settingsTestMessageHolder.setOnClickListener {
            testEmergencyMessage()
        }
    }

    /**
     * Test emergency call functionality (for testing purposes)
     */
    private fun testEmergencyCall() {
        val emergencyManager = EmergencyManager.getInstance(this)
        val contacts = emergencyManager.getEmergencyContacts()

        if (contacts.isEmpty()) {
            toast("No emergency contacts configured")
            return
        }

        // Use first contact (or round-robin logic if enabled)
        val testContact = contacts[0]

        AlertDialog.Builder(this)
            .setTitle("Test Emergency Call")
            .setMessage("This will test call the first emergency contact:\n$testContact")
            .setPositiveButton("Test Call") { _, _ ->
                try {
                    // Use our DialerActivity
                    val callIntent = Intent(Intent.ACTION_CALL).apply {
                        data = Uri.parse("tel:$testContact")
                        setClass(this@SettingsActivity, DialerActivity::class.java)
                    }
                    startActivity(callIntent)
                } catch (e: Exception) {
                    showErrorToast(e)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /**
     * Test SMS functionality (for testing purposes)
     */
    private fun testEmergencyMessage() {
        val permissionManager = PermissionManager.getInstance(this)
        if (!permissionManager.hasPermission(android.Manifest.permission.SEND_SMS)) {
            PermissionInfoDialog(this).show()
            return
        }

        if (!permissionManager.hasPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)) {
            toast("Location permission required for location sharing")
            PermissionInfoDialog(this).show()
            return
        }

        val emergencyManager = EmergencyManager.getInstance(this)
        val contacts = emergencyManager.getEmergencyContacts()

        if (contacts.isEmpty()) {
            toast("No emergency contacts configured")
            return
        }

        // Use first contact (or round-robin logic if enabled)
        val testContact = contacts[0]

        AlertDialog.Builder(this)
            .setTitle("Test Emergency SMS")
            .setMessage("This will send a test SMS with location to the first emergency contact:\n$testContact")
            .setPositiveButton("Send Test SMS") { _, _ ->
                try {
                    toast("Acquiring location and sending SMS...")

                    // Start location service to get location and send SMS
                    org.superemergency.dialer.services.LocationService.startLocationSharing(this)

                    // Also send immediate test message
                    val smsManager = android.telephony.SmsManager.getDefault()
                    val testMessage = "EMERGENCY TEST: This is a test of the emergency SMS system. Location sharing in progress..."
                    smsManager.sendTextMessage(testContact, null, testMessage, null, null)

                    toast("Test SMS sent! Location will be sent when acquired.")
                } catch (e: Exception) {
                    showErrorToast(e)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
