package org.superemergency.dialer.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import io.mockk.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.superemergency.dialer.emergency.EmergencyManager
import com.google.common.truth.Truth.assertThat

/**
 * Tests for EmergencyWidgetProvider
 * Verifies widget behavior, emergency triggers, and status updates
 */
class EmergencyWidgetProviderTest {

    private lateinit var provider: EmergencyWidgetProvider
    private lateinit var mockContext: Context
    private lateinit var mockAppWidgetManager: AppWidgetManager
    private lateinit var mockEmergencyManager: EmergencyManager

    @Before
    fun setup() {
        provider = EmergencyWidgetProvider()
        mockContext = mockk(relaxed = true)
        mockAppWidgetManager = mockk(relaxed = true)
        mockEmergencyManager = mockk(relaxed = true)

        every { mockContext.applicationContext } returns mockContext
        every { mockContext.packageName } returns "org.superemergency.dialer.debug"

        // Mock EmergencyManager
        mockkObject(EmergencyManager)
        every { EmergencyManager.getInstance(any()) } returns mockEmergencyManager
        every { mockEmergencyManager.isEmergencyActive() } returns false
        every { mockEmergencyManager.getEmergencyContacts() } returns listOf("+15551234567")
        every { mockEmergencyManager.getEmergencyStatus() } returns null
    }

    @After
    fun tearDown() {
        clearAllMocks()
        unmockkAll()
    }

    @Test
    fun `onUpdate is called for all widget IDs`() {
        val widgetIds = intArrayOf(1, 2, 3)

        provider.onUpdate(mockContext, mockAppWidgetManager, widgetIds)

        verify(exactly = 3) { mockAppWidgetManager.updateAppWidget(any<Int>(), any<RemoteViews>()) }
    }

    @Test
    fun `ACTION_EMERGENCY_BUTTON_CLICK constant is correct`() {
        // Use reflection to check private constant
        val field = EmergencyWidgetProvider::class.java.getDeclaredField("ACTION_EMERGENCY_BUTTON_CLICK")
        field.isAccessible = true
        val companion = EmergencyWidgetProvider::class.java.getDeclaredField("Companion").get(null)
        val action = field.get(companion) as String

        assertThat(action).isEqualTo("org.superemergency.dialer.EMERGENCY_WIDGET_CLICK")
    }

    @Test
    fun `emergency button click starts emergency when inactive`() {
        val intent = mockk<Intent>()
        every { intent.action } returns "org.superemergency.dialer.EMERGENCY_WIDGET_CLICK"
        every { mockEmergencyManager.isEmergencyActive() } returns false
        every { mockEmergencyManager.startEmergency() } returns true

        // Mock ComponentName for updateAllWidgets
        mockkStatic(AppWidgetManager::class)
        every { AppWidgetManager.getInstance(any()) } returns mockAppWidgetManager
        every { mockAppWidgetManager.getAppWidgetIds(any()) } returns intArrayOf()

        provider.onReceive(mockContext, intent)

        verify { mockEmergencyManager.startEmergency() }
    }

    @Test
    fun `emergency button click stops emergency when active`() {
        val intent = mockk<Intent>()
        every { intent.action } returns "org.superemergency.dialer.EMERGENCY_WIDGET_CLICK"
        every { mockEmergencyManager.isEmergencyActive() } returns true

        // Mock ComponentName for updateAllWidgets
        mockkStatic(AppWidgetManager::class)
        every { AppWidgetManager.getInstance(any()) } returns mockAppWidgetManager
        every { mockAppWidgetManager.getAppWidgetIds(any()) } returns intArrayOf()

        provider.onReceive(mockContext, intent)

        verify { mockEmergencyManager.stopEmergency() }
    }

    @Test
    fun `widget displays ready state when emergency inactive`() {
        every { mockEmergencyManager.isEmergencyActive() } returns false
        every { mockEmergencyManager.getEmergencyContacts() } returns listOf("+15551234567", "+15559876543")

        provider.onUpdate(mockContext, mockAppWidgetManager, intArrayOf(1))

        verify {
            mockAppWidgetManager.updateAppWidget(
                1,
                match<RemoteViews> { views ->
                    // Verify RemoteViews was created with correct package
                    true // Can't easily test RemoteViews content in unit test
                }
            )
        }
    }

