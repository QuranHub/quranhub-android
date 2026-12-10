package app.quranhub.feature.mushaf.audio_manager

import app.quranhub.core.data.Constants
import app.quranhub.feature.mushaf.audio_manager.AyaRepeatPolicy.Decision
import app.quranhub.feature.mushaf.model.RepeatModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AyaRepeatPolicyTest {

    private val policy = AyaRepeatPolicy()

    @Before
    fun setUp() = resetSharedModel()

    @After
    fun tearDown() = resetSharedModel()

    private fun resetSharedModel() {
        SharedRepeatModel.repeatModel = null
        SharedRepeatModel.isRepeatModelChanged = false
    }

    private fun repeat(
        from: Int = 5,
        to: Int = 7,
        ayaRepeat: Int = 1,
        groupRepeat: Int = 1,
        delay: Int = 0
    ) = RepeatModel(
        fromAyaId = from, toAyaId = to, ayaRepeatNum = ayaRepeat, groupRepeatNum = groupRepeat, delayTime = delay
    )

    /** Like selecting the repeat in the UI: sets the shared model and flags it as new. */
    private fun selectRepeat(model: RepeatModel) {
        SharedRepeatModel.repeatModel = model
        SharedRepeatModel.isRepeatModelChanged = true
    }

    /** Decisions for `completions` consecutive completions of the same aya (the aya is not reloaded). */
    private fun completionsOf(ayaId: Int, completions: Int) = List(completions) { policy.onCompletion(ayaId) }

    // region no action / no repeat

    @Test
    fun `the last aya of the Quran needs no action`() {
        assertEquals(Decision.None, policy.onCompletion(Constants.Quran.NUM_OF_VERSES))
    }

    @Test
    fun `the last aya needs no action even inside a repeat range`() {
        selectRepeat(repeat(from = 6230, to = Constants.Quran.NUM_OF_VERSES, ayaRepeat = 3))

        assertEquals(Decision.None, policy.onCompletion(Constants.Quran.NUM_OF_VERSES))
    }

    @Test
    fun `the last aya does not apply the repeat reset rules`() {
        selectRepeat(repeat())

        policy.onCompletion(Constants.Quran.NUM_OF_VERSES)

        assertTrue(SharedRepeatModel.isRepeatModelChanged)
        assertNotNull(SharedRepeatModel.repeatModel)
    }

    @Test
    fun `the aya before the last one plays the next aya`() {
        assertEquals(
            Decision.PlayNext(0),
            policy.onCompletion(Constants.Quran.NUM_OF_VERSES - 1)
        )
    }

    @Test
    fun `without a repeat model every aya plays the next one immediately`() {
        listOf(1, 2, 114, 3000, 6235).forEach { ayaId ->
            assertEquals("aya $ayaId", Decision.PlayNext(0), policy.onCompletion(ayaId))
        }
    }

    // endregion

    // region aya repeat

    @Test
    fun `repeating an aya once means it moves on right away`() {
        selectRepeat(repeat(ayaRepeat = 1))

        assertEquals(Decision.PlayNext(0), policy.onCompletion(5))
    }

    @Test
    fun `an aya repeated N times repeats until the counter reaches N and then moves on`() {
        selectRepeat(repeat(ayaRepeat = 3))

        assertEquals(
            listOf(Decision.RepeatAya(0), Decision.RepeatAya(0), Decision.PlayNext(0)),
            completionsOf(5, 3)
        )
    }

    @Test
    fun `the aya repeat counter counts the plays`() {
        selectRepeat(repeat(ayaRepeat = 3))

        policy.onCompletion(5)

        assertEquals(2, policy.ayaRepeatNumber)
    }

    @Test
    fun `a delay is carried by every repeat and by moving on`() {
        selectRepeat(repeat(ayaRepeat = 2, delay = 4))

        assertEquals(
            listOf(Decision.RepeatAya(4), Decision.PlayNext(4)),
            completionsOf(5, 2)
        )
    }

    @Test
    fun `a zero delay means no waiting`() {
        selectRepeat(repeat(ayaRepeat = 2, delay = 0))

        assertEquals(
            listOf(Decision.RepeatAya(0), Decision.PlayNext(0)),
            completionsOf(5, 2)
        )
    }

    @Test
    fun `a new aya starting resets only the aya repeat counter`() {
        selectRepeat(repeat(from = 5, to = 7, ayaRepeat = 3, groupRepeat = 2))
        completionsOf(5, 2)
        completionsOf(7, 1)

        policy.resetAyaRepeatNumber()

        assertEquals(1, policy.ayaRepeatNumber)
        assertEquals(2, policy.groupRepeatNumber)
    }

    @Test
    fun `after the aya counter is reset the next aya repeats again`() {
        selectRepeat(repeat(ayaRepeat = 2))
        assertEquals(listOf(Decision.RepeatAya(0), Decision.PlayNext(0)), completionsOf(5, 2))

        policy.resetAyaRepeatNumber()

        assertEquals(listOf(Decision.RepeatAya(0), Decision.PlayNext(0)), completionsOf(6, 2))
    }

    @Test
    fun `KNOWN ISSUE an aya repeat count of zero never reaches the counter so the aya repeats forever`() {
        // The repeat dialog coerces 0 to 1, so this is not reachable from the UI; the policy itself
        // compares with != instead of <.
        selectRepeat(repeat(ayaRepeat = 0))

        val decisions = completionsOf(5, 20)

        assertEquals(List(20) { Decision.RepeatAya(0) }, decisions)
    }

    // endregion

    // region group repeat

    @Test
    fun `the last aya of the group finishes the group until the group count is reached`() {
        selectRepeat(repeat(from = 5, to = 7, ayaRepeat = 1, groupRepeat = 2))

        assertEquals(Decision.FinishGroup(0), policy.onCompletion(7))
    }

    @Test
    fun `after the last group round the last aya moves on`() {
        selectRepeat(repeat(from = 5, to = 7, ayaRepeat = 1, groupRepeat = 2))

        assertEquals(listOf(Decision.FinishGroup(0), Decision.PlayNext(0)), completionsOf(7, 2))
    }

    @Test
    fun `a group delay is carried by the group repeat`() {
        selectRepeat(repeat(from = 5, to = 7, groupRepeat = 3, delay = 2))

        assertEquals(Decision.FinishGroup(2), policy.onCompletion(7))
    }

    @Test
    fun `ayas inside the group before the last one just move on`() {
        selectRepeat(repeat(from = 5, to = 7, groupRepeat = 3))

        assertEquals(Decision.PlayNext(0), policy.onCompletion(6))
    }

    @Test
    fun `the group repeat counter counts the finished rounds`() {
        selectRepeat(repeat(from = 5, to = 7, groupRepeat = 3))

        policy.onCompletion(7)

        assertEquals(2, policy.groupRepeatNumber)
    }

    @Test
    fun `a single aya group repeats its aya then finishes the group then moves on`() {
        selectRepeat(repeat(from = 5, to = 5, ayaRepeat = 2, groupRepeat = 2))

        val first = completionsOf(5, 2)
        policy.resetAyaRepeatNumber() // the service reloads the aya when the group restarts
        val second = completionsOf(5, 2)

        assertEquals(listOf(Decision.RepeatAya(0), Decision.FinishGroup(0)), first)
        assertEquals(listOf(Decision.RepeatAya(0), Decision.PlayNext(0)), second)
    }

    @Test
    fun `at the end of the group the aya repeat is decided before the group repeat`() {
        selectRepeat(repeat(from = 5, to = 7, ayaRepeat = 2, groupRepeat = 2))

        assertEquals(Decision.RepeatAya(0), policy.onCompletion(7))
    }

    @Test
    fun `KNOWN ISSUE a group repeat count of zero never reaches the counter so the group repeats forever`() {
        // The repeat dialog coerces 0 to 1, so this is not reachable from the UI.
        selectRepeat(repeat(from = 5, to = 7, ayaRepeat = 1, groupRepeat = 0))

        assertEquals(List(10) { Decision.FinishGroup(0) }, completionsOf(7, 10))
    }

    // endregion

    // region reset rules

    @Test
    fun `a changed repeat model resets both counters and clears the changed flag`() {
        selectRepeat(repeat(from = 5, to = 7, ayaRepeat = 3, groupRepeat = 3))
        completionsOf(5, 2)
        completionsOf(7, 1)
        SharedRepeatModel.isRepeatModelChanged = true

        policy.checkSelectedAya(6)

        assertEquals(1, policy.ayaRepeatNumber)
        assertEquals(1, policy.groupRepeatNumber)
        assertFalse(SharedRepeatModel.isRepeatModelChanged)
    }

    @Test
    fun `a changed repeat model is kept when the aya is inside its range`() {
        val model = repeat(from = 5, to = 7)
        selectRepeat(model)

        policy.checkSelectedAya(6)

        assertSame(model, SharedRepeatModel.repeatModel)
    }

    @Test
    fun `a completion applies the changed flag before deciding`() {
        selectRepeat(repeat(from = 5, to = 7, ayaRepeat = 2))
        completionsOf(5, 1)
        SharedRepeatModel.isRepeatModelChanged = true

        val decision = policy.onCompletion(5)

        assertEquals(Decision.RepeatAya(0), decision)
        assertEquals(2, policy.ayaRepeatNumber)
        assertFalse(SharedRepeatModel.isRepeatModelChanged)
    }

    @Test
    fun `without a change the counters are left alone by the check`() {
        selectRepeat(repeat(from = 5, to = 7, ayaRepeat = 3))
        policy.checkSelectedAya(5)
        completionsOf(5, 2)

        policy.checkSelectedAya(5)

        assertEquals(3, policy.ayaRepeatNumber)
    }

    @Test
    fun `selecting an aya before the range clears the model and resets the counters`() {
        selectRepeat(repeat(from = 5, to = 7, ayaRepeat = 3, groupRepeat = 3))
        policy.checkSelectedAya(5)
        completionsOf(5, 2)
        completionsOf(7, 1)

        policy.checkSelectedAya(4)

        assertNull(SharedRepeatModel.repeatModel)
        assertEquals(1, policy.ayaRepeatNumber)
        assertEquals(1, policy.groupRepeatNumber)
    }

    @Test
    fun `selecting an aya after the range clears the model and resets the counters`() {
        selectRepeat(repeat(from = 5, to = 7, ayaRepeat = 3, groupRepeat = 3))
        policy.checkSelectedAya(5)
        completionsOf(5, 2)

        policy.checkSelectedAya(8)

        assertNull(SharedRepeatModel.repeatModel)
        assertEquals(1, policy.ayaRepeatNumber)
    }

    @Test
    fun `the first and last aya of the range keep the model`() {
        val model = repeat(from = 5, to = 7)
        selectRepeat(model)

        policy.checkSelectedAya(5)
        policy.checkSelectedAya(7)

        assertSame(model, SharedRepeatModel.repeatModel)
    }

    @Test
    fun `without a repeat model the check changes nothing`() {
        policy.checkSelectedAya(100)

        assertNull(SharedRepeatModel.repeatModel)
        assertEquals(1, policy.ayaRepeatNumber)
        assertEquals(1, policy.groupRepeatNumber)
    }

    @Test
    fun `an aya completing after the range plays on without the old delay`() {
        selectRepeat(repeat(from = 5, to = 7, ayaRepeat = 3, delay = 9))
        policy.checkSelectedAya(5)

        assertEquals(Decision.PlayNext(0), policy.onCompletion(8))
        assertNull(SharedRepeatModel.repeatModel)
    }

    // endregion

    // region full flows

    /**
     * Plays the repeat the way the service does: an aya completion either repeats the aya, restarts
     * the group at its first aya, or moves to the next aya (which resets the aya repeat counter).
     * Returns the played aya ids, starting with [start], until a completion beyond [limit] plays.
     */
    private fun playedAyas(start: Int, limit: Int): List<Int> {
        val played = mutableListOf<Int>()
        var aya = start
        policy.checkSelectedAya(aya)
        policy.resetAyaRepeatNumber()
        while (played.size < limit) {
            played += aya
            when (policy.onCompletion(aya)) {
                is Decision.RepeatAya -> Unit
                is Decision.FinishGroup -> {
                    aya = SharedRepeatModel.repeatModel!!.fromAyaId
                    policy.checkSelectedAya(aya)
                    policy.resetAyaRepeatNumber()
                }
                is Decision.PlayNext -> {
                    aya++
                    policy.resetAyaRepeatNumber()
                }
                Decision.None -> return played
            }
        }
        return played
    }

    @Test
    fun `repeating each aya twice and the group twice plays the expected sequence`() {
        selectRepeat(repeat(from = 5, to = 6, ayaRepeat = 2, groupRepeat = 2))

        assertEquals(listOf(5, 5, 6, 6, 5, 5, 6, 6, 7, 8), playedAyas(start = 5, limit = 10))
    }

    @Test
    fun `repeating the group three times without aya repeat plays it three times then continues`() {
        selectRepeat(repeat(from = 5, to = 6, ayaRepeat = 1, groupRepeat = 3))

        assertEquals(listOf(5, 6, 5, 6, 5, 6, 7, 8), playedAyas(start = 5, limit = 8))
    }

    @Test
    fun `after the repeat range is left the repeat model is gone and ayas play once`() {
        selectRepeat(repeat(from = 5, to = 6, ayaRepeat = 2, groupRepeat = 1, delay = 3))

        playedAyas(start = 5, limit = 5)

        assertNull(SharedRepeatModel.repeatModel)
        assertEquals(Decision.PlayNext(0), policy.onCompletion(20))
    }

    // endregion
}
