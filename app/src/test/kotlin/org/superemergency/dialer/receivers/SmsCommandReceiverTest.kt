package org.superemergency.dialer.receivers

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SmsMessage
import io.mockk.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.superemergency.dialer.emergency.EmergencyManager
import org.superemergency.dialer.security.SecurityManager
import org.superemergency.dialer.security.SecurityManager.SecurityValidationResult
import org.superemergency.dialer.security.SecurityManager.ValidationStep

/**
 * Tests for SmsCommandReceiver
 * Verifies all 9 remote SMS commands and security validation
 */
class SmsCommandReceiverTest {

    private lateinit var receiver: SmsCommandReceiver
    private lateinit var mockContext: Context
    private lateinit var mockIntent: Intent
    private lateinit var mockSecurityManager: SecurityManager
    private lateinit var mockEmergencyManager: EmergencyManager
    private lateinit var mockAudioManager: AudioManager
    private lateinit var mockSmsManager: SmsManager

    @Before
    fun setup() {
        receiver = SmsCommandReceiver()
        mockContext = mockk(relaxed = true)
        mockIntent = mockk(relaxed = true)
        mockSecurityManager = mockk(relaxed = true)
        mockEmergencyManager = mockk(relaxed = true)
        mockAudioManager = mockk(relaxed = true)
        mockSmsManager = mockk(relaxed = true)

        // Mock system services
        every { mockContext.getSystemService(Context.AUDIO_SERVICE) } returns mockAudioManager
        every { mockContext.applicationContext } returns mockContext

        // Mock SecurityManager
        mockkObject(SecurityManager)
        every { SecurityManager.getInstance(any()) } returns mockSecurityManager

        // Mock EmergencyManager
        mockkObject(EmergencyManager)
        every { EmergencyManager.getInstance(any()) } returns mockEmergencyManager
        every { mockEmergencyManager.isSmsCommandsEnabled() } returns true
        every { mockEmergencyManager.getEmergencyContacts() } returns listOf("+15551234567")

        // Mock SmsManager
        mockkStatic(SmsManager::class)
        every { SmsManager.getDefault() } returns mockSmsManager
        every { mockSmsManager.sendTextMessage(any(), any(), any(), any(), any()) } just Runs

        // Mock successful validation by default
        every {
            mockSecurityManager.validateSmsCommand(any(), any(), any(), any())
        } returns SecurityValidationResult(
            isValid = true,
            reason = "Valid command",
            validationSteps = emptyList()
        )
    }

    @After
    fun tearDown() {
        clearAllMocks()
        unmockkAll()
    }

    private fun createSmsIntent(messageBody: String, sender: String = "+15551234567"): Intent {
        val smsMessage = mockk<SmsMessage>()
        every { smsMessage.messageBody } returns messageBody
        every { smsMessage.originatingAddress } returns sender

        val intent = mockk<Intent>()
        every { intent.action } returns Telephony.Sms.Intents.SMS_RECEIVED_ACTION

        // Mock getMessagesFromIntent
        mockkStatic(Telephony.Sms.Intents::class)
        every { Telephony.Sms.Intents.getMessagesFromIntent(intent) } returns arrayOf(smsMessage)

        return intent
    }

    @Test
    fun `ignores SMS without emergency prefix`() {
        val intent = createSmsIntent("Just a regular message")

        receiver.onReceive(mockContext, intent)

        verify(exactly = 0) { mockSecurityManager.validateSmsCommand(any(), any(), any(), any()) }
    }

    @Test
    fun `ignores SMS when commands disabled`() {
        every { mockEmergencyManager.isSmsCommandsEnabled() } returns false
        val intent = createSmsIntent("EMRG:VOLUME_MAX")

        receiver.onReceive(mockContext, intent)

        verify(exactly = 0) { mockSecurityManager.validateSmsCommand(any(), any(), any(), any()) }
    }

    @Test
    fun `validates command with EMRG prefix`() {
        val intent = createSmsIntent("EMRG:VOLUME_MAX", "+15551234567")

        receiver.onReceive(mockContext, intent)

        verify {
            mockSecurityManager.validateSmsCommand(
                "+15551234567",
                "VOLUME_MAX",
                "EMRG:VOLUME_MAX",
                listOf("+15551234567")
            )
        }
    }

