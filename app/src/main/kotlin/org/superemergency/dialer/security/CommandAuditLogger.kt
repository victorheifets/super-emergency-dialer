package org.superemergency.dialer.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors
import kotlin.collections.ArrayList

/**
 * CommandAuditLogger provides comprehensive audit logging for SMS commands
 * and emergency actions with persistent storage and configurable retention.
 */
class CommandAuditLogger private constructor(
    private val context: Context,
    private val prefs: SharedPreferences
) {
    companion object {
        private const val TAG = "CommandAuditLogger"
        private const val PREF_AUDIT_LOG = "audit_log_entries"
        private const val PREF_LOG_RETENTION_DAYS = "audit_log_retention_days"
        private const val DEFAULT_RETENTION_DAYS = 30
        private const val MAX_LOG_ENTRIES = 1000
        private const val CLEANUP_INTERVAL_MS = 24 * 60 * 60 * 1000L // 24 hours
        
        // Event types
        const val EVENT_SMS_COMMAND_RECEIVED = "sms_command_received"
        const val EVENT_SMS_COMMAND_EXECUTED = "sms_command_executed"
        const val EVENT_SMS_COMMAND_REJECTED = "sms_command_rejected"
        const val EVENT_RATE_LIMIT_EXCEEDED = "rate_limit_exceeded"
        const val EVENT_UNAUTHORIZED_SENDER = "unauthorized_sender"
        const val EVENT_INVALID_COMMAND = "invalid_command"
        const val EVENT_EMERGENCY_TRIGGERED = "emergency_triggered"
        const val EVENT_EMERGENCY_STOPPED = "emergency_stopped"
        const val EVENT_SYSTEM_STATUS_REQUEST = "system_status_request"
        
        // Risk levels
        const val RISK_LOW = "LOW"
        const val RISK_MEDIUM = "MEDIUM"
        const val RISK_HIGH = "HIGH"
        const val RISK_CRITICAL = "CRITICAL"
        
        @Volatile
        private var INSTANCE: CommandAuditLogger? = null
        
        fun getInstance(context: Context): CommandAuditLogger {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CommandAuditLogger(
                    context.applicationContext,
                    context.getSharedPreferences("command_audit_logger", Context.MODE_PRIVATE)
                ).also { INSTANCE = it }
            }
        }
    }
    
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private val executor = Executors.newSingleThreadExecutor()
    private var lastCleanupTime = System.currentTimeMillis()
    
    /**
     * Log SMS command reception
     */
    fun logSmsCommandReceived(phoneNumber: String, command: String, messageBody: String) {
        val entry = AuditLogEntry(
            timestamp = System.currentTimeMillis(),
            eventType = EVENT_SMS_COMMAND_RECEIVED,
            phoneNumber = normalizePhoneNumber(phoneNumber),
            command = command,
            details = mapOf(
                "raw_message" to messageBody,
                "message_length" to messageBody.length.toString()
            ),
            riskLevel = RISK_LOW,
            outcome = "RECEIVED"
        )
        
        logEntry(entry)
    }
    
    /**
     * Log successful command execution
     */
    fun logCommandExecuted(phoneNumber: String, command: String, executionTimeMs: Long, response: String? = null) {
        val entry = AuditLogEntry(
            timestamp = System.currentTimeMillis(),
            eventType = EVENT_SMS_COMMAND_EXECUTED,
            phoneNumber = normalizePhoneNumber(phoneNumber),
            command = command,
            details = mapOf(
                "execution_time_ms" to executionTimeMs.toString(),
                "response" to (response ?: ""),
                "success" to "true"
            ),
            riskLevel = getRiskLevelForCommand(command),
            outcome = "SUCCESS"
        )
        
        logEntry(entry)
    }
    
    /**
     * Log command rejection with reason
     */
    fun logCommandRejected(phoneNumber: String, command: String, reason: String, riskLevel: String = RISK_MEDIUM) {
        val entry = AuditLogEntry(
            timestamp = System.currentTimeMillis(),
            eventType = EVENT_SMS_COMMAND_REJECTED,
            phoneNumber = normalizePhoneNumber(phoneNumber),
            command = command,
            details = mapOf(
                "rejection_reason" to reason,
                "security_concern" to "true"
            ),
            riskLevel = riskLevel,
            outcome = "REJECTED"
        )
        
        logEntry(entry)
    }
    
    /**
     * Log rate limit exceeded event
     */
    fun logRateLimitExceeded(phoneNumber: String, command: String, attemptCount: Int, timeWindow: String) {
        val entry = AuditLogEntry(
            timestamp = System.currentTimeMillis(),
            eventType = EVENT_RATE_LIMIT_EXCEEDED,
            phoneNumber = normalizePhoneNumber(phoneNumber),
            command = command,
            details = mapOf(
                "attempt_count" to attemptCount.toString(),
                "time_window" to timeWindow,
                "potential_abuse" to "true"
            ),
            riskLevel = RISK_HIGH,
            outcome = "BLOCKED"
        )
        
        logEntry(entry)
    }
    
    /**
     * Log unauthorized sender attempt
     */
    fun logUnauthorizedSender(phoneNumber: String, command: String, messageBody: String) {
        val entry = AuditLogEntry(
            timestamp = System.currentTimeMillis(),
            eventType = EVENT_UNAUTHORIZED_SENDER,
            phoneNumber = normalizePhoneNumber(phoneNumber),
            command = command,
            details = mapOf(
                "raw_message" to messageBody,
                "security_violation" to "true",
                "potential_attack" to "true"
            ),
            riskLevel = RISK_CRITICAL,
            outcome = "BLOCKED"
        )
        
        logEntry(entry)
    }
    
    /**
     * Log emergency system activation
     */
    fun logEmergencyTriggered(phoneNumber: String, triggerMethod: String, emergencyType: String) {
        val entry = AuditLogEntry(
            timestamp = System.currentTimeMillis(),
            eventType = EVENT_EMERGENCY_TRIGGERED,
            phoneNumber = normalizePhoneNumber(phoneNumber),
            command = emergencyType,
            details = mapOf(
                "trigger_method" to triggerMethod,
                "emergency_type" to emergencyType,
                "critical_action" to "true"
            ),
            riskLevel = RISK_CRITICAL,
            outcome = "ACTIVATED"
        )
        
        logEntry(entry)
    }
    
    /**
     * Get audit log entries with filtering options
     */
    fun getAuditLogs(
        fromTimestamp: Long? = null,
        toTimestamp: Long? = null,
        phoneNumber: String? = null,
        eventType: String? = null,
        riskLevel: String? = null,
        limit: Int = 100
    ): List<AuditLogEntry> {
        
        val allEntries = loadAllEntries()
        
        return allEntries
            .filter { entry ->
                (fromTimestamp == null || entry.timestamp >= fromTimestamp) &&
                (toTimestamp == null || entry.timestamp <= toTimestamp) &&
                (phoneNumber == null || entry.phoneNumber.contains(normalizePhoneNumber(phoneNumber))) &&
                (eventType == null || entry.eventType == eventType) &&
                (riskLevel == null || entry.riskLevel == riskLevel)
            }
            .sortedByDescending { it.timestamp }
            .take(limit)
    }
    
    /**
     * Get security statistics for monitoring
     */
    fun getSecurityStatistics(sinceDays: Int = 7): SecurityStatistics {
        val cutoffTime = System.currentTimeMillis() - (sinceDays * 24 * 60 * 60 * 1000L)
        val recentEntries = getAuditLogs(fromTimestamp = cutoffTime, limit = Int.MAX_VALUE)
        
        val totalCommands = recentEntries.count { it.eventType == EVENT_SMS_COMMAND_RECEIVED }
        val successfulCommands = recentEntries.count { it.eventType == EVENT_SMS_COMMAND_EXECUTED }
        val rejectedCommands = recentEntries.count { it.eventType == EVENT_SMS_COMMAND_REJECTED }
        val rateLimitViolations = recentEntries.count { it.eventType == EVENT_RATE_LIMIT_EXCEEDED }
        val unauthorizedAttempts = recentEntries.count { it.eventType == EVENT_UNAUTHORIZED_SENDER }
        val emergencyActivations = recentEntries.count { it.eventType == EVENT_EMERGENCY_TRIGGERED }
        
        val uniquePhoneNumbers = recentEntries.map { it.phoneNumber }.toSet().size
        
        val riskBreakdown = recentEntries.groupBy { it.riskLevel }.mapValues { it.value.size }
        
        return SecurityStatistics(
            totalCommands = totalCommands,
            successfulCommands = successfulCommands,
            rejectedCommands = rejectedCommands,
            rateLimitViolations = rateLimitViolations,
            unauthorizedAttempts = unauthorizedAttempts,
            emergencyActivations = emergencyActivations,
            uniquePhoneNumbers = uniquePhoneNumbers,
            riskBreakdown = riskBreakdown,
            periodDays = sinceDays
        )
    }
    
    /**
     * Export audit logs as JSON for external analysis
     */
    fun exportAuditLogs(fromTimestamp: Long? = null, toTimestamp: Long? = null): String {
        val entries = getAuditLogs(fromTimestamp, toTimestamp, limit = Int.MAX_VALUE)
        val jsonArray = JSONArray()
        
        entries.forEach { entry ->
            val jsonEntry = JSONObject().apply {
                put("timestamp", entry.timestamp)
                put("datetime", dateFormat.format(Date(entry.timestamp)))
                put("event_type", entry.eventType)
                put("phone_number", entry.phoneNumber)
                put("command", entry.command)
                put("risk_level", entry.riskLevel)
                put("outcome", entry.outcome)
                
                val detailsJson = JSONObject()
                entry.details.forEach { (key, value) ->
                    detailsJson.put(key, value)
                }
                put("details", detailsJson)
            }
            jsonArray.put(jsonEntry)
        }
        
        return jsonArray.toString(2)
    }
    
    /**
     * Clear old audit log entries based on retention policy
     */
    fun performMaintenanceCleanup() {
        executor.execute {
            try {
                val retentionDays = prefs.getInt(PREF_LOG_RETENTION_DAYS, DEFAULT_RETENTION_DAYS)
                val cutoffTime = System.currentTimeMillis() - (retentionDays * 24 * 60 * 60 * 1000L)
                
                val allEntries = loadAllEntries()
                val filteredEntries = allEntries.filter { it.timestamp >= cutoffTime }
                
                // Also enforce max entry limit
                val finalEntries = if (filteredEntries.size > MAX_LOG_ENTRIES) {
                    filteredEntries.sortedByDescending { it.timestamp }.take(MAX_LOG_ENTRIES)
                } else {
                    filteredEntries
                }
                
                saveAllEntries(finalEntries)
                
                val removedCount = allEntries.size - finalEntries.size
                if (removedCount > 0) {
                    Log.i(TAG, "Maintenance cleanup: removed $removedCount old audit log entries")
                }
                
                lastCleanupTime = System.currentTimeMillis()
                
            } catch (e: Exception) {
                Log.e(TAG, "Error during maintenance cleanup", e)
            }
        }
    }
    
    private fun logEntry(entry: AuditLogEntry) {
        executor.execute {
            try {
                val allEntries = loadAllEntries().toMutableList()
                allEntries.add(entry)
                
                // Enforce max entries limit
                if (allEntries.size > MAX_LOG_ENTRIES) {
                    val sortedEntries = allEntries.sortedByDescending { it.timestamp }
                    allEntries.clear()
                    allEntries.addAll(sortedEntries.take(MAX_LOG_ENTRIES))
                }
                
                saveAllEntries(allEntries)
                
                Log.d(TAG, "Audit log entry added: ${entry.eventType} from ${entry.phoneNumber}")
                
                // Perform cleanup if needed
                val currentTime = System.currentTimeMillis()
                if (currentTime - lastCleanupTime > CLEANUP_INTERVAL_MS) {
                    performMaintenanceCleanup()
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "Error saving audit log entry", e)
            }
        }
    }
    
    private fun loadAllEntries(): List<AuditLogEntry> {
        return try {
            val jsonString = prefs.getString(PREF_AUDIT_LOG, "[]") ?: "[]"
            val jsonArray = JSONArray(jsonString)
            val entries = ArrayList<AuditLogEntry>()
            
            for (i in 0 until jsonArray.length()) {
                val jsonEntry = jsonArray.getJSONObject(i)
                val details = mutableMapOf<String, String>()
                
                val detailsJson = jsonEntry.optJSONObject("details")
                detailsJson?.let { obj ->
                    obj.keys().forEach { key ->
                        details[key] = obj.getString(key)
                    }
                }
                
                val entry = AuditLogEntry(
                    timestamp = jsonEntry.getLong("timestamp"),
                    eventType = jsonEntry.getString("event_type"),
                    phoneNumber = jsonEntry.getString("phone_number"),
                    command = jsonEntry.getString("command"),
                    details = details,
                    riskLevel = jsonEntry.getString("risk_level"),
                    outcome = jsonEntry.getString("outcome")
                )
                entries.add(entry)
            }
            
            entries
        } catch (e: Exception) {
            Log.e(TAG, "Error loading audit log entries", e)
            emptyList()
        }
    }
    
    private fun saveAllEntries(entries: List<AuditLogEntry>) {
        try {
            val jsonArray = JSONArray()
            
            entries.forEach { entry ->
                val jsonEntry = JSONObject().apply {
                    put("timestamp", entry.timestamp)
                    put("event_type", entry.eventType)
                    put("phone_number", entry.phoneNumber)
                    put("command", entry.command)
                    put("risk_level", entry.riskLevel)
                    put("outcome", entry.outcome)
                    
                    val detailsJson = JSONObject()
                    entry.details.forEach { (key, value) ->
                        detailsJson.put(key, value)
                    }
                    put("details", detailsJson)
                }
                jsonArray.put(jsonEntry)
            }
            
            prefs.edit().putString(PREF_AUDIT_LOG, jsonArray.toString()).apply()
            
        } catch (e: Exception) {
            Log.e(TAG, "Error saving audit log entries", e)
        }
    }
    
    private fun normalizePhoneNumber(phoneNumber: String): String {
        // Remove non-digits and truncate for privacy (keep last 4 digits visible)
        val digits = phoneNumber.replace(Regex("[^\\d]"), "")
        return if (digits.length > 4) {
            "*".repeat(digits.length - 4) + digits.takeLast(4)
        } else {
            "*".repeat(digits.length)
        }
    }
    
    private fun getRiskLevelForCommand(command: String): String {
        return when (command.uppercase()) {
            "EMERGENCY", "CALLBACK" -> RISK_CRITICAL
            "VOLUME_MAX", "RING" -> RISK_HIGH
            "LOCATION" -> RISK_MEDIUM
            "STATUS", "VOLUME_UP", "VOLUME_DOWN", "STOP_RING" -> RISK_LOW
            else -> RISK_MEDIUM
        }
    }
    
    data class AuditLogEntry(
        val timestamp: Long,
        val eventType: String,
        val phoneNumber: String,
        val command: String,
        val details: Map<String, String>,
        val riskLevel: String,
        val outcome: String
    )
    
    data class SecurityStatistics(
        val totalCommands: Int,
        val successfulCommands: Int,
        val rejectedCommands: Int,
        val rateLimitViolations: Int,
        val unauthorizedAttempts: Int,
        val emergencyActivations: Int,
        val uniquePhoneNumbers: Int,
        val riskBreakdown: Map<String, Int>,
        val periodDays: Int
    )
}