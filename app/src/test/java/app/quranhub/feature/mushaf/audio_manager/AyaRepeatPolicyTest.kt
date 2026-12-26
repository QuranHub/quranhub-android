package app.quranhub.feature.mushaf.audio_manager

import app.quranhub.core.data.Constants
import app.quranhub.feature.mushaf.audio_manager.AyaRepeatPolicy.Next
import app.quranhub.feature.mushaf.model.RepeatModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AyaRepeatPolicyTest {

    private val policy = AyaRepeatPolicy()

    private fun repeat(from: Int = 5, to: Int = 7, ayaRepeat: Int = 1, groupRepeat: Int = 1, delay: Int = 0) =
        RepeatModel(
            fromAyaId = from, toAyaId = to, ayaRepeatNum = ayaRepeat, groupRepeatNum = groupRepeat, delayTime = delay
        )

    /** The ayas that play after [first], up to [count] of them. */
    private fun playedAfter(first: Int, count: Int): List<Int> =
        generateSequence(policy.next(first)) { policy.next(it.ayaId) }.take(count).map { it.ayaId }.toList()

    // region without a repeat

    @Test
    fun `the next aya follows at once`() {
        assertEquals(Next(6, delaySeconds = 0), policy.next(5))
    }

    @Test
    fun `nothing follows the Quran's last aya`() {
        assertNull(policy.next(Constants.Quran.NUM_OF_VERSES))
    }

    // endregion

    // region repeating an aya

    @Test
    fun `an aya repeated three times plays three times before the next`() {
        policy.start(repeat(ayaRepeat = 3))

        assertEquals(listOf(5, 5, 6, 6, 6, 7), playedAfter(5, count = 6))
    }

    @Test
    fun `the delay comes before every repeat`() {
        policy.start(repeat(ayaRepeat = 2, delay = 4))

        assertEquals(Next(5, delaySeconds = 4), policy.next(5))
    }

    @Test
    fun `the delay comes before the next aya of the group`() {
        policy.start(repeat(delay = 4))

        assertEquals(Next(6, delaySeconds = 4), policy.next(5))
    }

    // endregion

    // region repeating a group

    @Test
    fun `a group repeated twice starts over once and then goes on`() {
        policy.start(repeat(groupRepeat = 2))

        assertEquals(listOf(6, 7, 5, 6, 7, 8, 9), playedAfter(5, count = 7))
    }

    @Test
    fun `the delay comes before a group starts over`() {
        policy.start(repeat(from = 5, to = 5, groupRepeat = 2, delay = 4))

        assertEquals(Next(5, delaySeconds = 4), policy.next(5))
    }

    @Test
    fun `ayas repeat again in every round of the group`() {
        policy.start(repeat(from = 5, to = 6, ayaRepeat = 2, groupRepeat = 2))

        assertEquals(listOf(5, 6, 6, 5, 5, 6, 6, 7), playedAfter(5, count = 8))
    }

    @Test
    fun `a group that ends on the Quran's last aya repeats too`() {
        val last = Constants.Quran.NUM_OF_VERSES
        policy.start(repeat(from = last - 1, to = last, groupRepeat = 2))

        assertEquals(listOf(last, last - 1, last), playedAfter(last - 1, count = 5))
    }

    @Test
    fun `no delay is left once the group is over`() {
        policy.start(repeat(from = 5, to = 5, delay = 4))
        policy.next(5)

        assertEquals(Next(7, delaySeconds = 0), policy.next(6))
    }

    @Test
    fun `counts of zero play the group once`() {
        policy.start(repeat(ayaRepeat = 0, groupRepeat = 0))

        assertEquals(listOf(6, 7, 8), playedAfter(5, count = 3))
    }

    @Test
    fun `a new repeat starts its counts over`() {
        policy.start(repeat(from = 5, to = 5, groupRepeat = 2))
        policy.next(5)

        policy.start(repeat(from = 5, to = 5, groupRepeat = 2))

        assertEquals(listOf(5, 6), playedAfter(5, count = 2))
    }

    // endregion

    // region picking an aya

    @Test
    fun `picking an aya of the group keeps the repeat`() {
        policy.start(repeat(groupRepeat = 2))

        policy.onAyaPicked(7)

        assertEquals(5, policy.next(7)?.ayaId)
    }

    @Test
    fun `picking an aya of the group starts its own count over`() {
        policy.start(repeat(ayaRepeat = 2))
        policy.next(5)

        policy.onAyaPicked(6)

        assertEquals(listOf(6, 7), playedAfter(6, count = 2))
    }

    @Test
    fun `picking an aya before the group ends the repeat`() {
        policy.start(repeat(groupRepeat = 2))

        policy.onAyaPicked(4)

        assertEquals(listOf(5, 6, 7, 8), playedAfter(4, count = 4))
    }

    @Test
    fun `picking an aya after the group ends the repeat`() {
        policy.start(repeat(ayaRepeat = 2))

        policy.onAyaPicked(8)

        assertEquals(9, policy.next(8)?.ayaId)
    }

    // endregion
}
