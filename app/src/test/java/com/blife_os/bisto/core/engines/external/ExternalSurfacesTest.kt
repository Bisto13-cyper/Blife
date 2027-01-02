package com.blife_os.bisto.core.engines.external

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalSurfacesTest {

    @Test
    fun shortcutSelectionCapsDedupesAndRefusesOverflow() {
        assertEquals(
            listOf("clock", "tasks"),
            ShortcutSelection.decode("clock,tasks,clock")
        )
        assertEquals(
            SurfaceSettings.DEFAULT_SHORTCUTS,
            ShortcutSelection.decode(null)
        )
        val full = listOf("a", "b", "c", "d")
        assertEquals(full, ShortcutSelection.toggle(full, "e"))
        assertEquals(listOf("a", "c", "d"), ShortcutSelection.toggle(full, "b"))
        assertEquals(
            "a,b,c,d",
            ShortcutSelection.encode(listOf("a", "b", "c", "d", "e", "a"))
        )
    }

    @Test
    fun surfaceSettingsSanitiseAgainstKnownSections() {
        val settings = SurfaceSettings(
            shortcutSectionIds = listOf("clock", "nope", "clock", "tasks")
        ).sanitised(setOf("clock", "tasks"))
        assertEquals(listOf("clock", "tasks"), settings.shortcutSectionIds)
        // Glance is opt-in; the rest start on.
        assertFalse(SurfaceSettings().lockGlanceEnabled)
        assertTrue(SurfaceSettings().widgetsEnabled)
        assertTrue(SurfaceSettings().shareTargetEnabled)
    }

    @Test
    fun shareParserSplitsTitleAndBodyAndCaps() {
        val parsed = ShareCaptureParser.parse(
            subject = "A title", text = "line one\nline two"
        )
        assertEquals("A title", parsed.title)
        assertEquals("line one\nline two", parsed.body)

        val noSubject = ShareCaptureParser.parse(null, "Hello\nworld")
        assertEquals("Hello", noSubject.title)
        assertEquals("world", noSubject.body)

        assertTrue(ShareCaptureParser.parse(null, "  ").isEmpty)
        assertTrue(ShareCaptureParser.parse("", null).isEmpty)

        val huge = ShareCaptureParser.parse(null, "x".repeat(50_000))
        assertEquals(ShareCaptureParser.MAX_TEXT, huge.fullText.length)
        assertTrue(huge.title.length <= ShareCaptureParser.MAX_TITLE)
    }

    @Test
    fun widgetContentHonoursSwitches() {
        val disabled = WidgetContentBuilder.nextAlarmWidget(
            enabled = false, alarmTime = "07:30", alarmLabel = "Wake",
            oneThingTitle = "Secret task", showOneThing = true,
            noAlarmText = "No alarm", disabledText = "Off"
        )
        assertEquals("Off", disabled.headline)
        assertEquals("", disabled.subline)
        assertFalse(disabled.enabled)

        val hidden = WidgetContentBuilder.nextAlarmWidget(
            enabled = true, alarmTime = "07:30", alarmLabel = "Wake",
            oneThingTitle = "Secret task", showOneThing = false,
            noAlarmText = "No alarm", disabledText = "Off"
        )
        assertEquals("07:30", hidden.headline)
        assertEquals("Wake", hidden.subline)

        val shown = WidgetContentBuilder.nextAlarmWidget(
            enabled = true, alarmTime = null, alarmLabel = null,
            oneThingTitle = "One thing", showOneThing = true,
            noAlarmText = "No alarm", disabledText = "Off"
        )
        assertEquals("No alarm", shown.headline)
        assertEquals("One thing", shown.subline)
    }

    @Test
    fun roomGlanceContent() {
        val room = WidgetContentBuilder.roomGlanceWidget(
            enabled = true, roomName = "Study", placementCount = 5,
            nextAlarmTime = "Alarm 07:30", emptyText = "No room",
            disabledText = "Off", itemsText = { "$it items" }
        )
        assertEquals("Study", room.headline)
        assertEquals("5 items · Alarm 07:30", room.subline)

        val empty = WidgetContentBuilder.roomGlanceWidget(
            enabled = true, roomName = null, placementCount = 0,
            nextAlarmTime = null, emptyText = "No room",
            disabledText = "Off", itemsText = { "$it items" }
        )
        assertEquals("No room", empty.headline)
    }

    @Test
    fun glanceIsTimeOnlyOptInAndPermissionHonest() {
        assertFalse(LockGlance.decide(false, true, "07:30").show)
        assertFalse(LockGlance.decide(true, false, "07:30").show)
        assertFalse(LockGlance.decide(true, true, null).show)
        val decision = LockGlance.decide(true, true, "07:30")
        assertTrue(decision.show)
        assertEquals("07:30", decision.timeText)
    }

    @Test
    fun timeFormatting() {
        assertEquals("07:30", WidgetContentBuilder.formatTime(7, 30, true))
        assertEquals("23:05", WidgetContentBuilder.formatTime(23, 5, true))
        assertEquals("7:30 AM", WidgetContentBuilder.formatTime(7, 30, false))
        assertEquals("12:00 PM", WidgetContentBuilder.formatTime(12, 0, false))
        assertEquals("12:15 AM", WidgetContentBuilder.formatTime(0, 15, false))
    }
}
