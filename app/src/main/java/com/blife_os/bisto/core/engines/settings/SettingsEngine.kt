package com.blife_os.bisto.core.engines.settings

import java.util.Base64

/**
 * Settings engine (G4): declarative schema for every setting, so
 * rendering, search, backup coverage, sessions and profiles are
 * generated from one registry instead of hand-maintained lists.
 * Storage does not move: values stay in the existing preferences
 * store under their existing keys — this engine describes and
 * resolves them, it does not re-home them. No data loss by design.
 *
 * Levels (settled): APP → SECTION → GROUP → ITEM/PAGE. Changing a
 * default never overwrites an override; reset returns to inherited.
 * Control names are main.md §7.4 verbatim.
 */
enum class SettingLevel { APP, SECTION, GROUP, ITEM }

enum class SettingType { BOOLEAN, CHOICE, NUMBER, COLOR, TEXT, OBJECT }

enum class SettingControl {
    LIST, FLOATED_LIST, POP_UP, FULL_SCREEN, SLIDER, TEXT_BLOCK, SWITCH, TEXT_FIELD
}

data class SettingDef(
    val key: String,
    val labelEn: String,
    val labelAr: String,
    val descriptionEn: String = "",
    val descriptionAr: String = "",
    val type: SettingType = SettingType.TEXT,
    val defaultValue: Any? = null,
    val options: List<String> = emptyList(),
    val min: Double? = null,
    val max: Double? = null,
    val level: SettingLevel = SettingLevel.APP,
    /** Owning section id for SECTION level and below. */
    val sectionId: String? = null,
    val category: String = "general",
    val control: SettingControl = SettingControl.LIST,
    /** Key of a boolean setting that must be on for this to show. */
    val visibleWhenKey: String? = null,
    /** Internal bookkeeping keys: registered for backup, never shown. */
    val internal: Boolean = false
) {
    /** Validates/clamps a candidate value; null means "clear override". */
    fun coerce(value: Any?): Any? {
        if (value == null) return null
        return when (type) {
            SettingType.BOOLEAN -> value as? Boolean ?: defaultValue
            SettingType.NUMBER -> {
                val number = (value as? Number)?.toDouble()
                    ?: value.toString().toDoubleOrNull() ?: return defaultValue
                number.coerceIn(min ?: number, max ?: number)
            }
            SettingType.CHOICE ->
                value.toString().takeIf { options.isEmpty() || it in options }
                    ?: defaultValue
            else -> value.toString()
        }
    }
}

class SettingsRegistry {
    private val byKey = LinkedHashMap<String, SettingDef>()

    fun register(def: SettingDef): SettingsRegistry {
        require(def.key.isNotBlank()) { "setting key must not be blank" }
        require(def.key !in byKey) { "duplicate setting key: ${def.key}" }
        byKey[def.key] = def
        return this
    }

    fun registerAll(defs: Iterable<SettingDef>): SettingsRegistry {
        defs.forEach { register(it) }
        return this
    }

    fun all(): List<SettingDef> = byKey.values.toList()
    fun byKey(key: String): SettingDef? = byKey[key]
    fun visible(): List<SettingDef> = all().filter { !it.internal }
    fun byCategory(category: String): List<SettingDef> =
        visible().filter { it.category == category }
    fun categories(): List<String> = visible().map { it.category }.distinct()

    /** Settings search (distinct from section Filter): label/key match. */
    fun search(query: String): List<SettingDef> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return visible()
        return visible().filter {
            it.key.lowercase().contains(q) ||
                it.labelEn.lowercase().contains(q) ||
                it.labelAr.contains(query.trim()) ||
                it.category.lowercase().contains(q)
        }
    }

    fun isVisible(def: SettingDef, values: Map<String, Any?>): Boolean {
        if (def.internal) return false
        val gate = def.visibleWhenKey ?: return true
        return values[gate] == true
    }
}

/**
 * Precedence resolution: ITEM override → GROUP → SECTION → APP value →
 * schema default. A level that has no value inherits; reset = remove
 * that level's value.
 */
object SettingsResolver {
    fun resolve(
        def: SettingDef,
        app: Map<String, Any?> = emptyMap(),
        section: Map<String, Any?> = emptyMap(),
        group: Map<String, Any?> = emptyMap(),
        item: Map<String, Any?> = emptyMap()
    ): Any? {
        for (level in listOf(item, group, section, app)) {
            if (level.containsKey(def.key)) {
                return def.coerce(level[def.key]) ?: def.defaultValue
            }
        }
        return def.defaultValue
    }

    /** Which level supplies the effective value, for "inherited" labels. */
    fun sourceLevel(
        def: SettingDef,
        app: Map<String, Any?> = emptyMap(),
        section: Map<String, Any?> = emptyMap(),
        group: Map<String, Any?> = emptyMap(),
        item: Map<String, Any?> = emptyMap()
    ): SettingLevel? = when {
        item.containsKey(def.key) -> SettingLevel.ITEM
        group.containsKey(def.key) -> SettingLevel.GROUP
        section.containsKey(def.key) -> SettingLevel.SECTION
        app.containsKey(def.key) -> SettingLevel.APP
        else -> null
    }
}

