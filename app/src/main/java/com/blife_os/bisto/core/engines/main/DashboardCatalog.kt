package com.blife_os.bisto.core.engines.main

/**
 * Dashboard widget catalog (G7): the registry of widget types a
 * dashboard page can hold. Adding a widget type means registering
 * a [WidgetDef], never editing the dashboard renderer. A placement
 * resolves to a widget by kind (+ section/action), sizes are the
 * slot's S/M/L, and consecutive small widgets pair into one row.
 * Pure Kotlin, like the rest of the Main engine.
 */
data class WidgetDef(
    val id: String,
    val kind: SlotKind,
    /** Section this widget is for, or "" for any/none. */
    val sectionId: String = "",
    val titleEn: String,
    val titleAr: String,
    val allowedSizes: Set<SlotSize> = setOf(SlotSize.S, SlotSize.M, SlotSize.L),
    val defaultSize: SlotSize = SlotSize.M
)

class WidgetCatalog {
    private val byId = LinkedHashMap<String, WidgetDef>()

    fun register(def: WidgetDef): WidgetCatalog {
        require(def.id.isNotBlank()) { "widget id must not be blank" }
        require(def.id !in byId) { "duplicate widget id: ${def.id}" }
        require(def.defaultSize in def.allowedSizes) {
            "default size must be allowed: ${def.id}"
        }
        require(MainRules.isAllowedSource(def.sectionId)) {
            "vault is never a dashboard widget"
        }
        byId[def.id] = def
        return this
    }

    fun registerAll(defs: Iterable<WidgetDef>): WidgetCatalog {
        defs.forEach { register(it) }
        return this
    }

    fun all(): List<WidgetDef> = byId.values.toList()

    fun byId(id: String): WidgetDef? = byId[id]

    /** Widget that renders a placement; null only for unknown sections. */
    fun forPlacement(placement: MainPlacement): WidgetDef? = when (placement.kind) {
        SlotKind.CLOCK -> byId["clock"]
        SlotKind.ACTION ->
            if (placement.config["actionId"] == "quick_actions") {
                byId["quick_actions"]
            } else byId["action"]
        SlotKind.SECTION -> byId["section:${placement.sectionId}"] ?: byId["section"]
        SlotKind.SAVED_VIEW -> byId["saved_view"]
        SlotKind.ITEM -> byId["item"]
        SlotKind.GROUP -> byId["group"]
        SlotKind.EMPTY -> byId["empty"]
    }
}

object DashboardWidgets {
    /** Section widgets with a live count / summary on the dashboard. */
    val SECTION_WIDGETS: List<Pair<String, Pair<String, String>>> = listOf(
        "tasks" to ("Tasks today" to "مهام النهاردة"),
        "notes" to ("Notes" to "الملاحظات"),
        "ideas" to ("Ideas" to "الأفكار"),
        "sheets" to ("Sheets" to "الجداول"),
        "works" to ("Works" to "الأعمال"),
        "people" to ("People" to "الأشخاص"),
        "roadmap" to ("Roadmaps" to "خرائط الطريق"),
        "habits" to ("Habits" to "العادات"),
        "memorization" to ("Memorization" to "الحفظ"),
        "ranking" to ("Ranking" to "الترتيب"),
        "important" to ("Important" to "المهم"),
        "debts" to ("Debts" to "الديون"),
        "pomodoro" to ("Focus" to "التركيز"),
        "goals" to ("Goals" to "الأهداف"),
        "review" to ("Review" to "المراجعة"),
        "expenses" to ("Expenses" to "المصروفات"),
        "sleep" to ("Sleep" to "النوم"),
        "time" to ("Time" to "الوقت"),
        "insights" to ("Insights" to "الرؤى"),
        "achievements" to ("Achievements" to "الإنجازات"),
        "connect" to ("Connect" to "الاتصال")
    )

    fun catalog(): WidgetCatalog {
        val catalog = WidgetCatalog()
        catalog.register(
            WidgetDef(
                "clock", SlotKind.CLOCK, titleEn = "Clock", titleAr = "ساعة",
                defaultSize = SlotSize.L
            )
        )
        catalog.register(
            WidgetDef(
                "quick_actions", SlotKind.ACTION,
                titleEn = "Quick actions", titleAr = "إجراءات سريعة",
                allowedSizes = setOf(SlotSize.M, SlotSize.L),
                defaultSize = SlotSize.L
            )
        )
        catalog.register(
            WidgetDef("action", SlotKind.ACTION, titleEn = "Action", titleAr = "إجراء")
        )
        SECTION_WIDGETS.forEach { (sectionId, titles) ->
            catalog.register(
                WidgetDef(
                    "section:$sectionId", SlotKind.SECTION, sectionId = sectionId,
                    titleEn = titles.first, titleAr = titles.second
                )
            )
        }
        catalog.register(
            WidgetDef("section", SlotKind.SECTION, titleEn = "Section", titleAr = "قسم")
        )
        catalog.register(
            WidgetDef(
                "item", SlotKind.ITEM, titleEn = "Item", titleAr = "عنصر",
                allowedSizes = setOf(SlotSize.S, SlotSize.M)
            )
        )
        catalog.register(
            WidgetDef(
                "saved_view", SlotKind.SAVED_VIEW,
                titleEn = "Saved view", titleAr = "عرض محفوظ"
            )
        )
        catalog.register(
            WidgetDef(
                "group", SlotKind.GROUP, titleEn = "Group", titleAr = "مجموعة",
                allowedSizes = setOf(SlotSize.M, SlotSize.L),
                defaultSize = SlotSize.L
            )
        )
        catalog.register(
            WidgetDef("empty", SlotKind.EMPTY, titleEn = "Empty", titleAr = "فاضي")
        )
        return catalog
    }

    /**
     * Row packing for the scrollable dashboard: consecutive S
     * widgets pair two to a row; M and L take a full row. Order is
     * never changed — packing only shares rows.
     */
    fun rows(placements: List<MainPlacement>): List<List<MainPlacement>> {
        val out = mutableListOf<List<MainPlacement>>()
        var i = 0
        while (i < placements.size) {
            val current = placements[i]
            val next = placements.getOrNull(i + 1)
            if (current.size == SlotSize.S && next?.size == SlotSize.S) {
                out += listOf(current, next)
                i += 2
            } else {
                out += listOf(current)
                i += 1
            }
        }
        return out
    }
}
