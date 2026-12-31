package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slash commands and @-mentions (Advanced Editor Upgrade Phase 2): trigger
 * contexts, search ranking, visibility, shortcut conflicts, mention tokens
 * and the auto-link behaviour that replaced the manual link tool.
 */
class EditorAssistTest {

    // ---- trigger detection ----

    @Test
    fun slashAtStartAndAfterWhitespace() {
        val atStart = EditorTriggers.detect("/bo", 3)
        assertEquals(EditorTriggerKind.SLASH, atStart?.kind)
        assertEquals(0, atStart?.start)
        assertEquals("bo", atStart?.query)

        val afterSpace = EditorTriggers.detect("hello /tab", 10)
        assertEquals(6, afterSpace?.start)
        assertEquals("tab", afterSpace?.query)

        val afterNewline = EditorTriggers.detect("line\n/", 6)
        assertEquals("", afterNewline?.query)
    }

    @Test
    fun mentionTrigger() {
        val trigger = EditorTriggers.detect("ask @ahm", 8)
        assertEquals(EditorTriggerKind.MENTION, trigger?.kind)
        assertEquals("ahm", trigger?.query)
    }

    @Test
    fun noTriggerInsideWordsUrlsOrEmails() {
        // a/b, an email, a URL path, a date: none of these open a menu.
        assertNull(EditorTriggers.detect("a/b", 3))
        assertNull(EditorTriggers.detect("mail a@b", 8))
        assertNull(EditorTriggers.detect("see https://x.dev/pa", 20))
        assertNull(EditorTriggers.detect("on 2026/12", 10))
        assertNull(EditorTriggers.detect("word/bo", 7))
    }

    @Test
    fun spaceOrNewlineEndsTheQuery() {
        assertNull(EditorTriggers.detect("/bold now", 9))
        assertNull(EditorTriggers.detect("@ahmed\nnext", 11))
    }

    @Test
    fun noTriggerInTableBlocks() {
        assertNull(EditorTriggers.detect("/bo", 3, blockKind = "TABLE"))
        assertNull(EditorTriggers.detect("/bo", 3, blockKind = "IMAGE"))
        assertNull(EditorTriggers.detect("| /bo | x |", 5))
        // Backticks are literal text: a slash glued to one is not after
        // whitespace, so no menu; after a space the trigger works again.
        assertNull(EditorTriggers.detect("run `/bo", 8))
        assertEquals("bo", EditorTriggers.detect("`x` /bo", 8)?.query)
    }

    @Test
    fun disabledTriggersStayClosed() {
        assertNull(EditorTriggers.detect("/bo", 3, slashEnabled = false))
        assertNull(EditorTriggers.detect("@ah", 3, mentionsEnabled = false))
        assertEquals(
            EditorTriggerKind.MENTION,
            EditorTriggers.detect("@ah", 3, slashEnabled = false)?.kind
        )
    }

    @Test
    fun arabicQueryIsAQuery() {
        val trigger = EditorTriggers.detect("/جدول", 5)
        assertEquals("جدول", trigger?.query)
    }

    @Test
    fun removalAndReplacementRanges() {
        val text = "hello /tab world"
        val trigger = EditorTriggers.detect(text, 10)!!
        val removed = EditorTriggers.remove(text, trigger)
        assertEquals("hello  world", removed.text)
        assertEquals(6, removed.selectionStart)

        val replaced = EditorTriggers.replace(text, trigger, "@")
        assertEquals("hello @ world", replaced.text)
        assertEquals(7, replaced.selectionStart)
    }

    // ---- registry + search ----

    @Test
    fun registryIdsAreUniqueAndHelpCoversAll() {
        val ids = EditorCommands.all.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        val help = EditorCommands.helpEntries()
        assertEquals(ids, help.map { it.commandId })
        assertTrue(help.all { it.usage == "/" + it.commandId })
        assertTrue(help.all { it.docId.isNotBlank() && it.description.isNotBlank() })
    }

