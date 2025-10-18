package org.superemergency.dialer.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Helper class for storing sensitive data using Android Keystore encryption
 */
class EncryptedPreferencesHelper private constructor(
    private val context: Context
) {
    companion object {
        private const val TAG = "EncryptedPrefsHelper"
        private const val SHARED_PREFS_NAME = "emergency_secure_prefs"
        private const val KEY_ALIAS = "emergency_encryption_key"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_LENGTH = 16
        
        // Preference keys
        private const val PREF_PIN_HASH = "pin_hash_encrypted"
        private const val PREF_PIN_SALT = "pin_salt_encrypted"
        private const val PREF_EMERGENCY_CONTACTS = "emergency_contacts_encrypted"
        private const val PREF_PIN_SETUP_COMPLETE = "pin_setup_complete"
        private const val PREF_PIN_ATTEMPTS = "pin_attempts"
        private const val PREF_LAST_PIN_ATTEMPT = "last_pin_attempt"
        
        @Volatile
        private var INSTANCE: EncryptedPreferencesHelper? = null
        
        fun getInstance(context: Context): EncryptedPreferencesHelper {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: EncryptedPreferencesHelper(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
    
    private val sharedPrefs: SharedPreferences = context.getSharedPreferences(SHARED_PREFS_NAME, Context.MODE_PRIVATE)
    private val keyStore: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    
    init {
        generateOrGetEncryptionKey()
    }
    
    /**
     * Generate or retrieve the encryption key from Android Keystore
     */
    private fun generateOrGetEncryptionKey(): SecretKey {
        return if (keyStore.containsAlias(KEY_ALIAS)) {
            // Key already exists
            (keyStore.getEntry(KEY_ALIAS, null) as KeyStore.SecretKeyEntry).secretKey
        } else {
            // Generate new key
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val keyGenParameterSpec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
            
            keyGenerator.init(keyGenParameterSpec)
            keyGenerator.generateKey()
        }
    }
    
    /**
     * Encrypt a string value
     */
    private fun encrypt(plainText: String): String? {
        try {
            val secretKey = generateOrGetEncryptionKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            
            val iv = cipher.iv
            val encryptedBytes = cipher.doFinal(plainText.toByteArray())
            
            // Combine IV and encrypted data
            val combined = ByteArray(GCM_IV_LENGTH + encryptedBytes.size)
            System.arraycopy(iv, 0, combined, 0, GCM_IV_LENGTH)
            System.arraycopy(encryptedBytes, 0, combined, GCM_IV_LENGTH, encryptedBytes.size)
            
            return Base64.encodeToString(combined, Base64.DEFAULT)
        } catch (e: Exception) {
            Log.e(TAG, "Error encrypting data", e)
            return null
        }
    }
    
    /**
     * Decrypt a string value
     */
    private fun decrypt(encryptedText: String): String? {
        try {
            val secretKey = generateOrGetEncryptionKey()
            val decodedBytes = Base64.decode(encryptedText, Base64.DEFAULT)
            
            // Extract IV and encrypted data
            val iv = ByteArray(GCM_IV_LENGTH)
            val encryptedData = ByteArray(decodedBytes.size - GCM_IV_LENGTH)
            System.arraycopy(decodedBytes, 0, iv, 0, GCM_IV_LENGTH)
            System.arraycopy(decodedBytes, GCM_IV_LENGTH, encryptedData, 0, encryptedData.size)
            
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_LENGTH * 8, iv)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
            
            val decryptedBytes = cipher.doFinal(encryptedData)
            return String(decryptedBytes)
        } catch (e: Exception) {
            Log.e(TAG, "Error decrypting data", e)
            return null
        }
    }
    
    /**
     * Store PIN hash with salt securely
     */
    fun storePinHash(pinHash: String, salt: String): Boolean {
        return try {
            val encryptedHash = encrypt(pinHash)
            val encryptedSalt = encrypt(salt)
            
            if (encryptedHash != null && encryptedSalt != null) {
                sharedPrefs.edit()
                    .putString(PREF_PIN_HASH, encryptedHash)
                    .putString(PREF_PIN_SALT, encryptedSalt)
                    .putBoolean(PREF_PIN_SETUP_COMPLETE, true)
                    .apply()
                Log.i(TAG, "PIN hash stored successfully")
                true
            } else {
                Log.e(TAG, "Failed to encrypt PIN data")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error storing PIN hash", e)
            false
        }
    }
    
    /**
     * Retrieve PIN hash and salt
     */
    fun getPinHashAndSalt(): Pair<String?, String?> {
        return try {
            val encryptedHash = sharedPrefs.getString(PREF_PIN_HASH, null)
            val encryptedSalt = sharedPrefs.getString(PREF_PIN_SALT, null)
            
            val hash = encryptedHash?.let { decrypt(it) }
            val salt = encryptedSalt?.let { decrypt(it) }
            
            Pair(hash, salt)
        } catch (e: Exception) {
            Log.e(TAG, "Error retrieving PIN data", e)
            Pair(null, null)
        }
    }
    
    /**
     * Store emergency contacts securely
     */
    fun storeEmergencyContacts(contacts: List<String>): Boolean {
        return try {
            val contactsJson = contacts.joinToString(",")
            val encryptedContacts = encrypt(contactsJson)
            
            if (encryptedContacts != null) {
                sharedPrefs.edit()
                    .putString(PREF_EMERGENCY_CONTACTS, encryptedContacts)
                    .apply()
                Log.i(TAG, "Emergency contacts stored successfully")
                true
            } else {
                Log.e(TAG, "Failed to encrypt emergency contacts")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error storing emergency contacts", e)
            false
        }
    }
    
    /**
     * Retrieve emergency contacts
     */
    fun getEmergencyContacts(): List<String> {
        return try {
            val encryptedContacts = sharedPrefs.getString(PREF_EMERGENCY_CONTACTS, null)
            val decryptedContacts = encryptedContacts?.let { decrypt(it) }
            
            if (decryptedContacts != null && decryptedContacts.isNotEmpty()) {
                decryptedContacts.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error retrieving emergency contacts", e)
            emptyList()
        }
    }
    
    /**
     * Check if PIN setup is complete
     */
    fun isPinSetupComplete(): Boolean {
        return sharedPrefs.getBoolean(PREF_PIN_SETUP_COMPLETE, false)
    }
    
    /**
     * Record a PIN attempt
     */
    fun recordPinAttempt(successful: Boolean) {
        val attempts = sharedPrefs.getInt(PREF_PIN_ATTEMPTS, 0)
        val newAttempts = if (successful) 0 else attempts + 1
        
        sharedPrefs.edit()
            .putInt(PREF_PIN_ATTEMPTS, newAttempts)
            .putLong(PREF_LAST_PIN_ATTEMPT, System.currentTimeMillis())
            .apply()
        
        Log.d(TAG, "PIN attempt recorded: successful=$successful, total_failed=$newAttempts")
    }
    
    /**
     * Get failed PIN attempts count
     */
    fun getFailedPinAttempts(): Int {
        return sharedPrefs.getInt(PREF_PIN_ATTEMPTS, 0)
    }
    
    /**
     * Get last PIN attempt time
     */
    fun getLastPinAttemptTime(): Long {
        return sharedPrefs.getLong(PREF_LAST_PIN_ATTEMPT, 0L)
    }
    
    /**
     * Clear PIN data (for factory reset or PIN change)
     */
    fun clearPinData() {
        sharedPrefs.edit()
            .remove(PREF_PIN_HASH)
            .remove(PREF_PIN_SALT)
            .putBoolean(PREF_PIN_SETUP_COMPLETE, false)
            .putInt(PREF_PIN_ATTEMPTS, 0)
            .putLong(PREF_LAST_PIN_ATTEMPT, 0L)
            .apply()
        Log.i(TAG, "PIN data cleared")
    }
    
    /**
     * Clear all encrypted data (complete reset)
     */
    fun clearAllData() {
        sharedPrefs.edit().clear().apply()
        
        // Also remove the encryption key from Keystore
        try {
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error removing encryption key", e)
        }
        
        Log.i(TAG, "All encrypted data cleared")
    }
}