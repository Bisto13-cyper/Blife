package com.blife_os.bisto.core.engines

import com.blife_os.bisto.core.engines.commands.CommandDef
import com.blife_os.bisto.core.engines.commands.CommandRegistry
import com.blife_os.bisto.core.engines.search.filterSearchHits
import com.blife_os.bisto.core.engines.search.groupSearchHits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandRegistryTest {

    private fun registry() = CommandRegistry().registerAll(
        listOf(
            CommandDef(
                id = "note", aliases = listOf("note", "ملاحظة"),
                titleEn = "New note", titleAr = "ملاحظة جديدة",
                keywords = listOf("write", "كتابة"), sectionId = "notes"
            ),
            CommandDef(
                id = "task", aliases = listOf("task", "مهمة"),
                titleEn = "New task", titleAr = "مهمة جديدة", sectionId = "tasks"
            ),
            CommandDef(
                id = "open", aliases = listOf("open", "افتح"),
                titleEn = "Open section", titleAr = "افتح قسماً"
            )
        )
    )

    @Test
    fun `filter ranks exact then prefix then title`() {
        val registry = registry()
        assertEquals("note", registry.filter("note").first().id)
        assertEquals("note", registry.filter("no").first().id)
        assertEquals("task", registry.filter("new task").first().id)
        assertEquals(3, registry.filter("").size)
        assertEquals(3, registry.filter("/").size)
    }

    @Test
    fun `arabic aliases match with folded spelling`() {
        val registry = registry()
        assertEquals("note", registry.byAlias("ملاحظه")?.id)
        assertEquals("task", registry.filter("مهمه").first().id)
    }

    @Test
    fun `parse extracts argument and ignores plain search`() {
        val registry = registry()
        val parsed = registry.parse("/note shopping list")
        assertEquals("note", parsed?.command?.id)
        assertEquals("shopping list", parsed?.argument)
        assertNull(registry.parse("shopping list"))
        assertNull(registry.parse("/unknown thing"))
        assertNull(registry.parse("/"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `duplicate alias is rejected`() {
        registry().register(
            CommandDef(id = "x", aliases = listOf("note"), titleEn = "X", titleAr = "X")
        )
    }

    @Test
    fun `grouping and kind filter keep order`() {
        val hits = listOf("note" to 1, "task" to 2, "note" to 3)
        val groups = groupSearchHits(hits) { it.first }
        assertEquals(listOf("note", "task"), groups.map { it.kind })
        assertEquals(2, groups[0].items.size)
        assertEquals(3, filterSearchHits(hits, emptySet()) { it.first }.size)
        assertEquals(1, filterSearchHits(hits, setOf("task")) { it.first }.size)
    }
}