    @Test
    fun searchRanksExactThenPrefixThenKeyword() {
        assertEquals("table", EditorCommands.search("table").first().id)
        assertEquals("bold", EditorCommands.search("bo").first().id)
        assertEquals("todo", EditorCommands.search("check").first().id)
        // Blank lists everything, registry order.
        assertEquals(EditorCommands.all, EditorCommands.search(""))
        assertTrue(EditorCommands.search("zzzz").isEmpty())
    }

    @Test
    fun searchFindsArabicAliases() {
        assertEquals("table", EditorCommands.search("جدول").first().id)
        assertEquals("image", EditorCommands.search("صورة").first().id)
        assertEquals("bold", EditorCommands.search("عريض").first().id)
        assertEquals("undo", EditorCommands.search("تراجع").first().id)
    }

    @Test
    fun availabilityFollowsContext() {
        val undo = EditorCommands.byId("undo")!!
        assertFalse(
            EditorCommands.isAvailable(undo, EditorCommandContext(canUndo = false))
        )
        assertTrue(
            EditorCommands.isAvailable(undo, EditorCommandContext(canUndo = true))
        )
        val bold = EditorCommands.byId("bold")!!
        assertFalse(
            EditorCommands.isAvailable(bold, EditorCommandContext(blockKind = "TABLE"))
        )
        assertTrue(
            EditorCommands.isAvailable(bold, EditorCommandContext(blockKind = "TEXT"))
        )
    }

    // ---- visibility settings ----

    @Test
    fun visibilityModes() {
        val all = EditorAssistSettings()
        assertEquals(EditorCommands.all, all.visibleCommands())

        val selected = all.copy(
            visibility = CommandVisibility.SELECTED,
            selectedIds = setOf("bold", "table")
        )
        assertEquals(
            listOf("bold", "table"),
            selected.visibleCommands().map { it.id }
        )
        // An empty selection reads as all, never a dead menu.
        assertEquals(
            EditorCommands.all,
            all.copy(visibility = CommandVisibility.SELECTED).visibleCommands()
        )

        val hidden = all.copy(
            visibility = CommandVisibility.HIDDEN,
            hiddenIds = setOf("bold")
        )
        assertFalse(hidden.visibleCommands().any { it.id == "bold" })
        assertTrue(hidden.isCommandShown("table"))
        assertFalse(hidden.isCommandShown("bold"))
    }

    @Test
    fun toggleAndRestoreAndCodec() {
        val hidden = EditorAssistSettings(visibility = CommandVisibility.HIDDEN)
            .toggleCommand("bold")
        assertEquals(setOf("bold"), hidden.hiddenIds)
        assertEquals(emptySet<String>(), hidden.toggleCommand("bold").hiddenIds)
        // ALL mode has nothing to toggle.
        assertEquals(
            EditorAssistSettings(),
            EditorAssistSettings().toggleCommand("bold")
        )
        assertEquals(EditorAssistSettings(), hidden.restored())

        val settings = EditorAssistSettings(
            slashEnabled = false,
            visibility = CommandVisibility.SELECTED,
            selectedIds = setOf("table", "bold"),
            hiddenIds = setOf("image"),
            mentionsEnabled = false,
            mentionPreview = false,
            mentionPreviewFraction = 0.65f
        )
        assertEquals(settings, EditorAssistSettings.decode(settings.encode()))
        // Damaged/unknown stored values read as defaults, never throw.
        assertEquals(EditorAssistSettings(), EditorAssistSettings.decode(null))
        assertEquals(EditorAssistSettings(), EditorAssistSettings.decode("junk"))
        assertEquals(
            0.8f,
            EditorAssistSettings.decode("1|ALL|||1|1|99").mentionPreviewFraction
        )
        assertEquals(0.35f, EditorAssistSettings.clampPreviewFraction(0.01f))
    }

    // ---- shortcut conflicts ----

