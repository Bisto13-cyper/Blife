package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A picture's size is part of the block, and it never goes below a quarter of the page or above it.
 */
class ImageSizeTest {

    @Test
    fun a_block_that_says_nothing_draws_at_full_width() {
        assertEquals(1f, ImageSize.parse(""), 0.001f)
        assertEquals(1f, ImageSize.parse("something-else"), 0.001f)
    }

    @Test
    fun a_stored_size_is_read_back() {
        assertEquals(0.5f, ImageSize.parse("scale=0.5"), 0.001f)
    }

    @Test
    fun a_size_is_stored_without_losing_what_else_the_block_carried() {
        val encoded = ImageSize.encode("caption=sky", 0.75f)
        assertEquals("caption=sky,scale=0.75", encoded)
        assertEquals(0.75f, ImageSize.parse(encoded), 0.001f)
    }

    @Test
    fun stepping_stops_at_the_page_width_and_at_a_quarter_of_it() {
        assertEquals(1f, ImageSize.step(1f, wider = true), 0.001f)
        assertEquals(0.25f, ImageSize.step(0.25f, wider = false), 0.001f)
        assertEquals(0.75f, ImageSize.step(0.5f, wider = true), 0.001f)
        assertEquals(0.25f, ImageSize.step(0.5f, wider = false), 0.001f)
    }

    @Test
    fun a_size_that_is_out_of_range_is_pulled_back_into_it() {
        assertEquals(1f, ImageSize.parse("scale=4"), 0.001f)
        assertEquals(0.25f, ImageSize.parse("scale=0.01"), 0.001f)
    }

    @Test
    fun oldDataWithoutAlignmentReadsAsCentred() {
        assertEquals(ImageMeta(0.5f, ImageAlign.CENTER), ImageSize.parseMeta("scale=0.5"))
        assertEquals(ImageMeta(1f, ImageAlign.CENTER), ImageSize.parseMeta(""))
        assertEquals(ImageMeta(0.5f, ImageAlign.CENTER), ImageSize.parseMeta("scale=0.5,align=sideways"))
    }

    @Test
    fun alignmentRoundTripsAndUnknownKeysSurvive() {
        val encoded = ImageSize.encodeMeta("caption=sky,future=1", 0.5f, ImageAlign.END)
        assertEquals(ImageMeta(0.5f, ImageAlign.END), ImageSize.parseMeta(encoded))
        assertTrue(encoded.contains("caption=sky"))
        assertTrue(encoded.contains("future=1"))
        // Re-encoding replaces the old values instead of stacking them.
        val again = ImageSize.encodeMeta(encoded, 0.25f, ImageAlign.START)
        assertEquals(ImageMeta(0.25f, ImageAlign.START), ImageSize.parseMeta(again))
        assertEquals(1, again.split(",").count { it.startsWith("align=") })
        assertEquals(1, again.split(",").count { it.startsWith("scale=") })
    }

    @Test
    fun encodingOnlyTheScaleKeepsTheAlignment() {
        val data = ImageSize.encodeMeta("", 0.5f, ImageAlign.START)
        assertEquals(ImageAlign.START, ImageSize.parseMeta(ImageSize.encode(data, 0.75f)).align)
    }

    @Test
    fun altTextIsReadAndRewrittenWithoutTouchingTheTarget() {
        val line = "  ![a cat](images/1.png)"
        assertEquals(Images.Ref("a cat", "images/1.png"), ImageMarkdown.parse(line))
        assertEquals("  ![a dog](images/1.png)", ImageMarkdown.withAlt(line, "a dog"))
        assertEquals("  ![a cat](images/2.png)", ImageMarkdown.withTarget(line, "images/2.png"))
        assertEquals("not an image", ImageMarkdown.withAlt("not an image", "x"))
        assertEquals(null, ImageMarkdown.parse("[a link](https://example.com)"))
    }

    @Test
    fun aBracketInAltTextIsEscapedAndReadsBack() {
        val line = ImageMarkdown.withAlt("![](images/1.png)", "the ] bracket")
        assertEquals("![the \\] bracket](images/1.png)", line)
        assertEquals("the ] bracket", ImageMarkdown.parse(line)!!.alt)
        assertEquals("images/1.png", ImageMarkdown.parse(line)!!.target)
    }
}
