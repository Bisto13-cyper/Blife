package com.blife_os.bisto.core.engines.main

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The Main shapes (phone-feedback round, item 5; House round 3): the
 * exact designs from the approved web prototypes
 * (House×5 / Orbit×10 / Dashboard×10),
 * now selectable in Main settings. A shape is organization only —
 * never colours (colours follow the user's rules) and never data:
 * every shape renders the same placements of the same page, so
 * switching shape loses nothing and needs no migration.
 *
 * The chosen shape id lives in the workspace config
 * ([MainSettings.SHAPE]); the workspace row is already covered by
 * whole-database backup and by the layout export codec, so the
 * selection is backed up with no new store and no schema change.
 * Applying a shape also sets the page mode to the shape's mode —
 * before this round the mode was buried in a page dialog and every
 * preset/builder page was created as Dashboard, which is why the
 * other types appeared to "open dashboard".
 *
 * Pure Kotlin: no Android, no Compose.
 */
data class MainShape(
    val id: String,
    val mode: MainLayoutMode,
    val nameEn: String,
    val nameAr: String,
    val descEn: String,
    val descAr: String
)

object MainShapes {

    val ALL: List<MainShape> = listOf(
        // ---- House (round 3): five dwellings over one place list ----
        MainShape(
            "house-cottage", MainLayoutMode.HOUSE,
            "Gable cottage", "بيت بجملون",
            "A pitched roof and four places; the first dwelling.",
            "سقف جملون و٤ أماكن، البيت الأول."
        ),
        MainShape(
            "house-building", MainLayoutMode.HOUSE,
            "Stacked building", "عمارة متعددة الأدوار",
            "Three floors, two places on each, entrance below.",
            "٣ أدوار وفوق كل دور مكانين ومدخل تحت."
        ),
        MainShape(
            "house-court", MainLayoutMode.HOUSE,
            "Courtyard house", "بيت بفناء",
            "Places around an open court in the middle.",
            "أماكن حوالين فناء مفتوح في النص."
        ),
        MainShape(
            "house-villa", MainLayoutMode.HOUSE,
            "Long villa", "فيلا طويلة",
            "One long wing with a side annex.",
            "جناح طويل وملحق جانبي."
        ),
        MainShape(
            "house-tower", MainLayoutMode.HOUSE,
            "Narrow tower", "برج ضيق",
            "Four places stacked on a narrow plot.",
            "٤ أماكن فوق بعض في أرض ضيقة."
        ),

        // ---- Orbit (prototype js/orbit.js, same order and names) ----
        MainShape(
            "orbit-solar", MainLayoutMode.ORBIT,
            "Solar System", "المجموعة الشمسية",
            "Concentric rings around the centre, groups as clusters.",
            "٣ حلقات بالمجموعات حول المركز."
        ),
        MainShape(
            "orbit-priority", MainLayoutMode.ORBIT,
            "Priority Rings", "مدارات الأولوية",
            "Closest to the centre means most alive today.",
            "الأقرب = الأكثر استخداماً اليوم."
        ),
        MainShape(
            "orbit-constellation", MainLayoutMode.ORBIT,
            "Constellation", "الكوكبة",
            "Stars scattered in the sky, joined by lines.",
            "نجوم وخطوط ربط."
        ),
        MainShape(
            "orbit-atom", MainLayoutMode.ORBIT,
            "Atom", "الذرة",
            "Tilted elliptical orbits crossing at the nucleus.",
            "مدارات إهليجية مائلة."
        ),
        MainShape(
            "orbit-clock", MainLayoutMode.ORBIT,
            "Clock Orbit", "مدار الساعة",
            "Sections on the hour marks, a real clock in the middle.",
            "الأقسام على مواضع الساعات وساعة حقيقية في النص."
        ),
        MainShape(
            "orbit-spiral", MainLayoutMode.ORBIT,
            "Spiral Galaxy", "المجرّة الحلزونية",
            "A golden-angle spiral out from the centre.",
            "حلزون يخرج من المركز."
        ),
        MainShape(
            "orbit-clusters", MainLayoutMode.ORBIT,
            "Clusters", "العناقيد",
            "Three small systems, each with its own centre.",
            "٣ أنظمة صغيرة لكل واحد مركز."
        ),
        MainShape(
            "orbit-carousel", MainLayoutMode.ORBIT,
            "Carousel Orbit", "الكاروسيل المداري",
            "One big planet in front, the rest in an arc behind.",
            "كوكب كبير قدام والباقي قوس."
        ),
        MainShape(
            "orbit-gravity", MainLayoutMode.ORBIT,
            "Gravity Wells", "آبار الجاذبية",
            "Size and closeness follow importance.",
            "الحجم والقرب بالأهمية."
        ),
        MainShape(
            "orbit-timeline", MainLayoutMode.ORBIT,
            "Timeline Orbit", "مدار اليوم",
            "A sunrise-to-night arc; each section at its hour.",
            "قوس شروق→ليل وكل قسم في وقته."
        ),

        // ---- Dashboard (prototype js/dashboard.js, same order) ----
        MainShape(
            "dash-bento", MainLayoutMode.DASHBOARD,
            "Bento Grid", "شبكة بينتو",
            "A two-column bento grid, big widgets span wide.",
            "شبكة عمودين والكبير يمتد بعرضها."
        ),
        MainShape(
            "dash-today-focus", MainLayoutMode.DASHBOARD,
            "Today Focus", "تركيز اليوم",
            "Today's hero first, then everything else in one column.",
            "بطل اليوم أولاً وبعده الباقي في عمود واحد."
        ),
        MainShape(
            "dash-life-areas", MainLayoutMode.DASHBOARD,
            "Life Areas Columns", "أعمدة مجالات الحياة",
            "Life areas side by side as columns.",
            "مجالات الحياة أعمدة جنب بعض."
        ),
        MainShape(
            "dash-minimal-list", MainLayoutMode.DASHBOARD,
            "Minimal List", "قائمة بسيطة",
            "One quiet list, nothing else.",
            "قائمة واحدة هادئة وبس."
        ),
        MainShape(
            "dash-masonry", MainLayoutMode.DASHBOARD,
            "Masonry Cards", "فسيفساء البطاقات",
            "Cards packed into two staggered columns.",
            "بطاقات متراصة في عمودين متعرجين."
        ),
        MainShape(
            "dash-command-center", MainLayoutMode.DASHBOARD,
            "Command Center", "مركز القيادة",
            "A KPI strip over a dense control grid.",
            "شريط مؤشرات فوق شبكة تحكم كثيفة."
        ),
        MainShape(
            "dash-weekly-planner", MainLayoutMode.DASHBOARD,
            "Weekly Planner", "مخطط الأسبوع",
            "The week across the top, the page under it.",
            "الأسبوع فوق والصفحة تحته."
        ),
        MainShape(
            "dash-calm-column", MainLayoutMode.DASHBOARD,
            "Calm Single Column", "عمود هادئ",
            "One spacious column, generous air between cards.",
            "عمود واحد واسع وهواء كتير بين البطاقات."
        ),
        MainShape(
            "dash-split-duo", MainLayoutMode.DASHBOARD,
            "Split Duo", "النصفان",
            "The page split into two halves.",
            "الصفحة مقسومة نصفين."
        ),
        MainShape(
            "dash-timeline-feed", MainLayoutMode.DASHBOARD,
            "Timeline Feed", "الخط الزمني",
            "A feed hanging on a timeline rail.",
            "خلاصة معلقة على خط زمني."
        )
    )

    fun byId(id: String?): MainShape? = ALL.firstOrNull { it.id == id }

    fun forMode(mode: MainLayoutMode): List<MainShape> =
        ALL.filter { it.mode == mode }

    /** The shape a mode opens with before the user chooses one. */
    fun defaultFor(mode: MainLayoutMode): MainShape = when (mode) {
        MainLayoutMode.HOUSE -> byId("house-cottage")!!
        MainLayoutMode.ORBIT -> byId("orbit-solar")!!
        MainLayoutMode.DASHBOARD -> byId("dash-bento")!!
    }

    /**
     * The shape a page actually renders: its stored shape when it
     * agrees with the page mode, otherwise the mode's default. A
     * stored shape of another mode (old data, hand-edited import)
     * never forces a dashboard fallback — the mode wins.
     */
    fun resolve(workspace: MainWorkspace): MainShape {
        val stored = byId(workspace.config[MainSettings.SHAPE])
        return if (stored != null && stored.mode == workspace.mode) stored
        else defaultFor(workspace.mode)
    }

    /**
     * Apply [shape] to a page: mode follows the shape, the shape id
     * is stored in page config, and a room shape also selects its
     * matching shell (the shell picker in settings can still
     * override it afterwards). Placements are untouched.
     */
    fun applyTo(workspace: MainWorkspace, shape: MainShape): MainWorkspace {
        var config = workspace.config + (MainSettings.SHAPE to shape.id)
        roomShellFor(shape.id)?.let { shell ->
            config = config + (MainSettings.ROOM_SHELL to shell)
        }
        return workspace.copy(mode = shape.mode, config = config)
    }

    /**
     * RoomShell name a shape opens with; null for everything else.
     * The House draws its own shell per dwelling, so a house shape
     * carries no shell name — the old RoomShell pref on a page that
     * came from Room is simply unused, never rewritten.
     */
    fun roomShellFor(shapeId: String): String? = null

    /**
     * Where the [index]-th of [count] room objects stands in a room
     * shape, as relative (x, z) in 0..1 (z: 0 = back wall,
     * 1 = front). Only a default: a placement the user dragged
     * (saved roomX/roomZ) keeps its spot in every shape, and the
     * settings "reset positions" row clears those saves.
     */
    fun roomPosition(shapeId: String, index: Int, count: Int): Pair<Double, Double> {
        val n = count.coerceAtLeast(1)
        val i = index.coerceIn(0, n - 1)
        fun step(base: Double, from: Double, countInLine: Int): Double =
            if (countInLine <= 1) base
            else minOf(base, (0.92 - from) / (countInLine - 1))
        fun grid(cols: Int, x0: Double, x1: Double, z0: Double, dz: Double) =
            run {
                val col = i % cols
                val row = i / cols
                val rows = (n + cols - 1) / cols
                val x = if (cols == 1) (x0 + x1) / 2
                else x0 + (x1 - x0) * col / (cols - 1)
                x to (z0 + row * step(dz, z0, rows)).coerceAtMost(0.92)
            }
        val cells = HouseCells.forShape(shapeId)
        return when {
            // A place sits in its cell of the dwelling. Places past
            // the last cell wait below the fold (design: "the rest
            // wait below the fold and appear when you pick a bigger
            // shape") — they are still listed and still open.
            cells.isNotEmpty() -> {
                if (i < cells.size) {
                    val c = cells[i]
                    (c.cx / HouseCells.W).toDouble() to
                        (c.cy / HouseCells.H).toDouble()
                } else {
                    val over = i - cells.size
                    (0.5 + ((over % 3) - 1) * 0.22) to
                        (0.90 + (over / 3) * 0.02).coerceAtMost(0.96)
                }
            }
            else -> grid(
                when {
                    n <= 4 -> 2
                    n <= 9 -> 3
                    else -> 4
                },
                0.16, 0.84, 0.30, 0.24
            )
        }.let { (x, z) -> x.coerceIn(0.04, 0.96) to z.coerceIn(0.04, 0.96) }
    }

    /** Nothing hangs on a wall in the House: every place is a room. */
    fun roomOnWall(shapeId: String, index: Int, count: Int): Boolean = false

    /**
     * Sections a page is missing, for the populate mechanism: a
     * shape applied to a page with no section slots (a fresh empty
     * page, or only clock/quick-action/empty slots — the sparse
     * Orbit from the phone screenshot) fills it with every
     * Main-eligible section not already placed, so every renderer
     * opens populated. Pages that already hold sections are never
     * touched by applying a shape; the settings "add all sections"
     * row is the explicit way to fill those.
     */
    fun missingSections(
        layout: MainLayout,
        eligibleSectionIds: List<String>
    ): List<String> {
        val placed = layout.placements
            .filter {
                it.kind == SlotKind.SECTION || it.kind == SlotKind.SAVED_VIEW
            }
            .map { it.sectionId }.toSet()
        return eligibleSectionIds.filter { it !in placed }
    }

    /** A page with no section/item/group slot renders sparse. */
    fun needsPopulating(layout: MainLayout): Boolean =
        layout.placements.none {
            it.kind == SlotKind.SECTION || it.kind == SlotKind.ITEM ||
                it.kind == SlotKind.GROUP || it.kind == SlotKind.SAVED_VIEW
        }
}


/**
 * One place's room inside a dwelling, in the design's 250 x 190
 * drawing units (round 3, `HOUSE_CELLS` in the prototype). The same
 * table drives the drawing and the default spot of every placement,
 * so a place sits exactly where the box is drawn.
 */
data class HouseCell(val x: Float, val y: Float, val w: Float, val h: Float) {
    val cx: Float get() = x + w / 2f
    val cy: Float get() = y + h / 2f
}

object HouseCells {
    const val W = 250f
    const val H = 190f

    val byKind: Map<String, List<HouseCell>> = mapOf(
        "cottage" to listOf(
            HouseCell(40f, 84f, 74f, 42f), HouseCell(118f, 84f, 74f, 42f),
            HouseCell(40f, 128f, 74f, 40f), HouseCell(118f, 128f, 74f, 40f)
        ),
        "building" to listOf(
            HouseCell(40f, 44f, 74f, 32f), HouseCell(118f, 44f, 74f, 32f),
            HouseCell(40f, 80f, 74f, 32f), HouseCell(118f, 80f, 74f, 32f),
            HouseCell(40f, 116f, 74f, 32f), HouseCell(118f, 116f, 74f, 32f)
        ),
        "court" to listOf(
            HouseCell(40f, 44f, 152f, 34f), HouseCell(40f, 82f, 44f, 50f),
            HouseCell(148f, 82f, 44f, 50f), HouseCell(40f, 136f, 152f, 32f)
        ),
        "villa" to listOf(
            HouseCell(40f, 84f, 74f, 44f), HouseCell(118f, 84f, 74f, 44f),
            HouseCell(196f, 92f, 40f, 36f), HouseCell(40f, 132f, 74f, 36f),
            HouseCell(118f, 132f, 74f, 36f)
        ),
        "tower" to listOf(
            HouseCell(76f, 34f, 98f, 30f), HouseCell(76f, 68f, 98f, 30f),
            HouseCell(76f, 102f, 98f, 30f), HouseCell(76f, 136f, 98f, 30f)
        )
    )

    /** "cottage" | "building" | "court" | "villa" | "tower". */
    fun kindOf(shapeId: String): String =
        when (shapeId) {
            "house-building" -> "building"
            "house-court" -> "court"
            "house-villa" -> "villa"
            "house-tower" -> "tower"
            else -> "cottage"
        }

    /** The cells of a shape; empty for a non-house shape. */
    fun forShape(shapeId: String): List<HouseCell> =
        if (shapeId.startsWith("house-")) {
            byKind[kindOf(shapeId)] ?: emptyList()
        } else {
            emptyList()
        }

    /** How many places this dwelling shows; the rest wait below. */
    fun capacity(shapeId: String): Int = forShape(shapeId).size
}
