package com.mmwtl.atlascodecfix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemStateSnapshotTest {
    @Test
    fun parseSnapshotReadsAccessibilityNotificationsAndHome() {
        val output = """
            ${SystemStateParser.A11Y_START}
            com.geely.atlaslauncher/com.mmwtl.atlaslauncher.StockHomeRedirectService:com.mmwtl.atlasappwidget/.WindowAccessibilityService
            ${SystemStateParser.NOTIF_START}
            com.mmwtl.atlasmediawidget/com.mmwtl.atlasmediaapi.media.session.MediaNotificationListenerService
            ${SystemStateParser.HOME_START}
            priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true
            com.geely.atlaslauncher/com.mmwtl.atlaslauncher.HomeActivity
            ${SystemStateParser.END_MARKER}
        """.trimIndent()

        val snapshot = SystemStateParser.parseSnapshot(output, nowMs = 1234L)
        assertNotNull(snapshot)
        assertEquals(
            listOf(
                "com.geely.atlaslauncher/com.mmwtl.atlaslauncher.StockHomeRedirectService",
                "com.mmwtl.atlasappwidget/.WindowAccessibilityService"
            ),
            snapshot!!.accessibilityServices
        )
        assertEquals(
            listOf("com.mmwtl.atlasmediawidget/com.mmwtl.atlasmediaapi.media.session.MediaNotificationListenerService"),
            snapshot.notificationListeners
        )
        assertEquals("com.geely.atlaslauncher/com.mmwtl.atlaslauncher.HomeActivity", snapshot.homeComponent)
    }

    @Test
    fun parseComponentListHandlesNullAndDeduplicates() {
        assertEquals(emptyList<String>(), SystemStateParser.parseComponentList("null\n"))
        assertEquals(emptyList<String>(), SystemStateParser.parseComponentList("   "))
        assertEquals(
            listOf("com.a/.Svc1", "com.b/.Svc2"),
            SystemStateParser.parseComponentList("com.a/.Svc1:com.b/.Svc2:com.a/.Svc1:bad_entry")
        )
    }

    @Test
    fun parseSnapshotReturnsNullWithoutEndMarker() {
        assertNull(SystemStateParser.parseSnapshot("${SystemStateParser.A11Y_START}\ncom.a/.Svc", 1L))
    }

    @Test
    fun mergeComponentsPreservesCurrentAndSkipsDisabled() {
        val current = listOf("com.other/.KeepMe")
        val saved = listOf("com.enabled/.Svc", "com.disabled/.Svc", "com.other/.KeepMe")
        val result = SystemStateParser.mergeComponents(current, saved) { pkg -> pkg != "com.disabled" }

        assertEquals(listOf("com.other/.KeepMe", "com.enabled/.Svc"), result.merged)
        assertEquals(listOf("com.enabled/.Svc"), result.added)
        assertEquals(listOf("com.disabled/.Svc"), result.skippedDisabled)
    }

    @Test
    fun shouldAutoUpdateProtectsGoodSnapshotAfterStealthReset() {
        val good = SystemStateSnapshot(
            savedAtMs = 100L,
            accessibilityServices = listOf("com.geely.atlaslauncher/.StockHomeRedirectService"),
            notificationListeners = listOf("com.mmwtl.atlasmediawidget/.Listener"),
            homeComponent = "com.geely.atlaslauncher/com.mmwtl.atlaslauncher.HomeActivity"
        )
        val afterStealth = SystemStateSnapshot(
            savedAtMs = 200L,
            accessibilityServices = emptyList(),
            notificationListeners = emptyList(),
            homeComponent = "com.android.launcher3/com.android.launcher3.Launcher"
        )

        assertFalse(SystemStateParser.shouldAutoUpdate(good, afterStealth) { true })
        assertFalse(SystemStateParser.shouldAutoUpdate(good, good) { pkg -> pkg != "com.mmwtl.atlasmediawidget" })
        assertTrue(SystemStateParser.shouldAutoUpdate(good, good) { true })
    }

    @Test
    fun diffDetectsMissingServicesAndHomeChange() {
        val saved = SystemStateSnapshot(
            savedAtMs = 1L,
            accessibilityServices = listOf("com.a/.S1", "com.b/.S2"),
            notificationListeners = listOf("com.c/.N1"),
            homeComponent = "com.geely.atlaslauncher/.HomeActivity"
        )
        val current = SystemStateSnapshot(
            savedAtMs = 2L,
            accessibilityServices = listOf("com.a/.S1"),
            notificationListeners = emptyList(),
            homeComponent = "com.android.launcher3/.Launcher"
        )
        val diff = SystemStateParser.diff(saved, current)
        assertTrue(diff.hasChanges)
        assertEquals(listOf("com.b/.S2"), diff.missingAccessibility)
        assertEquals(listOf("com.c/.N1"), diff.missingNotificationListeners)
        assertTrue(diff.homeChanged)
    }
}
