package com.blife_os.bisto.ui.search

import com.blife_os.bisto.core.engines.commands.CommandDef
import com.blife_os.bisto.core.engines.commands.CommandParam
import com.blife_os.bisto.core.engines.commands.CommandRegistry
import com.blife_os.bisto.ui.shell.SectionIds

/**
 * Every `/` command Blife offers, registered in one place (G3).
 * Adding a command = one entry here plus its handler in the shell;
 * the search UI itself never changes. Handlers call the same routes
 * and editors as normal UI controls — no bypassed validation.
 */
val BlifeCommandRegistry: CommandRegistry = CommandRegistry().registerAll(
    listOf(
        CommandDef(
            id = "note", aliases = listOf("note", "ملاحظة"),
            titleEn = "New note", titleAr = "ملاحظة جديدة",
            descriptionEn = "Create a note", descriptionAr = "إنشاء ملاحظة",
            category = "create", keywords = listOf("write", "كتابة"),
            params = listOf(CommandParam("title", "Title", "العنوان")),
            sectionId = SectionIds.NOTES
        ),
        CommandDef(
            id = "idea", aliases = listOf("idea", "فكرة"),
            titleEn = "New idea", titleAr = "فكرة جديدة",
            descriptionEn = "Capture an idea", descriptionAr = "تسجيل فكرة",
            category = "create", keywords = listOf("capture", "التقاط"),
            params = listOf(CommandParam("title", "Title", "العنوان")),
            sectionId = SectionIds.IDEAS
        ),
        CommandDef(
            id = "task", aliases = listOf("task", "مهمة"),
            titleEn = "New task", titleAr = "مهمة جديدة",
            descriptionEn = "Add a task", descriptionAr = "إضافة مهمة",
            category = "create", keywords = listOf("todo", "قائمة"),
            params = listOf(CommandParam("title", "Title", "العنوان")),
            sectionId = SectionIds.TASKS
        ),
        CommandDef(
            id = "sheet", aliases = listOf("sheet", "جدول"),
            titleEn = "New sheet", titleAr = "جدول جديد",
            descriptionEn = "Create a sheet", descriptionAr = "إنشاء جدول",
            category = "create", keywords = listOf("table", "حساب"),
            sectionId = SectionIds.SHEETS
        ),
        CommandDef(
            id = "person", aliases = listOf("person", "شخص"),
            titleEn = "New person", titleAr = "شخص جديد",
            descriptionEn = "Add a person", descriptionAr = "إضافة شخص",
            category = "create", keywords = listOf("contact", "جهة"),
            sectionId = SectionIds.PEOPLE
        ),
        CommandDef(
            id = "roadmap", aliases = listOf("roadmap", "خريطة"),
            titleEn = "Roadmaps", titleAr = "خرائط الطريق",
            descriptionEn = "Open roadmaps", descriptionAr = "فتح خرائط الطريق",
            category = "open", keywords = listOf("plan", "خطة"),
            sectionId = SectionIds.ROADMAP
        ),
        CommandDef(
            id = "project", aliases = listOf("project", "مشروع"),
            titleEn = "Works", titleAr = "الأعمال",
            descriptionEn = "Open works and projects",
            descriptionAr = "فتح الأعمال والمشاريع",
            category = "open", sectionId = SectionIds.WORKS
        ),
        CommandDef(
            id = "open", aliases = listOf("open", "افتح"),
            titleEn = "Open section", titleAr = "افتح قسماً",
            descriptionEn = "Jump to any section, even a hidden one",
            descriptionAr = "الانتقال لأي قسم حتى لو مخفي",
            category = "open", keywords = listOf("go", "اذهب"),
            params = listOf(CommandParam("section", "Section", "القسم"))
        ),
        CommandDef(
            id = "remind", aliases = listOf("remind", "ذكرني"),
            titleEn = "Reminder task", titleAr = "مهمة بتذكير",
            descriptionEn = "New task with a reminder",
            descriptionAr = "مهمة جديدة مع تذكير",
            category = "create", keywords = listOf("alarm", "منبه"),
            sectionId = SectionIds.TASKS
        ),
        CommandDef(
            id = "focus", aliases = listOf("focus", "تركيز"),
            titleEn = "Focus timer", titleAr = "مؤقت التركيز",
            descriptionEn = "Open the focus timer",
            descriptionAr = "فتح مؤقت التركيز",
            category = "open", keywords = listOf("pomodoro", "بومودورو"),
            sectionId = SectionIds.POMODORO
        ),
        CommandDef(
            id = "alarm", aliases = listOf("alarm", "منبه"),
            titleEn = "Alarms", titleAr = "المنبهات",
            descriptionEn = "Open alarms", descriptionAr = "افتح المنبهات",
            category = "open", keywords = listOf("clock", "ساعة", "wake", "استيقاظ"),
            sectionId = SectionIds.CLOCK
        ),
        CommandDef(
            id = "timer", aliases = listOf("timer", "مؤقت"),
            titleEn = "Timers", titleAr = "المؤقتات",
            descriptionEn = "Open timers", descriptionAr = "افتح المؤقتات",
            category = "open", keywords = listOf("countdown", "عد"),
            sectionId = SectionIds.CLOCK
        ),
        CommandDef(
            id = "stopwatch", aliases = listOf("stopwatch", "إيقاف"),
            titleEn = "Stopwatch", titleAr = "ساعة الإيقاف",
            descriptionEn = "Open the stopwatch",
            descriptionAr = "افتح ساعة الإيقاف",
            category = "open", keywords = listOf("lap", "لفة"),
            sectionId = SectionIds.CLOCK
        ),
        CommandDef(
            id = "settings", aliases = listOf("settings", "إعدادات"),
            titleEn = "Settings", titleAr = "الإعدادات",
            descriptionEn = "Open settings", descriptionAr = "فتح الإعدادات",
            category = "open", sectionId = SectionIds.SETTINGS
        )
    )
)