    @Test
    fun shortcutConflictsAreDetectedAndNormalised() {
        assertTrue(EditorCommands.shortcutConflicts().isEmpty())
        val clash = EditorCommands.shortcutConflicts(
            overrides = mapOf("italic" to "ctrl + b")
        )
        assertEquals(listOf("bold", "italic"), clash["ctrl+b"]?.sorted())
        // Unassigning removes the claim.
        assertTrue(
            EditorCommands.shortcutConflicts(
                overrides = mapOf("bold" to "", "italic" to "Ctrl+B")
            ).isEmpty()
        )
        assertEquals("ctrl+b", EditorCommands.normalizeShortcut(" CTRL + B "))
    }

    // ---- mention tokens ----

    @Test
    fun mentionTokenRoundTrip() {
        val ref = EntityRef(EntityKind.PERSON, "3f9c1e2a-0000-4000-8000-000000000001")
        val text = "ask ${Mentions.token(ref)} tomorrow"
        val tokens = Mentions.findAll(text)
        assertEquals(1, tokens.size)
        assertEquals(ref, tokens[0].ref)
        assertEquals(Mentions.token(ref), text.substring(tokens[0].start, tokens[0].end))
        assertEquals(ref, Mentions.at(text, tokens[0].start + 2)?.ref)
        assertNull(Mentions.at(text, 0))
    }

    @Test
    fun mentionTokensDoNotCollideWithInk() {
        val text = "[[r]]red[[/]] and [[#FF0000]]hex[[/]]"
        assertTrue(Mentions.findAll(text).isEmpty())
        // Unknown kinds and broken tokens are plain text, not references.
        assertTrue(Mentions.findAll("[[ref:widget:abc]]").isEmpty())
        assertTrue(Mentions.findAll("[[ref:note:]]").isEmpty())
        assertTrue(Mentions.findAll("[[ref:note:abc]").isEmpty())
    }

    @Test
    fun mentionPlainTextAndUnavailable() {
        val ref = EntityRef(EntityKind.NOTE, "abc-123")
        val text = "see ${Mentions.token(ref)}!"
        assertEquals("see @Plan!", Mentions.plainText(text) { "Plan" })
        // Unresolved reads as the kind, never the raw token or a guess.
        assertEquals("see @note!", Mentions.plainText(text))
        val unavailable = MentionPreview.unavailable(ref)
        assertTrue(unavailable.unavailable)
        assertEquals("", unavailable.title)
    }

    @Test
    fun deletingPartOfATokenDeletesItWhole() {
        val ref = EntityRef(EntityKind.NOTE, "abc-123")
        val text = "see ${Mentions.token(ref)} now"
        // Backspace took the closing bracket.
        val broken = text.removeRange(text.indexOf("now") - 2, text.indexOf("now") - 1)
        val edit = Mentions.deletionEdit(text, broken)
        assertEquals("see now", edit?.text)
        // Ordinary deletion is untouched.
        assertNull(Mentions.deletionEdit("hello", "hell"))
        assertNull(Mentions.deletionEdit(text, text))
    }

    @Test
    fun mentionRendersAsChipAndOldTextIsUntouched() {
        val ref = EntityRef(EntityKind.SHEET, "abc-123")
        val rendered = RichText.render("see ${Mentions.token(ref)} now")
        assertEquals("see @sheet now", rendered.text)
        val span = rendered.spans.first { it.kind == SpanKind.MENTION }
        assertEquals(ref, span.mentionRef)
        assertEquals("@sheet", rendered.text.substring(span.start, span.end))
        // Caret mapping is monotonic across the token.
        for (i in 1..rendered.origToVisible.size - 1) {
            assertTrue(rendered.origToVisible[i] >= rendered.origToVisible[i - 1])
        }
        assertEquals("plain", RichText.render("plain").text)
    }

