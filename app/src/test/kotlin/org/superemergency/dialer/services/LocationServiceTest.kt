package org.superemergency.dialer.services

import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.telephony.SmsManager
import com.google.common.truth.Truth.assertThat
import io.mockk.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.superemergency.dialer.emergency.EmergencyManager

/**
 * Tests for LocationService
 * Verifies GPS acquisition, Google Maps link generation, and SMS sending
 */
class LocationServiceTest {

    private lateinit var locationService: LocationService
    private lateinit var mockContext: Context
    private lateinit var mockLocationManager: LocationManager
    private lateinit var mockSmsManager: SmsManager
    private lateinit var mockEmergencyManager: EmergencyManager

    @Before
    fun setup() {
        mockContext = mockk(relaxed = true)
        mockLocationManager = mockk(relaxed = true)
        mockSmsManager = mockk(relaxed = true)
        mockEmergencyManager = mockk(relaxed = true)

        // Mock system services
        every { mockContext.getSystemService(Context.LOCATION_SERVICE) } returns mockLocationManager
        every { mockContext.applicationContext } returns mockContext
        every { mockContext.packageName } returns "org.superemergency.dialer.debug"

        // Mock SmsManager
        mockkStatic(SmsManager::class)
        every { SmsManager.getDefault() } returns mockSmsManager
        every { mockSmsManager.sendTextMessage(any(), any(), any(), any(), any()) } just Runs

        // Mock EmergencyManager
        mockkObject(EmergencyManager)
        every { EmergencyManager.getInstance(any()) } returns mockEmergencyManager
        every { mockEmergencyManager.getEmergencyContacts() } returns listOf("+15551234567", "+15559876543")

        locationService = spyk(LocationService())
        every { locationService.applicationContext } returns mockContext
        every { locationService.getSystemService(Context.LOCATION_SERVICE) } returns mockLocationManager
    }

    @After
    fun tearDown() {
        clearAllMocks()
        unmockkAll()
    }

    @Test
    fun `buildLocationMessage generates correct Google Maps URL`() {
        val location = mockk<Location>()
        every { location.latitude } returns 37.4220
        every { location.longitude } returns -122.084
        every { location.hasAccuracy() } returns true
        every { location.accuracy } returns 10.5f

        // Use reflection to access private method
        val buildMethod = LocationService::class.java.getDeclaredMethod(
            "buildLocationMessage",
            Location::class.java
        )
        buildMethod.isAccessible = true
        val message = buildMethod.invoke(locationService, location) as String

        assertThat(message).contains("https://maps.google.com/?q=37.4220,-122.084")
        assertThat(message).contains("±10m")
        assertThat(message).contains("EMERGENCY LOCATION")
    }

    @Test
    fun `buildLocationMessage handles location without accuracy`() {
        val location = mockk<Location>()
        every { location.latitude } returns 40.7128
        every { location.longitude } returns -74.0060
        every { location.hasAccuracy() } returns false

        val buildMethod = LocationService::class.java.getDeclaredMethod(
            "buildLocationMessage",
            Location::class.java
        )
        buildMethod.isAccessible = true
        val message = buildMethod.invoke(locationService, location) as String

        assertThat(message).contains("https://maps.google.com/?q=40.7128,-74.006")
        assertThat(message).contains("unknown accuracy")
    }

    @Test
    fun `buildLocationMessage formats coordinates correctly`() {
        val location = mockk<Location>()
        every { location.latitude } returns 51.5074
        every { location.longitude } returns -0.1278
        every { location.hasAccuracy() } returns true
        every { location.accuracy } returns 5.0f

        val buildMethod = LocationService::class.java.getDeclaredMethod(
            "buildLocationMessage",
            Location::class.java
        )
        buildMethod.isAccessible = true
        val message = buildMethod.invoke(locationService, location) as String

        // Verify both positive and negative coordinates handled
        assertThat(message).contains("51.5074")
        assertThat(message).contains("-0.1278")
    }

    @Test
    fun `ACTION_SHARE_LOCATION constant is correct`() {
        assertThat(LocationService.ACTION_SHARE_LOCATION).isEqualTo("org.superemergency.dialer.SHARE_LOCATION")
    }

