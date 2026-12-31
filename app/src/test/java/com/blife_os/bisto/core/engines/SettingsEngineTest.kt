package com.blife_os.bisto.core.engines

import com.blife_os.bisto.core.engines.settings.SettingDef
import com.blife_os.bisto.core.engines.settings.SettingLevel
import com.blife_os.bisto.core.engines.settings.SettingType
import com.blife_os.bisto.core.engines.settings.SettingValueCodec
import com.blife_os.bisto.core.engines.settings.SettingsProfile
import com.blife_os.bisto.core.engines.settings.SettingsProfiles
import com.blife_os.bisto.core.engines.settings.SettingsRegistry
import com.blife_os.bisto.core.engines.settings.SettingsResolver
import com.blife_os.bisto.core.engines.settings.SettingsSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsEngineTest {

    private fun registry() = SettingsRegistry().registerAll(
        listOf(
            SettingDef(
                key = "notes_line_spacing", labelEn = "Line spacing",
                labelAr = "تباعد الأسطر", type = SettingType.NUMBER,
                defaultValue = 1.4, min = 1.0, max = 2.5,
                level = SettingLevel.SECTION, sectionId = "notes",
                category = "notes"
            ),
            SettingDef(
                key = "page_override_color", labelEn = "Page color",
                labelAr = "لون الصفحة", type = SettingType.COLOR,
                level = SettingLevel.ITEM, sectionId = "notes",
                category = "notes"
            ),
            SettingDef(
                key = "theme_night_dim", labelEn = "Night dim",
                labelAr = "تعتيم ليلي", type = SettingType.BOOLEAN,
                defaultValue = false, category = "appearance"
            ),
            SettingDef(
                key = "internal_marker", labelEn = "marker", labelAr = "marker",
                internal = true
            )
        )
    )

    @Test
    fun `precedence item over section over app over default`() {
        val def = registry().byKey("notes_line_spacing")!!
        assertEquals(1.4, SettingsResolver.resolve(def))
        assertEquals(
            1.6,
            SettingsResolver.resolve(def, app = mapOf(def.key to 1.6))
        )
        assertEquals(
            1.8,
            SettingsResolver.resolve(
                def,
                app = mapOf(def.key to 1.6),
                section = mapOf(def.key to 1.8)
            )
        )
        assertEquals(
            2.0,
            SettingsResolver.resolve(
                def,
                section = mapOf(def.key to 1.8),
                item = mapOf(def.key to 2.0)
            )
        )
        assertEquals(
            SettingLevel.SECTION,
            SettingsResolver.sourceLevel(def, section = mapOf(def.key to 1.8))
        )
        assertNull(SettingsResolver.sourceLevel(def))
    }

    @Test
    fun `changing default does not overwrite override and values clamp`() {
        val def = registry().byKey("notes_line_spacing")!!
        // Section override survives any app-level change.
        assertEquals(
            1.8,
            SettingsResolver.resolve(
                def,
                app = mapOf(def.key to 1.1),
                section = mapOf(def.key to 1.8)
            )
        )
        assertEquals(2.5, def.coerce(99.0))
        assertEquals(1.0, def.coerce(0.1))
    }

    @Test
    fun `session done commits diff and cancel restores opening`() {
        val session = SettingsSession(mapOf("a" to 1, "b" to true))
        session.set("a", 2)
        session.set("b", null)
        session.set("c", "x")
        assertTrue(session.isDirty())
        assertEquals(mapOf("a" to 2, "b" to null, "c" to "x"), session.diff())
        assertEquals(mapOf("a" to 1, "b" to true), session.cancel())
        assertEquals(mapOf("a" to 2, "c" to "x"), session.done())
    }

    @Test
    fun `typed codec round trips float as float`() {
        val values = mapOf<String, Any?>(
            "font" to 16.0f,
            "margin" to 16,
            "day" to 20000L,
            "on" to true,
            "name" to "دراسة | إجازة",
            "tags" to setOf("a", "ب")
        )
        val decoded = SettingValueCodec.decodeMap(SettingValueCodec.encodeMap(values))
        assertEquals(values, decoded)
        assertTrue(decoded["font"] is Float)
        assertTrue(decoded["margin"] is Int)
        assertTrue(decoded["day"] is Long)
    }

    @Test
    fun `profile snapshot and apply exclude item overrides and internal`() {
        val registry = registry()
        val current = mapOf<String, Any?>(
            "notes_line_spacing" to 1.8f,
            "page_override_color" to "#FF0000",
            "theme_night_dim" to true,
            "internal_marker" to true,
            "unregistered" to "x"
        )
        val profile = SettingsProfiles.snapshot(registry, "study", "Study", current)
        assertEquals(setOf("notes_line_spacing", "theme_night_dim"), profile.values.keys)
        val applied = SettingsProfiles.applyValues(registry, profile)
        assertFalse(applied.containsKey("page_override_color"))
        // Profile itself round-trips through its string form.
        val decoded = SettingsProfile.decodeAll(
            SettingsProfile.encodeAll(listOf(profile))
        )
        assertEquals(listOf(profile), decoded)
    }

    @Test
    fun `search finds by arabic label and hides internal`() {
        val registry = registry()
        assertEquals(
            listOf("notes_line_spacing"),
            registry.search("تباعد").map { it.key }
        )
        assertTrue(registry.search("marker").isEmpty())
        assertEquals(3, registry.visible().size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `duplicate key is rejected`() {
        registry().register(
            SettingDef(key = "theme_night_dim", labelEn = "x", labelAr = "x")
        )
    }
}
