package app.quranhub.core.data.model

import app.quranhub.core.data.local.entity.Translation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TafseerModelTest {

    private fun translation(index: Int, text: String) =
        Translation(index = index, sura = 1, aya = index, text = text)

    private fun aya(text: String, pureText: String = "pure $text") =
        TafseerModel(text = text, tafseer = "", pureText = pureText)

    @Test
    fun `map pairs translations and ayas by position`() {
        val result = TafseerModel.map(
            translations = listOf(translation(1, "t1"), translation(2, "t2")),
            ayasTafseer = listOf(aya("a1"), aya("a2"))
        )

        assertEquals(
            listOf(
                TafseerModel(text = "a1", tafseer = "t1", pureText = "pure a1"),
                TafseerModel(text = "a2", tafseer = "t2", pureText = "pure a2")
            ),
            result
        )
    }

    @Test
    fun `map takes tafseer from the translation and ignores the tafseer already on the aya`() {
        val ayaWithOldTafseer = TafseerModel(text = "a1", tafseer = "old", pureText = "p1")

        val result = TafseerModel.map(listOf(translation(1, "new")), listOf(ayaWithOldTafseer))

        assertEquals("new", result.single().tafseer)
    }

    @Test
    fun `map stops at the shorter list when there are fewer translations`() {
        val result = TafseerModel.map(
            translations = listOf(translation(1, "t1")),
            ayasTafseer = listOf(aya("a1"), aya("a2"), aya("a3"))
        )

        assertEquals(listOf("a1"), result.map { it.text })
    }

    @Test
    fun `map stops at the shorter list when there are fewer ayas`() {
        val result = TafseerModel.map(
            translations = listOf(translation(1, "t1"), translation(2, "t2"), translation(3, "t3")),
            ayasTafseer = listOf(aya("a1"), aya("a2"))
        )

        assertEquals(listOf("t1", "t2"), result.map { it.tafseer })
    }

    @Test
    fun `map returns an empty list when there are no translations`() {
        assertTrue(TafseerModel.map(emptyList(), listOf(aya("a1"))).isEmpty())
    }

    @Test
    fun `map returns an empty list when there are no ayas`() {
        assertTrue(TafseerModel.map(listOf(translation(1, "t1")), emptyList()).isEmpty())
    }

    @Test
    fun `mapped models start collapsed`() {
        val expandableSource = aya("a1").apply { isExpandable = true }

        val result = TafseerModel.map(listOf(translation(1, "t1")), listOf(expandableSource))

        assertFalse(result.single().isExpandable)
    }
}
