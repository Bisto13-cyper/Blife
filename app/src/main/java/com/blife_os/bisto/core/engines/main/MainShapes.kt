package com.blife_os.bisto.core.engines.main

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The 30 Main shapes (phone-feedback round, item 5): the exact
 * designs from the approved web prototype
 * (`blife-main-tab-designs/`, Room×10 / Orbit×10 / Dashboard×10),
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
        // ---- Room (prototype js/room.js, same order and names) ----
        MainShape(
            "room-studio", MainLayoutMode.ROOM,
            "Studio Corner", "ركن الاستوديو",
            "Wall for hanging things, floor for furniture, depth with distance.",
            "حيطة للمعلّق وأرضية للأثاث، عمق وتصغير مع البعد."
        ),
        MainShape(
            "room-lshape", MainLayoutMode.ROOM,
            "L-Shape Room", "غرفة على شكل L",
            "A hero corner with two wings.",
            "ركن بطل + جناحين."
        ),
        MainShape(
            "room-loft", MainLayoutMode.ROOM,
            "Loft Two-Level", "لوفت بمستويين",
            "A mezzanine level separates daily from occasional.",
            "ميزانين بسلم ودرابزين، فصل يومي/أحياناً."
        ),
        MainShape(
            "room-library", MainLayoutMode.ROOM,
            "Library Walls", "حوائط المكتبة",
            "Shelf columns from floor to ceiling; holds a lot.",
            "أعمدة رفوف من الأرض للسقف، تستوعب كتير."
        ),
        MainShape(
            "room-office", MainLayoutMode.ROOM,
            "Office Desk-Centric", "مكتب حول الطاولة",
            "One giant desk in the middle, everything around it.",
            "مكتب عملاق في النص وكل حاجة حواليه."
        ),
        MainShape(
            "room-garden", MainLayoutMode.ROOM,
            "Garden Room", "غرفة الحديقة",
            "Glasshouse calm: a stone path between plant beds.",
            "صوبة زجاج وممر حجري وأحواض."
        ),
        MainShape(
            "room-cabin", MainLayoutMode.ROOM,
            "Night Cabin", "كوخ الليل",
            "Furniture in an arc around the fireplace.",
            "مدفأة في النص والأثاث قوس حواليها."
        ),
        MainShape(
            "room-gallery", MainLayoutMode.ROOM,
            "Gallery Minimal", "معرض بسيط",
            "A strict grid under spotlights; cleanest reading.",
            "شبكة صارمة وكشافات، أنضف قراءة."
        ),
        MainShape(
            "room-workshop", MainLayoutMode.ROOM,
            "Workshop Benches", "طاولات الورشة",
            "Three benches: ideas, doing, review.",
            "٣ طاولات: أفكار/تنفيذ/مراجعة."
        ),
        MainShape(
            "room-courtyard", MainLayoutMode.ROOM,
            "Courtyard Ring", "فناء دائري",
            "A ring around the fountain, clock at the heart.",
            "حلقة حول نافورة والساعة في القلب."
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
        MainLayoutMode.ROOM -> byId("room-studio")!!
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

    /** RoomShell name a room shape opens with; null for non-room. */
    fun roomShellFor(shapeId: String): String? = when (shapeId) {
        "room-studio" -> "STUDIO"
        "room-lshape" -> "L_SHAPE"
        "room-loft" -> "LOFT"
        "room-library" -> "LIBRARY"
        "room-office" -> "STUDIO"
        "room-garden" -> "GARDEN"
        "room-cabin" -> "CABIN"
        "room-gallery" -> "GALLERY"
        "room-workshop" -> "STUDIO"
        "room-courtyard" -> "GARDEN"
        else -> null
    }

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
        // Row spacing compresses to fit the count: at 25 objects
        // (a shape-populated page) the fixed spacing hit the 0.92
        // cap and stacked objects exactly behind each other,
        // occluded and untappable (0.70.1 audit).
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
        return when (shapeId) {
            // Two wings along the back and left walls, hero corner.
            "room-lshape" -> when {
                i == 0 -> 0.22 to 0.30
                i % 2 == 1 -> {
                    val k = (i - 1) / 2
                    val wing = (n - 1 + 1) / 2
                    (0.42 + k * step(0.16, 0.42, wing))
                        .coerceAtMost(0.92) to 0.18
                }
                else -> {
                    val k = i / 2 - 1
                    val wing = (n - 1) / 2
                    0.14 to (0.48 + k * step(0.18, 0.48, wing))
                        .coerceAtMost(0.92)
                }
            }
            // Back half on the mezzanine, front half below.
            "room-loft" -> {
                val half = (n + 1) / 2
                if (i < half) grid(half.coerceAtMost(4), 0.14, 0.86, 0.12, 0.16)
                else {
                    val j = i - half
                    val cols = (n - half).coerceIn(1, 4)
                    val col = j % cols
                    val row = j / cols
                    val x = if (cols == 1) 0.5
                    else 0.16 + 0.68 * col / (cols - 1)
                    val rows = (n - half + cols - 1) / cols
                    x to (0.58 + row * step(0.18, 0.58, rows))
                        .coerceAtMost(0.92)
                }
            }
            // Everything on the shelf walls: back rows, then left.
            "room-library" -> {
                val backCols = 5
                if (i < backCols * 2) grid(backCols, 0.12, 0.88, 0.08, 0.14)
                else {
                    val k = i - backCols * 2
                    0.08 to (0.30 + k * step(0.16, 0.30, n - backCols * 2))
                        .coerceAtMost(0.92)
                }
            }
            // Hero desk centre-front, the rest around it.
            "room-office" -> if (i == 0) 0.5 to 0.62
            else {
                val angle = PI * (0.15 + 0.7 * (i - 1) / (n - 1).coerceAtLeast(1))
                (0.5 + 0.38 * cos(angle + PI)) to
                    (0.55 - 0.34 * sin(angle)).coerceIn(0.10, 0.92)
            }
            // A winding stone path between beds.
            "room-garden" -> {
                val t = if (n == 1) 0.5 else i.toDouble() / (n - 1)
                (0.5 + 0.30 * sin(t * PI * 2.2)) to (0.14 + 0.76 * t)
            }
            // Arc around the fireplace at back centre.
            "room-cabin" -> {
                val t = if (n == 1) 0.5 else i.toDouble() / (n - 1)
                val angle = PI * (1.08 - 0.84 * t)
                (0.5 + 0.40 * cos(angle)) to (0.72 - 0.42 * sin(angle))
            }
            // Strict gallery grid.
            "room-gallery" -> grid(3, 0.18, 0.82, 0.16, 0.24)
            // Three benches: ideas / doing / review columns.
            "room-workshop" -> {
                val bench = i % 3
                val row = i / 3
                val rows = (n + 2) / 3
                (0.20 + bench * 0.30) to
                    (0.24 + row * step(0.20, 0.24, rows)).coerceAtMost(0.92)
            }
            // Ring around the fountain.
            "room-courtyard" -> {
                val angle = -PI / 2 + 2 * PI * i / n
                (0.5 + 0.36 * cos(angle)) to (0.52 + 0.34 * sin(angle))
            }
            // Studio Corner and anything unknown: the classic grid.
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

    /** True when a room shape hangs its objects on the back wall. */
    fun roomOnWall(shapeId: String, index: Int, count: Int): Boolean =
        when (shapeId) {
            "room-library" -> index < 10
            "room-gallery" -> roomPosition(shapeId, index, count).second <= 0.18
            "room-loft" -> index < (count.coerceAtLeast(1) + 1) / 2
            else -> false
        }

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
