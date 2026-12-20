package com.blife_os.bisto

import com.blife_os.bisto.core.BandColor
import com.blife_os.bisto.core.ColorBand
import com.blife_os.bisto.core.SheetCodec
import com.blife_os.bisto.core.SheetMath
import com.blife_os.bisto.core.SheetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SheetMathTest {

    @Test
    fun `a mark out of a maximum becomes a percentage`() {
        assertEquals(80.0, SheetMath.percent(40.0, 50.0)!!, 0.001)
        assertEquals(100.0, SheetMath.percent(20.0, 20.0)!!, 0.001)
    }

    @Test
    fun `a bonus mark reads over a hundred`() {
        assertEquals(110.0, SheetMath.percent(22.0, 20.0)!!, 0.001)
    }

    @Test
    fun `missing or impossible marks have no percentage`() {
        assertNull(SheetMath.percent(null, 50.0))
        assertNull(SheetMath.percent(10.0, null))
        assertNull(SheetMath.percent(10.0, 0.0))
    }

    @Test
    fun `the band follows the percentage, highest first`() {
        val bands = SheetMath.defaultBands()
        assertEquals(BandColor.GREEN, SheetMath.band(90.0, bands))
        assertEquals(BandColor.GREEN, SheetMath.band(85.0, bands))
        assertEquals(BandColor.BLUE, SheetMath.band(84.9, bands))
        assertEquals(BandColor.BLUE, SheetMath.band(70.0, bands))
        assertEquals(BandColor.AMBER, SheetMath.band(55.0, bands))
        assertEquals(BandColor.RED, SheetMath.band(10.0, bands))
        assertNull(SheetMath.band(null, bands))
    }

    @Test
    fun `custom bands are respected`() {
        val bands = listOf(ColorBand(90.0, BandColor.PURPLE), ColorBand(0.0, BandColor.TEAL))
        assertEquals(BandColor.PURPLE, SheetMath.band(95.0, bands))
        assertEquals(BandColor.TEAL, SheetMath.band(20.0, bands))
    }

    @Test
    fun `a ber total sums only what was entered`() {
        assertEquals(250.0, SheetMath.total(listOf(100.0, null, 150.0)), 0.001)
        assertEquals(0.0, SheetMath.total(listOf(null, null)), 0.001)
    }

    @Test
    fun `the average ignores empty marks and says so when there are none`() {
        assertEquals(75.0, SheetMath.average(listOf(50.0, null, 100.0))!!, 0.001)
        assertNull(SheetMath.average(listOf(null, null)))
        assertNull(SheetMath.average(emptyList()))
    }

    @Test
    fun `each ber row shows its share of the total`() {
        assertEquals(40.0, SheetMath.share(100.0, 250.0)!!, 0.001)
        assertNull(SheetMath.share(100.0, 0.0))
        assertNull(SheetMath.share(null, 250.0))
    }

    @Test
    fun `a cell reads the way a person types it`() {
        assertEquals(12.5, SheetMath.parseNumber("12,5")!!, 0.001)
        assertEquals(85.0, SheetMath.parseNumber(" 85% ")!!, 0.001)
        assertEquals(90.0, SheetMath.parseNumber("٩٠")!!, 0.001)
        assertEquals(7.0, SheetMath.parseNumber("۷")!!, 0.001)
        assertNull(SheetMath.parseNumber(""))
        assertNull(SheetMath.parseNumber("abc"))
    }

    @Test
    fun `percentages print without noise`() {
        assertEquals("80%", SheetMath.formatPercent(80.0))
        assertEquals("66.7%", SheetMath.formatPercent(66.66))
        assertEquals("—", SheetMath.formatPercent(null))
    }

    @Test
    fun `columns and bands survive a round trip`() {
        val columns = listOf("المادة", "الامتحان", "الدرجة", "من")
        assertEquals(columns, SheetCodec.decodeStrings(SheetCodec.encodeStrings(columns)))
        val bands = listOf(ColorBand(85.0, BandColor.GREEN), ColorBand(0.0, BandColor.RED))
        assertEquals(bands, SheetCodec.decodeBands(SheetCodec.encodeBands(bands)))
    }

    @Test
    fun `damaged or empty json falls back instead of crashing`() {
        assertEquals(emptyList<String>(), SheetCodec.decodeStrings("not json"))
        assertEquals(SheetMath.defaultBands(), SheetCodec.decodeBands(""))
        assertEquals(SheetMath.defaultBands(), SheetCodec.decodeBands("{oops"))
    }

    @Test
    fun `the default columns match the sheet type`() {
        assertEquals(3, SheetCodec.defaultColumns(SheetType.SIMPLE, "s", "e", "m", "o").size)
        assertEquals(4, SheetCodec.defaultColumns(SheetType.EXAMES, "s", "e", "m", "o").size)
        assertEquals(2, SheetCodec.defaultColumns(SheetType.BER, "s", "e", "m", "o").size)
    }
}
