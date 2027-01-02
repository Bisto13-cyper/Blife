package com.blife_os.bisto.ui.shell

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.ui.graphics.vector.ImageVector
import com.blife_os.bisto.R
import com.blife_os.bisto.core.engines.sections.SectionCapability
import com.blife_os.bisto.core.engines.sections.SectionDef
import com.blife_os.bisto.core.engines.sections.SectionRegistry
import com.blife_os.bisto.ui.Routes

/** Stable section ids. Adding a section = one new id + one registration. */
object SectionIds {
    const val MAIN = "main"
    const val TASKS = "tasks"
    const val IDEAS = "ideas"
    const val SHEETS = "sheets"
    const val NOTES = "notes"
    const val WORKS = "works"
    const val PEOPLE = "people"
    const val ROADMAP = "roadmap"
    const val MEMORIZATION = "memorization"
    const val RANKING = "ranking"
    const val IMPORTANT = "important"
    const val DEBTS = "debts"
    const val CONNECT = "connect"
    const val BLOCKS = "blocks"
    const val HABITS = "habits"
    const val REVIEW = "review"
    const val VAULT = "vault"
    const val GOALS = "goals"
    const val POMODORO = "pomodoro"
    const val CLOCK = "clock"
    const val INSIGHTS = "insights"
    const val SLEEP = "sleep"
    const val EXPENSES = "expenses"
    const val ACHIEVEMENTS = "achievements"
    const val TIME = "time"
    const val SETTINGS = "settings"
    const val PROFILE = "profile"
    const val SEARCH = "search"
}

private val everywhere = setOf(
    SectionCapability.BOTTOM_SLOT,
    SectionCapability.SIDE_NAV,
    SectionCapability.MORE_ACTIONS,
    SectionCapability.MAIN_PLACEMENT
)

/**
 * Every section Blife has today, declared once (G1). Routes are the
 * existing [Routes]; nothing about behaviour changes here — the shell
 * simply starts reading its destinations from this registry instead of
 * hardcoding them. Core material icons only.
 */
