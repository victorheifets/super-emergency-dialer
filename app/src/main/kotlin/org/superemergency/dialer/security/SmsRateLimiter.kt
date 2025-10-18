package org.superemergency.dialer.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import java.util.concurrent.ConcurrentHashMap

/**
 * SmsRateLimiter provides rate limiting for SMS commands to prevent abuse
 * and protect against command flooding attacks.
 */
class SmsRateLimiter private constructor(
    private val prefs: SharedPreferences
) {
    companion object {
        private const val TAG = "SmsRateLimiter"
        private const val PREF_PREFIX = "sms_rate_limit_"
        
        // Rate limiting configuration
        private const val MAX_COMMANDS_PER_MINUTE = 5
        private const val MAX_COMMANDS_PER_HOUR = 20
        private const val MAX_COMMANDS_PER_DAY = 50
        private const val CLEANUP_INTERVAL_MS = 5 * 60 * 1000L // 5 minutes
        
        @Volatile
        private var INSTANCE: SmsRateLimiter? = null
        
        fun getInstance(context: Context): SmsRateLimiter {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SmsRateLimiter(
                    context.getSharedPreferences("sms_rate_limiter", Context.MODE_PRIVATE)
                ).also { INSTANCE = it }
            }
        }
    }
    
    // In-memory tracking for active rate limiting
    private val commandTimestamps = ConcurrentHashMap<String, MutableList<Long>>()
    private var lastCleanupTime = System.currentTimeMillis()
    
    /**
     * Check if command is allowed based on rate limiting rules
     */
    fun isCommandAllowed(phoneNumber: String, command: String): Boolean {
        val normalizedNumber = normalizePhoneNumber(phoneNumber)
        val currentTime = System.currentTimeMillis()
        
        // Perform periodic cleanup
        performCleanupIfNeeded(currentTime)
        
        // Get or create timestamp list for this number
        val timestamps = commandTimestamps.getOrPut(normalizedNumber) { mutableListOf() }
        
        synchronized(timestamps) {
            // Remove old timestamps
            removeExpiredTimestamps(timestamps, currentTime)
            
            // Check rate limits
            if (!checkRateLimits(timestamps, currentTime, normalizedNumber)) {
                Log.w(TAG, "Rate limit exceeded for $normalizedNumber, command: $command")
                return false
            }
            
            // Add current timestamp
            timestamps.add(currentTime)
            
            // Store in persistent storage for daily tracking
            updatePersistentCounter(normalizedNumber, currentTime)
            
            Log.d(TAG, "Command allowed for $normalizedNumber: $command (${timestamps.size} recent commands)")
            return true
        }
    }
    
    /**
     * Get remaining command quota for a phone number
     */
    fun getRemainingQuota(phoneNumber: String): RateLimitQuota {
        val normalizedNumber = normalizePhoneNumber(phoneNumber)
        val currentTime = System.currentTimeMillis()
        
        val timestamps = commandTimestamps[normalizedNumber] ?: return RateLimitQuota(
            remainingPerMinute = MAX_COMMANDS_PER_MINUTE,
            remainingPerHour = MAX_COMMANDS_PER_HOUR,
            remainingPerDay = MAX_COMMANDS_PER_DAY
        )
        
        synchronized(timestamps) {
            removeExpiredTimestamps(timestamps, currentTime)
            
            val minuteCommands = timestamps.count { currentTime - it <= 60_000L }
            val hourCommands = timestamps.count { currentTime - it <= 3_600_000L }
            val dayCommands = getDailyCommandCount(normalizedNumber, currentTime)
            
            return RateLimitQuota(
                remainingPerMinute = (MAX_COMMANDS_PER_MINUTE - minuteCommands).coerceAtLeast(0),
                remainingPerHour = (MAX_COMMANDS_PER_HOUR - hourCommands).coerceAtLeast(0),
                remainingPerDay = (MAX_COMMANDS_PER_DAY - dayCommands).coerceAtLeast(0)
            )
        }
    }
    
    /**
     * Reset rate limits for a specific phone number (admin function)
     */
    fun resetRateLimit(phoneNumber: String) {
        val normalizedNumber = normalizePhoneNumber(phoneNumber)
        commandTimestamps.remove(normalizedNumber)
        
        // Clear persistent storage
        val dailyKey = getDailyKey(normalizedNumber, System.currentTimeMillis())
        prefs.edit().remove(dailyKey).apply()
        
        Log.i(TAG, "Rate limit reset for $normalizedNumber")
    }
    
    /**
     * Get rate limit statistics for monitoring
     */
    fun getStatistics(): RateLimitStatistics {
        val currentTime = System.currentTimeMillis()
        var totalActiveNumbers = 0
        var totalRecentCommands = 0
        var blockedNumbers = 0
        
        commandTimestamps.forEach { (number, timestamps) ->
            synchronized(timestamps) {
                removeExpiredTimestamps(timestamps, currentTime)
                if (timestamps.isNotEmpty()) {
                    totalActiveNumbers++
                    totalRecentCommands += timestamps.size
                    
                    if (!checkRateLimits(timestamps, currentTime, number)) {
                        blockedNumbers++
                    }
                }
            }
        }
        
        return RateLimitStatistics(
            activePhoneNumbers = totalActiveNumbers,
            totalRecentCommands = totalRecentCommands,
            blockedPhoneNumbers = blockedNumbers,
            lastCleanupTime = lastCleanupTime
        )
    }
    
    private fun normalizePhoneNumber(phoneNumber: String): String {
        return phoneNumber.replace(Regex("[^\\d]"), "")
    }
    
    private fun performCleanupIfNeeded(currentTime: Long) {
        if (currentTime - lastCleanupTime > CLEANUP_INTERVAL_MS) {
            // Remove empty entries and clean up old data
            val keysToRemove = mutableListOf<String>()
            
            commandTimestamps.forEach { (number, timestamps) ->
                synchronized(timestamps) {
                    removeExpiredTimestamps(timestamps, currentTime)
                    if (timestamps.isEmpty()) {
                        keysToRemove.add(number)
                    }
                }
            }
            
            keysToRemove.forEach { commandTimestamps.remove(it) }
            
            // Clean up old persistent data (older than 7 days)
            cleanupOldPersistentData(currentTime)
            
            lastCleanupTime = currentTime
            
            Log.d(TAG, "Cleanup completed: removed ${keysToRemove.size} empty entries")
        }
    }
    
    private fun removeExpiredTimestamps(timestamps: MutableList<Long>, currentTime: Long) {
        // Remove timestamps older than 1 hour (we only track up to hourly limits in memory)
        timestamps.removeAll { currentTime - it > 3_600_000L }
    }
    
    private fun checkRateLimits(timestamps: List<Long>, currentTime: Long, phoneNumber: String): Boolean {
        val minuteCommands = timestamps.count { currentTime - it <= 60_000L }
        val hourCommands = timestamps.count { currentTime - it <= 3_600_000L }
        
        if (minuteCommands >= MAX_COMMANDS_PER_MINUTE) {
            return false
        }
        
        if (hourCommands >= MAX_COMMANDS_PER_HOUR) {
            return false
        }
        
        // Check daily limit from persistent storage
        val dayCommands = getDailyCommandCount(phoneNumber, currentTime)
        if (dayCommands >= MAX_COMMANDS_PER_DAY) {
            return false
        }
        
        return true
    }
    
    private fun updatePersistentCounter(phoneNumber: String, currentTime: Long) {
        val dailyKey = getDailyKey(phoneNumber, currentTime)
        val currentCount = prefs.getInt(dailyKey, 0)
        prefs.edit().putInt(dailyKey, currentCount + 1).apply()
    }
    
    private fun getDailyCommandCount(phoneNumber: String, currentTime: Long): Int {
        val dailyKey = getDailyKey(phoneNumber, currentTime)
        return prefs.getInt(dailyKey, 0)
    }
    
    private fun getDailyKey(phoneNumber: String, timestamp: Long): String {
        val dayTimestamp = timestamp / (24 * 60 * 60 * 1000L) // Day since epoch
        return "${PREF_PREFIX}${phoneNumber}_day_$dayTimestamp"
    }
    
    private fun cleanupOldPersistentData(currentTime: Long) {
        val sevenDaysAgo = currentTime - (7 * 24 * 60 * 60 * 1000L)
        val cutoffDay = sevenDaysAgo / (24 * 60 * 60 * 1000L)
        
        val allKeys = prefs.all.keys
        val keysToRemove = allKeys.filter { key ->
            if (key.startsWith(PREF_PREFIX) && key.contains("_day_")) {
                try {
                    val dayPart = key.substringAfterLast("_day_")
                    val dayTimestamp = dayPart.toLongOrNull()
                    dayTimestamp != null && dayTimestamp < cutoffDay
                } catch (e: Exception) {
                    false
                }
            } else {
                false
            }
        }
        
        if (keysToRemove.isNotEmpty()) {
            val editor = prefs.edit()
            keysToRemove.forEach { editor.remove(it) }
            editor.apply()
            
            Log.d(TAG, "Cleaned up ${keysToRemove.size} old persistent rate limit entries")
        }
    }
    
    data class RateLimitQuota(
        val remainingPerMinute: Int,
        val remainingPerHour: Int,
        val remainingPerDay: Int
    )
    
    data class RateLimitStatistics(
        val activePhoneNumbers: Int,
        val totalRecentCommands: Int,
        val blockedPhoneNumbers: Int,
        val lastCleanupTime: Long
    )
}