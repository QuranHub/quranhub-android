package app.quranhub.feature.mushaf.reader

import androidx.annotation.StringRes
import app.quranhub.R
import app.quranhub.feature.mushaf.audio.RepeatModel

/**
 * The aya repeat dialog's fields. Suras are indexes into [suraAyaCounts] (sura number - 1); the
 * numbers stay text as typed.
 */
data class AyaRepeatForm(
    val suraAyaCounts: List<Int>,
    val fromSura: Int,
    val fromAya: String,
    val toSura: Int,
    val toAya: String,
    val groupRepeat: String = "1",
    val ayaRepeat: String = "1",
    val delay: String = "0",
) {
    sealed interface Result {
        data class Valid(val repeat: RepeatModel) : Result
        data class Invalid(@StringRes val message: Int) : Result
    }

    val fromAyaInvalid: Boolean get() = isInvalid(fromAya, fromSura)

    val toAyaInvalid: Boolean get() = isInvalid(toAya, toSura)

    /** A new start sura starts at its first aya. */
    fun withFromSura(sura: Int) = copy(fromSura = sura, fromAya = "1")

    /** A new end sura ends at its last aya. */
    fun withToSura(sura: Int) = copy(toSura = sura, toAya = suraAyaCounts[sura].toString())

    fun withFromAya(text: String) = copy(fromAya = digits(text, AYA_DIGITS))

    fun withToAya(text: String) = copy(toAya = digits(text, AYA_DIGITS))

    fun withGroupRepeat(text: String) = copy(groupRepeat = digits(text, COUNT_DIGITS))

    fun withAyaRepeat(text: String) = copy(ayaRepeat = digits(text, COUNT_DIGITS))

    fun withDelay(text: String) = copy(delay = digits(text, COUNT_DIGITS))

    fun validate(): Result {
        val from = fromAya.toIntOrNull()
        val to = toAya.toIntOrNull()
        return when {
            fromAyaInvalid || toAyaInvalid -> Result.Invalid(R.string.enter_valid_aya)
            from == null || to == null -> Result.Invalid(R.string.enter_repeat_interval)
            fromSura > toSura -> Result.Invalid(R.string.invalid_repeat_interval)
            fromSura == toSura && from > to -> Result.Invalid(R.string.enter_valid_aya)
            else -> {
                Result.Valid(
                    RepeatModel(
                        fromSura = fromSura + 1,
                        fromAya = from,
                        fromAyaId = ayaId(fromSura, from),
                        toSura = toSura + 1,
                        toAya = to,
                        toAyaId = ayaId(toSura, to),
                        groupRepeatNum = repeats(groupRepeat),
                        ayaRepeatNum = repeats(ayaRepeat),
                        delayTime = delay.toIntOrNull() ?: 0,
                    )
                )
            }
        }
    }

    /** An aya still to be typed isn't invalid yet. */
    private fun isInvalid(aya: String, sura: Int) = aya.toIntOrNull()?.let { it !in 1..suraAyaCounts[sura] } ?: false

    private fun repeats(text: String) = text.toIntOrNull()?.takeIf { it != 0 } ?: 1

    private fun ayaId(sura: Int, aya: Int) = aya + suraAyaCounts.take(sura).sum()

    private fun digits(text: String, max: Int) = text.filter(Char::isDigit).take(max)

    companion object {
        const val AYA_DIGITS = 3
        const val COUNT_DIGITS = 2

        /** Repeats from [sura]'s [suraAya] to the sura's end, or the first aya when no aya is selected. */
        fun startingAt(suraAyaCounts: List<Int>, sura: Int?, suraAya: Int?): AyaRepeatForm =
            if (sura == null || suraAya == null) {
                AyaRepeatForm(suraAyaCounts, fromSura = 0, fromAya = "1", toSura = 0, toAya = "1")
            } else {
                AyaRepeatForm(
                    suraAyaCounts,
                    fromSura = sura - 1,
                    fromAya = suraAya.toString(),
                    toSura = sura - 1,
                    toAya = suraAyaCounts[sura - 1].toString(),
                )
            }
    }
}