val BlifeSectionRegistry: SectionRegistry = SectionRegistry().registerAll(
    listOf(
        SectionDef(
            id = SectionIds.MAIN, titleEn = "Main", titleAr = "الرئيسية",
            iconKey = "home", route = Routes.HOME, isMain = true, sortOrder = 0,
            capabilities = setOf(SectionCapability.MAIN_PLACEMENT, SectionCapability.BADGE)
        ),
        SectionDef(
            id = SectionIds.TASKS, titleEn = "Tasks", titleAr = "المهام",
            iconKey = "check", route = Routes.TODAY, openRoutePattern = "task/{id}",
            objectKinds = setOf("task"), sortOrder = 10,
            capabilities = everywhere + SectionCapability.GLOBAL_SEARCH +
                SectionCapability.COMMANDS + SectionCapability.BADGE,
            commandIds = listOf("task", "remind")
        ),
        SectionDef(
            id = SectionIds.IDEAS, titleEn = "Ideas", titleAr = "الأفكار",
            iconKey = "star", route = Routes.IDEAS, openRoutePattern = "idea/{id}",
            objectKinds = setOf("idea"), sortOrder = 20,
            capabilities = everywhere + SectionCapability.GLOBAL_SEARCH +
                SectionCapability.COMMANDS + SectionCapability.SETTINGS,
            commandIds = listOf("idea"), settingsSchemaId = "ideas"
        ),
        SectionDef(
            id = SectionIds.SHEETS, titleEn = "Sheets", titleAr = "الجداول",
            iconKey = "list", route = Routes.SHEETS, openRoutePattern = "sheet/{id}",
            objectKinds = setOf("sheet"), sortOrder = 30,
            capabilities = everywhere + SectionCapability.GLOBAL_SEARCH +
                SectionCapability.COMMANDS + SectionCapability.SETTINGS,
            commandIds = listOf("sheet"), settingsSchemaId = "sheets"
        ),
        SectionDef(
            id = SectionIds.NOTES, titleEn = "Notes", titleAr = "الملاحظات",
            iconKey = "edit", route = Routes.NOTES, openRoutePattern = "note/{id}",
            objectKinds = setOf("note", "quick_note"), sortOrder = 40,
            capabilities = everywhere + SectionCapability.GLOBAL_SEARCH +
                SectionCapability.COMMANDS + SectionCapability.SETTINGS,
            commandIds = listOf("note"), settingsSchemaId = "notes"
        ),
        SectionDef(
            id = SectionIds.WORKS, titleEn = "Works", titleAr = "الأعمال",
            iconKey = "person", route = Routes.PROJECTS, openRoutePattern = "project/{id}",
            objectKinds = setOf("project"), sortOrder = 50,
            capabilities = everywhere + SectionCapability.GLOBAL_SEARCH +
                SectionCapability.COMMANDS,
            commandIds = listOf("project")
        ),
        SectionDef(
            id = SectionIds.PEOPLE, titleEn = "People", titleAr = "الأشخاص",
            iconKey = "person", route = Routes.PEOPLE, openRoutePattern = "person/{id}",
            objectKinds = setOf("person"), sortOrder = 60,
            capabilities = everywhere + SectionCapability.GLOBAL_SEARCH +
                SectionCapability.COMMANDS + SectionCapability.SETTINGS,
            commandIds = listOf("person"), settingsSchemaId = "people"
        ),
        SectionDef(
            id = SectionIds.ROADMAP, titleEn = "Roadmaps", titleAr = "خرائط الطريق",
            iconKey = "date", route = Routes.ROADMAP, openRoutePattern = "roadmap/{id}",
            objectKinds = setOf("roadmap"), sortOrder = 70,
            capabilities = everywhere + SectionCapability.GLOBAL_SEARCH +
                SectionCapability.COMMANDS,
            commandIds = listOf("roadmap")
        ),
        SectionDef(
            id = SectionIds.MEMORIZATION, titleEn = "Memorization", titleAr = "الحفظ",
            iconKey = "star", route = Routes.MEMORIZATION, sortOrder = 80,
            capabilities = everywhere
        ),
        SectionDef(
            id = SectionIds.RANKING, titleEn = "Ranking", titleAr = "الترتيب",
            iconKey = "thumb", route = Routes.RANKING, sortOrder = 90,
            capabilities = everywhere
        ),
        SectionDef(
            id = SectionIds.IMPORTANT, titleEn = "Important", titleAr = "المهم",
            iconKey = "info", route = Routes.IMPORTANT, sortOrder = 100,
            capabilities = everywhere
        ),
        SectionDef(
            id = SectionIds.DEBTS, titleEn = "Debts", titleAr = "الديون",
            iconKey = "cart", route = Routes.DEBTS, sortOrder = 110,
            capabilities = everywhere
        ),
        SectionDef(
            id = SectionIds.CONNECT, titleEn = "Connect", titleAr = "الاتصال",
            iconKey = "share", route = Routes.CONNECT, sortOrder = 120,
            capabilities = everywhere
        ),
        SectionDef(
            id = SectionIds.HABITS, titleEn = "Habits", titleAr = "العادات",
            iconKey = "check", route = Routes.HABITS, sortOrder = 130,
            capabilities = everywhere
        ),
        SectionDef(
            id = SectionIds.GOALS, titleEn = "Goals", titleAr = "الأهداف",
            iconKey = "star", route = Routes.GOALS, sortOrder = 140,
            capabilities = everywhere
        ),
        SectionDef(
            id = SectionIds.REVIEW, titleEn = "Review", titleAr = "المراجعة",
            iconKey = "date", route = Routes.REVIEW, sortOrder = 150,
            capabilities = everywhere
        ),
        SectionDef(
            id = SectionIds.POMODORO, titleEn = "Focus", titleAr = "التركيز",
            iconKey = "play", route = Routes.POMODORO, sortOrder = 160,
            capabilities = everywhere + SectionCapability.COMMANDS,
            commandIds = listOf("focus")
        ),
        SectionDef(
            id = SectionIds.CLOCK, titleEn = "Clock", titleAr = "الساعة",
            iconKey = "clock", route = Routes.CLOCK, sortOrder = 165,
            capabilities = everywhere + SectionCapability.COMMANDS +
                SectionCapability.BADGE + SectionCapability.SETTINGS,
            commandIds = listOf("alarm", "timer", "stopwatch"),
            settingsSchemaId = "clock"
        ),
        SectionDef(
            id = SectionIds.TIME, titleEn = "Time", titleAr = "الوقت",
            iconKey = "date", route = Routes.TIME, sortOrder = 170,
            capabilities = everywhere
        ),
        SectionDef(
            id = SectionIds.SLEEP, titleEn = "Sleep", titleAr = "النوم",
            iconKey = "star", route = Routes.SLEEP, sortOrder = 180,
            capabilities = everywhere
        ),
        SectionDef(
            id = SectionIds.EXPENSES, titleEn = "Expenses", titleAr = "المصروفات",
            iconKey = "cart", route = Routes.EXPENSES, sortOrder = 190,
            capabilities = everywhere
        ),
        SectionDef(
            id = SectionIds.ACHIEVEMENTS, titleEn = "Achievements", titleAr = "الإنجازات",
            iconKey = "thumb", route = Routes.ACHIEVEMENTS, openRoutePattern = null,
            objectKinds = setOf("achievement"), sortOrder = 200,
            capabilities = everywhere + SectionCapability.GLOBAL_SEARCH
        ),
        SectionDef(
            id = SectionIds.INSIGHTS, titleEn = "Insights", titleAr = "الرؤى",
            iconKey = "info", route = Routes.INSIGHTS, sortOrder = 210,
            capabilities = everywhere
        ),
        SectionDef(
            id = SectionIds.VAULT, titleEn = "Vault", titleAr = "الخزنة",
            iconKey = "lock", route = Routes.VAULT, sortOrder = 220,
            // Vault content is never in global search or on Main by default.
            capabilities = setOf(
                SectionCapability.SIDE_NAV, SectionCapability.MORE_ACTIONS
            )
        ),
        SectionDef(
            id = SectionIds.BLOCKS, titleEn = "All sections", titleAr = "كل الأقسام",
            iconKey = "list", route = Routes.BLOCKS, sortOrder = 230,
            capabilities = setOf(SectionCapability.SIDE_NAV, SectionCapability.MORE_ACTIONS)
        ),
        SectionDef(
            id = SectionIds.SETTINGS, titleEn = "Settings", titleAr = "الإعدادات",
            iconKey = "settings", route = Routes.SETTINGS, sortOrder = 240,
            capabilities = setOf(
                SectionCapability.SIDE_NAV, SectionCapability.MORE_ACTIONS,
                SectionCapability.SETTINGS, SectionCapability.COMMANDS
            ),
            commandIds = listOf("settings"), settingsSchemaId = "app"
        ),
        SectionDef(
            id = SectionIds.PROFILE, titleEn = "Profile", titleAr = "الملف الشخصي",
            iconKey = "account", route = Routes.PROFILE, sortOrder = 250,
            capabilities = setOf(SectionCapability.SIDE_NAV, SectionCapability.MORE_ACTIONS)
        ),
        SectionDef(
            id = SectionIds.SEARCH, titleEn = "Search", titleAr = "البحث",
            iconKey = "search", route = Routes.SEARCH, sortOrder = 260,
            capabilities = setOf(SectionCapability.COMMANDS),
            commandIds = listOf("open")
        )
    )
)

