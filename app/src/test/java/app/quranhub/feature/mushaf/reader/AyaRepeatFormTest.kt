package app.quranhub.feature.mushaf.reader

import app.quranhub.R
import app.quranhub.feature.mushaf.reader.AyaRepeatForm.Result
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AyaRepeatFormTest {

    private val counts = listOf(7, 286, 200)

    private fun form(fromSura: Int = 1, fromAya: String = "5", toSura: Int = 1, toAya: String = "10") =
        AyaRepeatForm(counts, fromSura, fromAya, toSura, toAya)

    private fun AyaRepeatForm.repeat() = (validate() as Result.Valid).repeat

    @Test
    fun `starting at a selected aya repeats from it to the end of its sura`() {
        assertEquals(
            AyaRepeatForm(counts, fromSura = 1, fromAya = "5", toSura = 1, toAya = "286"),
            AyaRepeatForm.startingAt(counts, sura = 2, suraAya = 5),
        )
    }

    @Test
    fun `starting with no selected aya repeats the first aya`() {
        assertEquals(
            AyaRepeatForm(counts, fromSura = 0, fromAya = "1", toSura = 0, toAya = "1"),
            AyaRepeatForm.startingAt(counts, sura = null, suraAya = null),
        )
    }

    @Test
    fun `a new start sura starts at its first aya`() {
        assertEquals("1", form().withFromSura(2).fromAya)
    }

    @Test
    fun `a new end sura ends at its last aya`() {
        assertEquals("200", form().withToSura(2).toAya)
    }

    @Test
    fun `typed numbers keep only their digits up to three`() {
        assertEquals("123", form().withFromAya("1a234").fromAya)
    }

    @Test
    fun `repeat counts keep at most two digits`() {
        assertEquals("12", form().withGroupRepeat("123").groupRepeat)
    }

    @Test
    fun `a start aya past the end of its sura is invalid`() {
        assertTrue(form(fromSura = 0, fromAya = "8").fromAyaInvalid)
    }

    @Test
    fun `a start aya within its sura is valid`() {
        assertFalse(form(fromSura = 0, fromAya = "7").fromAyaInvalid)
    }

    @Test
    fun `an end aya past the end of its sura is invalid`() {
        assertTrue(form(toSura = 0, toAya = "8").toAyaInvalid)
    }

    @Test
    fun `validating an aya past its sura asks for a valid aya`() {
        assertEquals(Result.Invalid(R.string.enter_valid_aya), form(toSura = 0, toAya = "8").validate())
    }

    @Test
    fun `validating an empty aya asks for the interval`() {
        assertEquals(Result.Invalid(R.string.enter_repeat_interval), form(fromAya = "").validate())
    }

    @Test
    fun `validating an end sura before the start sura rejects the interval`() {
        assertEquals(Result.Invalid(R.string.invalid_repeat_interval), form(fromSura = 2, toSura = 1).validate())
    }

    @Test
    fun `validating an end aya before the start aya of the same sura asks for a valid aya`() {
        assertEquals(Result.Invalid(R.string.enter_valid_aya), form(fromAya = "10", toAya = "5").validate())
    }

    @Test
    fun `a valid form repeats between the picked suras and ayas`() {
        val repeat = form(fromSura = 1, fromAya = "5", toSura = 2, toAya = "3").repeat()

        assertEquals(listOf(2, 5, 3, 3), listOf(repeat.fromSura, repeat.fromAya, repeat.toSura, repeat.toAya))
    }

    @Test
    fun `a valid form counts aya ids across the suras before them`() {
        val repeat = form(fromSura = 1, fromAya = "5", toSura = 2, toAya = "3").repeat()

        assertEquals(listOf(7 + 5, 7 + 286 + 3), listOf(repeat.fromAyaId, repeat.toAyaId))
    }

    @Test
    fun `a valid form repeats the group the typed number of times`() {
        assertEquals(3, form().withGroupRepeat("3").repeat().groupRepeatNum)
    }

    @Test
    fun `an empty or zero group repeat repeats the group once`() {
        assertEquals(1, form().withGroupRepeat("0").repeat().groupRepeatNum)
    }

    @Test
    fun `the aya and group repeat counts come from their own fields`() {
        val repeat = form().withGroupRepeat("3").withAyaRepeat("5").repeat()

        assertEquals(5 to 3, repeat.ayaRepeatNum to repeat.groupRepeatNum)
    }

    @Test
    fun `an empty or zero aya repeat count repeats once`() {
        assertEquals(1, form().withAyaRepeat("").repeat().ayaRepeatNum)
        assertEquals(1, form().withAyaRepeat("0").repeat().ayaRepeatNum)
    }

    @Test
    fun `aya zero is invalid`() {
        assertTrue(form(fromAya = "0").fromAyaInvalid)
        assertTrue(form(toAya = "0").toAyaInvalid)
    }

    @Test
    fun `an aya still to be typed isn't marked invalid`() {
        assertFalse(form(fromAya = "").fromAyaInvalid)
    }

    @Test
    fun `a valid form keeps the typed delay`() {
        assertEquals(0, form().repeat().delayTime)
    }

    @Test
    fun `an empty delay is no delay`() {
        assertEquals(0, form().withDelay("").repeat().delayTime)
    }
}