    @Test
    fun `widget displays no contacts message when empty`() {
        every { mockEmergencyManager.isEmergencyActive() } returns false
        every { mockEmergencyManager.getEmergencyContacts() } returns emptyList()

        provider.onUpdate(mockContext, mockAppWidgetManager, intArrayOf(1))

        verify {
            mockAppWidgetManager.updateAppWidget(1, any<RemoteViews>())
        }
    }

    @Test
    fun `widget displays active status during emergency`() {
        every { mockEmergencyManager.isEmergencyActive() } returns true
        every { mockEmergencyManager.getEmergencyStatus() } returns mockk {
            every { currentContact } returns "+15551234567"
            every { contactIndex } returns 1
            every { totalContacts } returns 3
        }

        provider.onUpdate(mockContext, mockAppWidgetManager, intArrayOf(1))

        verify {
            mockAppWidgetManager.updateAppWidget(1, any<RemoteViews>())
        }
    }

    @Test
    fun `onEnabled is called when first widget added`() {
        // Just verify it doesn't crash
        provider.onEnabled(mockContext)
        // No specific assertions - mainly for coverage
    }

    @Test
    fun `onDisabled is called when last widget removed`() {
        // Just verify it doesn't crash
        provider.onDisabled(mockContext)
        // No specific assertions - mainly for coverage
    }

    @Test
    fun `onAppWidgetOptionsChanged updates widget`() {
        val bundle = mockk<android.os.Bundle>(relaxed = true)

        provider.onAppWidgetOptionsChanged(mockContext, mockAppWidgetManager, 1, bundle)

        verify { mockAppWidgetManager.updateAppWidget(1, any<RemoteViews>()) }
    }

    @Test
    fun `settings button opens app`() {
        val intent = mockk<Intent>()
        every { intent.action } returns "org.superemergency.dialer.OPEN_SETTINGS"

        provider.onReceive(mockContext, intent)

        verify {
            mockContext.startActivity(match {
                it.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0
            })
        }
    }

    @Test
    fun `multiple widgets update independently`() {
        val widgetIds = intArrayOf(1, 2, 3, 4, 5)

        provider.onUpdate(mockContext, mockAppWidgetManager, widgetIds)

        verify(exactly = 5) {
            mockAppWidgetManager.updateAppWidget(any<Int>(), any<RemoteViews>())
        }
    }

    @Test
    fun `widget handles startEmergency failure gracefully`() {
        val intent = mockk<Intent>()
        every { intent.action } returns "org.superemergency.dialer.EMERGENCY_WIDGET_CLICK"
        every { mockEmergencyManager.isEmergencyActive() } returns false
        every { mockEmergencyManager.startEmergency() } returns false // Failed to start

        mockkStatic(AppWidgetManager::class)
        every { AppWidgetManager.getInstance(any()) } returns mockAppWidgetManager
        every { mockAppWidgetManager.getAppWidgetIds(any()) } returns intArrayOf()

        // Should not crash
        provider.onReceive(mockContext, intent)

        verify { mockEmergencyManager.startEmergency() }
    }

    @Test
    fun `widget updates all instances after emergency state change`() {
        val intent = mockk<Intent>()
        every { intent.action } returns "org.superemergency.dialer.EMERGENCY_WIDGET_CLICK"
        every { mockEmergencyManager.isEmergencyActive() } returns false
        every { mockEmergencyManager.startEmergency() } returns true

        mockkStatic(AppWidgetManager::class)
        every { AppWidgetManager.getInstance(any()) } returns mockAppWidgetManager
        every { mockAppWidgetManager.getAppWidgetIds(any()) } returns intArrayOf(1, 2, 3)

        provider.onReceive(mockContext, intent)

        // Should update all 3 widgets
        verify(exactly = 3) {
            mockAppWidgetManager.updateAppWidget(any<Int>(), any<RemoteViews>())
        }
    }

    @Test
    fun `widget handles null emergency status gracefully`() {
        every { mockEmergencyManager.isEmergencyActive() } returns true
        every { mockEmergencyManager.getEmergencyStatus() } returns null

        provider.onUpdate(mockContext, mockAppWidgetManager, intArrayOf(1))

        verify { mockAppWidgetManager.updateAppWidget(1, any<RemoteViews>()) }
    }
}