/** Icon for a section; unknown keys fall back, never crash. */
fun sectionIcon(def: SectionDef): ImageVector = when (def.iconKey) {
    "check" -> Icons.Filled.CheckCircle
    "star" -> Icons.Filled.Star
    "list" -> Icons.Filled.List
    "edit" -> Icons.Filled.Edit
    "person" -> Icons.Filled.Person
    "date" -> Icons.Filled.DateRange
    "share" -> Icons.Filled.Share
    "cart" -> Icons.Filled.ShoppingCart
    "thumb" -> Icons.Filled.ThumbUp
    "info" -> Icons.Filled.Info
    "lock" -> Icons.Filled.Lock
    "play" -> Icons.Filled.PlayArrow
    "clock" -> Icons.Filled.DateRange
    "settings" -> Icons.Filled.Settings
    "account" -> Icons.Filled.AccountCircle
    "search" -> Icons.Filled.Search
    else -> Icons.Filled.List
}

/** Localized label resource for a section, reusing existing strings. */
@StringRes
fun sectionLabelRes(def: SectionDef): Int = when (def.id) {
    SectionIds.MAIN -> R.string.nav_main
    SectionIds.TASKS -> R.string.nav_tasks
    SectionIds.IDEAS -> R.string.nav_ideas
    SectionIds.SHEETS -> R.string.nav_sheets
    SectionIds.NOTES -> R.string.nav_notes
    SectionIds.WORKS -> R.string.nav_works
    SectionIds.PEOPLE -> R.string.side_people
    SectionIds.ROADMAP -> R.string.side_roadmap
    SectionIds.MEMORIZATION -> R.string.side_memorization
    SectionIds.RANKING -> R.string.side_ranking
    SectionIds.IMPORTANT -> R.string.side_important
    SectionIds.DEBTS -> R.string.side_debts
    SectionIds.CONNECT -> R.string.side_connect
    SectionIds.BLOCKS -> R.string.side_more
    SectionIds.HABITS -> R.string.habits_title
    SectionIds.GOALS -> R.string.ideas_goals
    SectionIds.REVIEW -> R.string.review_title
    SectionIds.POMODORO -> R.string.pomodoro_title
    SectionIds.CLOCK -> R.string.clock_title
    SectionIds.TIME -> R.string.time_title
    SectionIds.SLEEP -> R.string.sleep_title
    SectionIds.EXPENSES -> R.string.expenses_title
    SectionIds.ACHIEVEMENTS -> R.string.achievements_title
    SectionIds.INSIGHTS -> R.string.insights_title
    SectionIds.VAULT -> R.string.vault_title
    SectionIds.SETTINGS -> R.string.side_general_settings
    SectionIds.PROFILE -> R.string.side_profile
    SectionIds.SEARCH -> R.string.nav_search
    else -> R.string.nav_main
}