    @Test
    fun `VOLUME_MAX command sets max volume`() {
        val intent = createSmsIntent("EMRG:VOLUME_MAX")
        every { mockAudioManager.getStreamMaxVolume(AudioManager.STREAM_RING) } returns 7

        receiver.onReceive(mockContext, intent)

        verify {
            mockAudioManager.setStreamVolume(
                AudioManager.STREAM_RING,
                7,
                0
            )
        }
        verify { mockSmsManager.sendTextMessage("+15551234567", any(), match { it.contains("Volume set to maximum") }, any(), any()) }
    }

    @Test
    fun `VOLUME_UP command increases volume`() {
        val intent = createSmsIntent("EMRG:VOLUME_UP")
        every { mockAudioManager.getStreamVolume(AudioManager.STREAM_RING) } returns 5
        every { mockAudioManager.getStreamMaxVolume(AudioManager.STREAM_RING) } returns 7

        receiver.onReceive(mockContext, intent)

        verify {
            mockAudioManager.setStreamVolume(
                AudioManager.STREAM_RING,
                6,
                0
            )
        }
    }

    @Test
    fun `VOLUME_DOWN command decreases volume`() {
        val intent = createSmsIntent("EMRG:VOLUME_DOWN")
        every { mockAudioManager.getStreamVolume(AudioManager.STREAM_RING) } returns 5

        receiver.onReceive(mockContext, intent)

        verify {
            mockAudioManager.setStreamVolume(
                AudioManager.STREAM_RING,
                4,
                0
            )
        }
    }

    @Test
    fun `RING command triggers ringtone`() {
        val intent = createSmsIntent("EMRG:RING")

        receiver.onReceive(mockContext, intent)

        verify { mockSmsManager.sendTextMessage("+15551234567", any(), match { it.contains("Ringtone activated") }, any(), any()) }
    }

    @Test
    fun `STOP_RING command stops ringtone`() {
        val intent = createSmsIntent("EMRG:STOP_RING")

        receiver.onReceive(mockContext, intent)

        verify { mockSmsManager.sendTextMessage("+15551234567", any(), match { it.contains("Ringtone stopped") }, any(), any()) }
    }

    @Test
    fun `LOCATION command triggers location service`() {
        val intent = createSmsIntent("EMRG:LOCATION")

        receiver.onReceive(mockContext, intent)

        verify {
            mockContext.startService(match {
                it.action == "org.superemergency.dialer.SHARE_LOCATION"
            })
        }
    }

    @Test
    fun `EMERGENCY command starts emergency sequence`() {
        val intent = createSmsIntent("EMRG:EMERGENCY")
        every { mockEmergencyManager.startEmergency() } returns true

        receiver.onReceive(mockContext, intent)

        verify { mockEmergencyManager.startEmergency() }
        verify { mockSmsManager.sendTextMessage("+15551234567", any(), match { it.contains("Emergency sequence started") }, any(), any()) }
    }

    @Test
    fun `STATUS command returns system status`() {
        val intent = createSmsIntent("EMRG:STATUS")
        every { mockEmergencyManager.isEmergencyActive() } returns false
        every { mockEmergencyManager.getEmergencyContacts() } returns listOf("+15551111111", "+15552222222")

        receiver.onReceive(mockContext, intent)

        verify {
            mockSmsManager.sendTextMessage(
                "+15551234567",
                any(),
                match { message ->
                    message.contains("System Status") &&
                    message.contains("Emergency: Inactive") &&
                    message.contains("Contacts: 2")
                },
                any(),
                any()
            )
        }
    }

    @Test
    fun `unknown command sends error response`() {
        val intent = createSmsIntent("EMRG:UNKNOWN_CMD")

        receiver.onReceive(mockContext, intent)

        verify { mockSmsManager.sendTextMessage("+15551234567", any(), match { it.contains("Unknown command") }, any(), any()) }
    }

