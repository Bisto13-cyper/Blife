package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.IdeaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 15 item 14: one-line / to-do / full faces and exact task-line edits. */
class IdeaInterfacesTest {

    @Test
    fun explicitKindsDecideTheFace() {
        assertEquals(
            IdeaInterfaces.Face.ONE_LINE,
            IdeaInterfaces.face(IdeaKind.ONE_LINE, "- [ ] not a task list")
        )
        assertEquals(
            IdeaInterfaces.Face.TODO,
            IdeaInterfaces.face(IdeaKind.TODO, "")
        )
        assertEquals(
            IdeaInterfaces.Face.FULL,
            IdeaInterfaces.face(IdeaKind.FULL, "Dear diary\n\n- [ ] a task inside prose")
        )
        assertEquals(
            IdeaInterfaces.Face.FULL,
            IdeaInterfaces.face(IdeaKind.FULL, "")
        )
    }

    @Test
    fun legacyChecklistOnlyFullIdeaOpensAsTodo() {
        val seed = "- [ ] \n\n- [ ] \n\n- [ ] "
        assertTrue(IdeaInterfaces.isLegacyTodo(seed))
        assertEquals(
            IdeaInterfaces.Face.TODO,
            IdeaInterfaces.face(IdeaKind.FULL, seed)
        )
        assertEquals(
            IdeaInterfaces.Face.TODO,
            IdeaInterfaces.face(IdeaKind.FULL, "- [x] done\n\n- [ ] open")
        )
        assertFalse(IdeaInterfaces.isLegacyTodo("- [ ] task\n\nsome prose"))
        assertFalse(IdeaInterfaces.isLegacyTodo(""))
        assertFalse(IdeaInterfaces.isLegacyTodo("just words"))
    }

    @Test
    fun promotedLegacyTodoStaysFull() {
        assertEquals(
            IdeaInterfaces.Face.FULL,
            IdeaInterfaces.face(IdeaKind.FULL, "- [ ] task", fullOverride = true)
        )
    }

    @Test
    fun tasksParseWithTicksIndentAndEmptySeedRows() {
        val tasks = IdeaInterfaces.tasksIn("- [ ] first\n\n  - [x] second\n\n- [ ] ")
        assertEquals(3, tasks.size)
        assertEquals("first", tasks[0].text)
        assertFalse(tasks[0].done)
        assertEquals("second", tasks[1].text)
        assertTrue(tasks[1].done)
        assertEquals("  ", tasks[1].indent)
        assertEquals("", tasks[2].text)
        assertEquals(4, tasks[2].lineIndex)
    }

    @Test
    fun toggleFlipsExactlyOneLineAndPreservesTheRest() {
        val page = "intro stays\n\n- [ ] buy milk\n\n- [x] call"
        assertEquals(
            "intro stays\n\n- [x] buy milk\n\n- [x] call",
            IdeaInterfaces.toggleTask(page, 2)
        )
        assertEquals(
            "intro stays\n\n- [ ] buy milk\n\n- [ ] call",
            IdeaInterfaces.toggleTask(page, 4)
        )
        // Not a checklist line: untouched.
        assertEquals(page, IdeaInterfaces.toggleTask(page, 0))
        assertEquals(page, IdeaInterfaces.toggleTask(page, 99))
    }

    @Test
    fun setTaskTextKeepsTickAndIndent() {
        assertEquals(
            "  - [x] new words",
            IdeaInterfaces.setTaskText("  - [x] old", 0, "new words")
        )
        assertEquals(
            "- [ ] old",
            IdeaInterfaces.setTaskText("- [ ] old", 0, "   ")
        )
    }

    @Test
    fun appendTaskSeparatesBlocksAndRejectsBlank() {
        assertEquals("- [ ] first", IdeaInterfaces.appendTask("", "first"))
        assertEquals(
            "- [ ] first\n\n- [ ] second",
            IdeaInterfaces.appendTask("- [ ] first\n\n", "second")
        )
        assertEquals("- [ ] first", IdeaInterfaces.appendTask("- [ ] first", "  "))
    }

    @Test
    fun removeTaskTakesItsSeparatorWithIt() {
        val page = "- [ ] a\n\n- [ ] b\n\n- [ ] c"
        assertEquals("- [ ] a\n\n- [ ] c", IdeaInterfaces.removeTask(page, 2))
        assertEquals("- [ ] b\n\n- [ ] c", IdeaInterfaces.removeTask(page, 0))
        assertEquals(page, IdeaInterfaces.removeTask(page, 1))
    }

    @Test
    fun clearCompletedLeavesOpenTasksAndOtherContent() {
        val page = "notes\n\n- [x] done\n\n- [ ] open\n\n- [X] also done"
        assertEquals(
            "notes\n\n- [ ] open",
            IdeaInterfaces.clearCompleted(page)
        )
        assertEquals("", IdeaInterfaces.clearCompleted("- [x] only"))
    }

    @Test
    fun otherContentIsDetected() {
        assertTrue(IdeaInterfaces.hasOtherContent("- [ ] a\n\nprose"))
        assertFalse(IdeaInterfaces.hasOtherContent("- [ ] a\n\n- [x] b"))
        assertFalse(IdeaInterfaces.hasOtherContent(""))
    }

    @Test
    fun oneLineTextRoundTripsTitleAndBody() {
        assertEquals("entry", IdeaInterfaces.oneLineText("entry", ""))
        assertEquals("entry\nmore", IdeaInterfaces.oneLineText("entry", "more"))
        assertEquals("entry" to "", IdeaInterfaces.splitOneLine("entry"))
        assertEquals("entry" to "more", IdeaInterfaces.splitOneLine("entry\nmore"))
        assertEquals("" to "", IdeaInterfaces.splitOneLine("   "))
    }
}
