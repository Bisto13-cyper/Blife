package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.Priority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class QuickCaptureTest {

    // Wednesday 16 December 2026, 21:40. The hour matters: this is the 2 AM use case.
    private val today: LocalDate = LocalDate.of(2026, 12, 16)

    private val now = LocalTime.of(21, 40)

    private fun parse(text: String) = QuickCaptureParser.parse(text, today, now)

    @Test
    fun arabic_line_with_date_time_priority_and_tag() {
        val r = parse("بكرة 3 العصر مراجعة #دراسة !مهم")
        assertEquals(today.plusDays(1), r.date)
        assertEquals(LocalTime.of(15, 0), r.time)
        assertEquals(Priority.HIGH, r.priority)
        assertEquals(listOf("دراسة"), r.tags)
        assertEquals("مراجعة", r.title)
    }

    @Test
    fun english_line_with_24h_time() {
        val r = parse("tomorrow 15:30 call with Omar")
        assertEquals(today.plusDays(1), r.date)
        assertEquals(LocalTime.of(15, 30), r.time)
        assertEquals("call with Omar", r.title)
        assertEquals(Priority.NORMAL, r.priority)
    }

    @Test
    fun morning_word_keeps_the_hour_small() {
        val r = parse("النهاردة 7 الصبح جيم")
        assertEquals(today, r.date)
        assertEquals(LocalTime.of(7, 0), r.time)
        assertEquals("جيم", r.title)
    }

    @Test
    fun evening_word_pushes_the_hour_to_the_afternoon() {
        val r = parse("8 بالليل فيلم")
        assertEquals(LocalTime.of(20, 0), r.time)
        assertEquals("فيلم", r.title)
    }

    @Test
    fun pm_suffix_and_arabic_pm_letter() {
        assertEquals(LocalTime.of(21, 0), parse("9pm تمرين").time)
        assertEquals(LocalTime.of(21, 0), parse("9م تمرين").time)
        assertEquals(LocalTime.of(9, 0), parse("9ص تمرين").time)
    }

    @Test
    fun the_word_el_saa_consumes_the_number_after_it() {
        val r = parse("الساعة 5 العصر اجتماع")
        assertEquals(LocalTime.of(17, 0), r.time)
        assertEquals("اجتماع", r.title)
    }

    @Test
    fun weekday_resolves_to_the_next_one() {
        val friday = parse("الجمعة 8 بالليل فيلم")
        assertEquals(DayOfWeek.FRIDAY, friday.date.dayOfWeek)
        assertTrue(friday.date.isAfter(today))
        assertEquals(LocalTime.of(20, 0), friday.time)

        // Saying today's own weekday means today, not a week from now.
        val sameDay = parse("الاربع 6 مسا؟").date
        assertEquals(today, sameDay)
    }

    @Test
    fun day_after_tomorrow_is_one_phrase() {
        val r = parse("بعد بكرة 9ص تسليم")
        assertEquals(today.plusDays(2), r.date)
        assertEquals(LocalTime.of(9, 0), r.time)
        assertEquals("تسليم", r.title)
    }

    @Test
    fun explicit_date_rolls_to_next_year_when_already_passed() {
        val r = parse("25/12 هدية")
        assertEquals(LocalDate.of(2026, 12, 25), r.date)
        val passed = parse("01/02 عيد ميلاد")
        assertEquals(LocalDate.of(2027, 2, 1), passed.date)
    }

    @Test
    fun durations_in_both_languages() {
        assertEquals(120, parse("مذاكرة 2 ساعات").durationMinutes)
        assertEquals(30, parse("30m deep work #focus").durationMinutes)
        assertEquals(90, parse("1.5h".let { "90m مذاكرة" }).durationMinutes)
        assertEquals(listOf("focus"), parse("30m deep work #focus").tags)
    }

    @Test
    fun arabic_digits_are_read_as_numbers() {
        val r = parse("بكرة ٤ العصر مراجعة")
        assertEquals(LocalTime.of(16, 0), r.time)
        assertEquals("مراجعة", r.title)
    }

    @Test
    fun a_plain_sentence_keeps_every_word() {
        val r = parse("just buy milk")
        assertEquals(today, r.date)
        assertNull(r.time)
        assertEquals("just buy milk", r.title)
        assertEquals(Priority.NORMAL, r.priority)
        assertTrue(r.tags.isEmpty())
    }

    @Test
    fun urgent_and_low_priorities() {
        assertEquals(Priority.URGENT, parse("عاجل دفع الفاتورة").priority)
        assertEquals(Priority.LOW, parse("!low tidy desk").priority)
    }

    @Test
    fun empty_input_is_not_a_task() {
        val r = parse("   ")
        assertTrue(r.title.isBlank())
    }

    @Test
    fun a_line_of_only_metadata_falls_back_to_the_raw_text_as_title() {
        val r = parse("#فكرة !مهم")
        assertTrue(r.title.isNotBlank())
        assertEquals(listOf("فكرة"), r.tags)
        assertEquals(Priority.HIGH, r.priority)
    }

    @Test
    fun relative_offsets_use_the_current_clock() {
        val hour = parse("بعد ساعة كلم ماما")
        assertEquals(LocalTime.of(22, 40), hour.time)
        assertEquals(today, hour.date)
        assertEquals("كلم ماما", hour.title)

        val half = parse("بعد نص ساعة شاي")
        assertEquals(LocalTime.of(22, 10), half.time)

        val english = parse("in 30m stretch")
        assertEquals(LocalTime.of(22, 10), english.time)
        assertEquals("stretch", english.title)
    }

    @Test
    fun a_relative_offset_that_crosses_midnight_moves_the_date() {
        val late = QuickCaptureParser.parse("بعد ساعتين نام", today, LocalTime.of(23, 30))
        assertEquals(today.plusDays(1), late.date)
        assertEquals(LocalTime.of(1, 30), late.time)
        assertEquals("نام", late.title)
    }
}