/** Sections that belong in More, registry order (new sections land here). */
fun moreEligibleIds(): List<String> = BlifeSectionRegistry
    .withCapability(SectionCapability.MORE_ACTIONS).map { it.id }

/** First-launch navigation: today's four tabs around Main, everything else in More/side. */
fun defaultNavigationConfig(): com.blife_os.bisto.core.engines.navigation.NavigationConfig {
    val slots = listOf(SectionIds.IDEAS, SectionIds.SHEETS, SectionIds.NOTES, SectionIds.WORKS)
    val rest = BlifeSectionRegistry.all()
        .filter { !it.isMain && it.id !in slots && it.id != SectionIds.SEARCH }
        .map { it.id }
    return com.blife_os.bisto.core.engines.navigation.NavigationConfig(
        slots = slots,
        moreEntries = rest,
        sideEntries = listOf(
            SectionIds.SETTINGS, SectionIds.PROFILE, SectionIds.PEOPLE,
            SectionIds.BLOCKS, SectionIds.ROADMAP, SectionIds.CONNECT,
            SectionIds.MEMORIZATION, SectionIds.RANKING,
            SectionIds.IMPORTANT, SectionIds.DEBTS
        ),
        sideEnabled = true,
        startSectionId = SectionIds.MAIN
    )
}

/** Simple-edit presets; applying one never removes full manual editing. */
fun navigationPresets(): List<com.blife_os.bisto.core.engines.navigation.NavPreset> {
    val base = defaultNavigationConfig()
    fun preset(
        id: String, en: String, ar: String, slots: List<String?>,
        mode: com.blife_os.bisto.core.engines.navigation.NavMode =
            com.blife_os.bisto.core.engines.navigation.NavMode.MAIN_PLUS_4
    ) = com.blife_os.bisto.core.engines.navigation.NavPreset(
        id, en, ar, base.copy(slots = slots, mode = mode)
    )
    return listOf(
        preset("classic", "Classic", "الكلاسيكي",
            listOf(SectionIds.IDEAS, SectionIds.SHEETS, SectionIds.NOTES, SectionIds.WORKS)),
        preset("focus", "Focus", "التركيز",
            listOf(SectionIds.TASKS, SectionIds.NOTES, SectionIds.POMODORO, SectionIds.HABITS)),
        preset("study", "Study", "المذاكرة",
            listOf(SectionIds.NOTES, SectionIds.SHEETS, SectionIds.MEMORIZATION, SectionIds.ROADMAP)),
        preset("people", "People & work", "الناس والعمل",
            listOf(SectionIds.PEOPLE, SectionIds.WORKS, SectionIds.DEBTS, SectionIds.ROADMAP)),
        preset("more", "Main + 3 + More", "الرئيسية + ٣ + المزيد",
            listOf(SectionIds.IDEAS, SectionIds.NOTES, SectionIds.TASKS, SectionIds.WORKS),
            com.blife_os.bisto.core.engines.navigation.NavMode.MAIN_PLUS_3_MORE)
    )
}