    @Test
    fun `security validation failure sends appropriate response`() {
        every {
            mockSecurityManager.validateSmsCommand(any(), any(), any(), any())
        } returns SecurityValidationResult(
            isValid = false,
            reason = "Phone number validation failed",
            validationSteps = listOf(ValidationStep("phone_validation", false, "Not an emergency contact"))
        )

        val intent = createSmsIntent("EMRG:VOLUME_MAX", "+15559999999")

        receiver.onReceive(mockContext, intent)

        verify {
            mockSmsManager.sendTextMessage(
                "+15559999999",
                any(),
                match { it.contains("Access denied: Not an authorized emergency contact") },
                any(),
                any()
            )
        }
    }

    @Test
    fun `rate limit exceeded sends appropriate response`() {
        every {
            mockSecurityManager.validateSmsCommand(any(), any(), any(), any())
        } returns SecurityValidationResult(
            isValid = false,
            reason = "Rate limit exceeded",
            validationSteps = listOf(ValidationStep("rate_limit", false, "Too many commands"))
        )

        val intent = createSmsIntent("EMRG:VOLUME_MAX")

        receiver.onReceive(mockContext, intent)

        verify {
            mockSmsManager.sendTextMessage(
                any(),
                any(),
                match { it.contains("Rate limit exceeded") },
                any(),
                any()
            )
        }
    }

    @Test
    fun `invalid command format sends appropriate response`() {
        every {
            mockSecurityManager.validateSmsCommand(any(), any(), any(), any())
        } returns SecurityValidationResult(
            isValid = false,
            reason = "Invalid command format",
            validationSteps = listOf(ValidationStep("format_validation", false, "Invalid format"))
        )

        val intent = createSmsIntent("EMRG:BADFORMAT!")

        receiver.onReceive(mockContext, intent)

        verify {
            mockSmsManager.sendTextMessage(
                any(),
                any(),
                match { it.contains("Invalid command format") },
                any(),
                any()
            )
        }
    }

    @Test
    fun `case insensitive command processing`() {
        val intent = createSmsIntent("emrg:volume_max") // lowercase

        receiver.onReceive(mockContext, intent)

        verify {
            mockSecurityManager.validateSmsCommand(
                any(),
                "VOLUME_MAX", // Should be uppercase
                any(),
                any()
            )
        }
    }

    @Test
    fun `CALLBACK command initiates call`() {
        val intent = createSmsIntent("EMRG:CALLBACK")

        receiver.onReceive(mockContext, intent)

        verify {
            mockContext.startActivity(match {
                it.action == Intent.ACTION_CALL &&
                it.data.toString().contains("tel:")
            })
        }
    }

    @Test
    fun `handles null message body gracefully`() {
        val smsMessage = mockk<SmsMessage>()
        every { smsMessage.messageBody } returns null
        every { smsMessage.originatingAddress } returns "+15551234567"

        val intent = mockk<Intent>()
        every { intent.action } returns Telephony.Sms.Intents.SMS_RECEIVED_ACTION
        mockkStatic(Telephony.Sms.Intents::class)
        every { Telephony.Sms.Intents.getMessagesFromIntent(intent) } returns arrayOf(smsMessage)

        // Should not crash
        receiver.onReceive(mockContext, intent)

        verify(exactly = 0) { mockSecurityManager.validateSmsCommand(any(), any(), any(), any()) }
    }

    @Test
    fun `handles null sender number gracefully`() {
        val smsMessage = mockk<SmsMessage>()
        every { smsMessage.messageBody } returns "EMRG:VOLUME_MAX"
        every { smsMessage.originatingAddress } returns null

        val intent = mockk<Intent>()
        every { intent.action } returns Telephony.Sms.Intents.SMS_RECEIVED_ACTION
        mockkStatic(Telephony.Sms.Intents::class)
        every { Telephony.Sms.Intents.getMessagesFromIntent(intent) } returns arrayOf(smsMessage)

        // Should not crash
        receiver.onReceive(mockContext, intent)

        verify(exactly = 0) { mockSecurityManager.validateSmsCommand(any(), any(), any(), any()) }
    }
}