    @Test
    fun mentionRendersLiveTitleInlineWithObjectCaretMapping() {
        val ref = EntityRef(EntityKind.NOTE, "abc-123")
        val source = "see ${Mentions.token(ref)} now"
        val rendered = RichText.render(source) { "My Plan" }
        // The live title sits in the text flow, not @kind and not the token.
        assertEquals("see @My Plan now", rendered.text)
        val span = rendered.spans.first { it.kind == SpanKind.MENTION }
        assertEquals("@My Plan", rendered.text.substring(span.start, span.end))
        // Caret mapping: token start -> chip start, token end -> chip end,
        // every chip offset maps back inside the token (one object), and
        // both maps stay monotonic whatever the title length.
        val tokenStart = source.indexOf("[[")
        val tokenEnd = tokenStart + Mentions.token(ref).length
        assertEquals(span.start, rendered.origToVisible[tokenStart])
        assertEquals(span.end, rendered.origToVisible[tokenEnd])
        for (visible in span.start until span.end) {
            assertTrue(rendered.visibleToOrig[visible] in tokenStart..tokenEnd)
        }
        for (i in 1..source.length) {
            assertTrue(rendered.origToVisible[i] >= rendered.origToVisible[i - 1])
        }
        for (i in 1 until rendered.visibleToOrig.size) {
            assertTrue(rendered.visibleToOrig[i] >= rendered.visibleToOrig[i - 1])
        }
        // A longer title only widens the chip; text after it still maps
        // to the same stored offsets.
        val longer = RichText.render(source) { "A much longer title here" }
        val nowAt = longer.text.indexOf("now")
        assertEquals(source.indexOf("now"), longer.visibleToOrig[nowAt])
        // Unresolved / blank titles fall back to @kind, never the token.
        assertEquals("see @note now", RichText.render(source) { null }.text)
        assertEquals("see @note now", RichText.render(source) { "  " }.text)
    }

    @Test
    fun mentionableKindsAreTheStableOnes() {
        assertTrue(Mentions.isMentionable(EntityKind.PERSON))
        assertTrue(Mentions.isMentionable(EntityKind.NOTE))
        // Roadmaps (stableId column, schema v37) and saved themes
        // (stable id in preferences) joined once they had identity.
        assertTrue(Mentions.isMentionable(EntityKind.ROADMAP))
        assertTrue(Mentions.isMentionable(EntityKind.THEME))
        assertFalse(Mentions.isMentionable(EntityKind.TASK))
        // Related Items keeps its narrower set; mentions are wider.
        assertFalse(EntityKind.ROADMAP in EntityKind.linkable)
        assertFalse(EntityKind.THEME in EntityKind.linkable)
        // Tokens for the new kinds round-trip like any other.
        val theme = EntityRef(EntityKind.THEME, "abc-123")
        assertEquals(
            theme,
            Mentions.findAll("try ${Mentions.token(theme)}").single().ref
        )
    }

    // ---- link tool removal + auto-recognition ----

    @Test
    fun linkToolIsOutOfTheToolbarButOldSelectionsDecode() {
        assertFalse(EditorToolbarModel.notesDefault.contains(EditorAction.LINK))
        val stored = EditorToolbarModel.decode(
            "bold,link,italic", EditorToolbarModel.notesDefault
        )
        assertTrue(stored.contains(EditorAction.LINK))
        assertFalse(
            EditorToolbarModel.editingOnly(stored).contains(EditorAction.LINK)
        )
    }

    @Test
    fun autoLinkTrailingPunctuationLatinAndArabic() {
        val latin = Recognize.findAll("see https://example.com/path.")
        assertEquals("https://example.com/path", latin.first().target)

        val arabic = Recognize.findAll("زر https://example.com/path، ثم تابع")
        assertEquals("https://example.com/path", arabic.first().target)

        val question = Recognize.findAll("هل فتحت www.example.com؟")
        assertEquals("https://www.example.com", question.first().target)

        val bracket = Recognize.findAll("(https://example.com/a(b))")
        assertEquals("https://example.com/a(b)", bracket.first().target)
    }

    @Test
    fun markdownLinksStillRenderAndResolve() {
        val rendered = RichText.render("see [the site](https://x.dev) now")
        val link = rendered.spans.first { it.kind == SpanKind.LINK }
        assertEquals("https://x.dev", link.linkTarget)
        assertEquals(
            "https://x.dev",
            RichText.linkAt("see [the site](https://x.dev) now", 6)
        )
    }
}