/**
 * Done/Cancel editing session: changes are staged, Done commits the
 * diff, Cancel restores exactly the opening values.
 */
class SettingsSession(opening: Map<String, Any?>) {
    private val openingValues = opening.toMap()
    private val staged = opening.toMutableMap()

    fun set(key: String, value: Any?) {
        if (value == null) staged.remove(key) else staged[key] = value
    }

    fun get(key: String): Any? = staged[key]
    fun isDirty(): Boolean = staged != openingValues

    /** Keys changed vs opening, with their new values (null = removed). */
    fun diff(): Map<String, Any?> {
        val keys = openingValues.keys + staged.keys
        return keys.filter { openingValues[it] != staged[it] }
            .associateWith { staged[it] }
    }

    fun cancel(): Map<String, Any?> = openingValues
    fun done(): Map<String, Any?> = staged.toMap()
}

/**
 * Typed value codec for profiles/backup: Float stays Float, Int stays
 * Int, Long stays Long (the restore crash-loop lesson). Integral
 * floats round-trip as Float, never silently as Int.
 */
object SettingValueCodec {
    fun encode(value: Any?): String = when (value) {
        null -> "n:"
        is Boolean -> "b:$value"
        is Int -> "i:$value"
        is Long -> "l:$value"
        is Float -> "f:$value"
        is Double -> "d:$value"
        is String -> "s:" + Base64.getUrlEncoder().withoutPadding()
            .encodeToString(value.toByteArray(Charsets.UTF_8))
        is Set<*> -> "t:" + value.filterIsInstance<String>().joinToString(",") {
            Base64.getUrlEncoder().withoutPadding()
                .encodeToString(it.toByteArray(Charsets.UTF_8))
        }
        else -> "s:" + Base64.getUrlEncoder().withoutPadding()
            .encodeToString(value.toString().toByteArray(Charsets.UTF_8))
    }

    fun decode(raw: String): Any? {
        val body = raw.drop(2)
        return when (raw.take(2)) {
            "b:" -> body.toBooleanStrictOrNull()
            "i:" -> body.toIntOrNull()
            "l:" -> body.toLongOrNull()
            "f:" -> body.toFloatOrNull()
            "d:" -> body.toDoubleOrNull()
            "t:" -> if (body.isEmpty()) emptySet<String>() else body.split(",")
                .map { String(Base64.getUrlDecoder().decode(it), Charsets.UTF_8) }
                .toSet()
            "s:" -> runCatching {
                String(Base64.getUrlDecoder().decode(body), Charsets.UTF_8)
            }.getOrNull()
            else -> null
        }
    }

    fun encodeMap(values: Map<String, Any?>): String =
        values.entries.joinToString(";") { (k, v) -> "$k=${encode(v)}" }

    fun decodeMap(raw: String?): Map<String, Any?> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(";").mapNotNull { entry ->
            val eq = entry.indexOf('=')
            if (eq <= 0) null
            else entry.substring(0, eq) to decode(entry.substring(eq + 1))
        }.toMap()
    }
}

/**
 * A settings profile (idea G10): a named snapshot of app/section-level
 * values applied in one tap (Study / Vacation). Applying a profile
 * never touches item/page overrides — those keys are excluded when
 * the snapshot is taken and when it is applied.
 */
data class SettingsProfile(
    val id: String,
    val name: String,
    val values: Map<String, Any?>
) {
    fun encode(): String =
        id + "|" + Base64.getUrlEncoder().withoutPadding()
            .encodeToString(name.toByteArray(Charsets.UTF_8)) +
            "|" + SettingValueCodec.encodeMap(values)

    companion object {
        fun decode(raw: String): SettingsProfile? {
            val parts = raw.split("|", limit = 3)
            if (parts.size < 3) return null
            return runCatching {
                SettingsProfile(
                    id = parts[0],
                    name = String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8),
                    values = SettingValueCodec.decodeMap(parts[2])
                )
            }.getOrNull()
        }

        fun encodeAll(profiles: List<SettingsProfile>): String =
            profiles.joinToString("\n") { it.encode() }

        fun decodeAll(raw: String?): List<SettingsProfile> =
            raw.orEmpty().lines().mapNotNull { decode(it.trim()) }
    }
}

object SettingsProfiles {
    /** Keys a profile may carry: registered, visible, not item-level. */
    fun profileKeys(registry: SettingsRegistry): Set<String> =
        registry.all()
            .filter { !it.internal && it.level != SettingLevel.ITEM }
            .map { it.key }
            .toSet()

    fun snapshot(
        registry: SettingsRegistry,
        id: String,
        name: String,
        current: Map<String, Any?>
    ): SettingsProfile {
        val allowed = profileKeys(registry)
        return SettingsProfile(id, name, current.filterKeys { it in allowed })
    }

    /** Values to write when applying; item overrides are never included. */
    fun applyValues(
        registry: SettingsRegistry,
        profile: SettingsProfile
    ): Map<String, Any?> {
        val allowed = profileKeys(registry)
        return profile.values.filterKeys { it in allowed }
    }
}