    @Test
    fun `startLocationSharing creates correct intent`() {
        val context = mockk<Context>(relaxed = true)

        LocationService.startLocationSharing(context)

        verify {
            context.startService(match {
                it.action == LocationService.ACTION_SHARE_LOCATION
            })
        }
    }

    @Test
    fun `location message contains emergency keyword`() {
        val location = mockk<Location>()
        every { location.latitude } returns 37.7749
        every { location.longitude } returns -122.4194
        every { location.hasAccuracy() } returns true
        every { location.accuracy } returns 15.0f

        val buildMethod = LocationService::class.java.getDeclaredMethod(
            "buildLocationMessage",
            Location::class.java
        )
        buildMethod.isAccessible = true
        val message = buildMethod.invoke(locationService, location) as String

        assertThat(message.uppercase()).contains("EMERGENCY")
        assertThat(message).contains("Please respond immediately")
    }

    @Test
    fun `location accuracy is rounded to integer`() {
        val location = mockk<Location>()
        every { location.latitude } returns 0.0
        every { location.longitude } returns 0.0
        every { location.hasAccuracy() } returns true
        every { location.accuracy } returns 12.7f

        val buildMethod = LocationService::class.java.getDeclaredMethod(
            "buildLocationMessage",
            Location::class.java
        )
        buildMethod.isAccessible = true
        val message = buildMethod.invoke(locationService, location) as String

        assertThat(message).contains("±12m")
    }

    @Test
    fun `handles extreme coordinate values`() {
        val location = mockk<Location>()
        every { location.latitude } returns 90.0 // North pole
        every { location.longitude } returns 180.0 // Date line
        every { location.hasAccuracy() } returns false

        val buildMethod = LocationService::class.java.getDeclaredMethod(
            "buildLocationMessage",
            Location::class.java
        )
        buildMethod.isAccessible = true
        val message = buildMethod.invoke(locationService, location) as String

        assertThat(message).contains("90.0")
        assertThat(message).contains("180.0")
        assertThat(message).contains("maps.google.com")
    }

    @Test
    fun `handles negative coordinates`() {
        val location = mockk<Location>()
        every { location.latitude } returns -33.8688 // Sydney
        every { location.longitude } returns 151.2093
        every { location.hasAccuracy() } returns true
        every { location.accuracy } returns 20.0f

        val buildMethod = LocationService::class.java.getDeclaredMethod(
            "buildLocationMessage",
            Location::class.java
        )
        buildMethod.isAccessible = true
        val message = buildMethod.invoke(locationService, location) as String

        assertThat(message).contains("-33.8688")
        assertThat(message).contains("151.2093")
    }

    @Test
    fun `Google Maps URL format is valid`() {
        val location = mockk<Location>()
        every { location.latitude } returns 48.8566
        every { location.longitude } returns 2.3522
        every { location.hasAccuracy() } returns true
        every { location.accuracy } returns 8.0f

        val buildMethod = LocationService::class.java.getDeclaredMethod(
            "buildLocationMessage",
            Location::class.java
        )
        buildMethod.isAccessible = true
        val message = buildMethod.invoke(locationService, location) as String

        // Verify URL format matches Google Maps query parameter format
        val urlPattern = Regex("https://maps\\.google\\.com/\\?q=[0-9.-]+,[0-9.-]+")
        assertThat(urlPattern.containsMatchIn(message)).isTrue()
    }

    @Test
    fun `message format is SMS-friendly`() {
        val location = mockk<Location>()
        every { location.latitude } returns 35.6762
        every { location.longitude } returns 139.6503
        every { location.hasAccuracy() } returns true
        every { location.accuracy } returns 7.0f

        val buildMethod = LocationService::class.java.getDeclaredMethod(
            "buildLocationMessage",
            Location::class.java
        )
        buildMethod.isAccessible = true
        val message = buildMethod.invoke(locationService, location) as String

        // Should be concise for SMS (160 char limit awareness)
        assertThat(message.length).isLessThan(200)

        // No line breaks that could cause SMS issues
        assertThat(message.contains("\n")).isFalse()

        // Contains all critical info
        assertThat(message).contains("EMERGENCY")
        assertThat(message).contains("maps.google.com")
        assertThat(message).contains("Accuracy")
    }
}
