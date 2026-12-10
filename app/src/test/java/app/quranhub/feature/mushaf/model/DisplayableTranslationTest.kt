package app.quranhub.feature.mushaf.model

import app.quranhub.core.data.local.entity.TranslationBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Test

class DisplayableTranslationTest {

    private fun book(
        id: String = "book1",
        name: String = "Book One",
        status: Int = 0,
        percentage: Int = 0
    ) = TranslationBook(
        id = id,
        name = name,
        author = "Author",
        language = "en",
        fileDownloadPath = "path/$id",
        databaseName = "$id.db",
        downloadStatus = status,
        downloadLevelPercentage = percentage
    )

    @Test
    fun `constructor copies every field of the source book`() {
        val source = book(status = 2, percentage = 40)

        val displayable = DisplayableTranslation(source)

        assertEquals(source, displayable.translationBook)
        assertNotSame(source, displayable.translationBook)
    }

    @Test
    fun `changing the wrapper does not change the source book`() {
        val source = book(name = "Original", status = 1, percentage = 10)
        val displayable = DisplayableTranslation(source)

        displayable.name = "Changed"
        displayable.downloadStatus = 3
        displayable.downloadLevelPercentage = 99

        assertEquals(book(name = "Original", status = 1, percentage = 10), source)
    }

    @Test
    fun `changing the source book after wrapping does not change the wrapper`() {
        val source = book(name = "Original")
        val displayable = DisplayableTranslation(source)

        source.name = "Changed"

        assertEquals("Original", displayable.name)
    }

    @Test
    fun `property setters write through to the wrapped book`() {
        val displayable = DisplayableTranslation(book())

        displayable.downloadStatus = 3
        displayable.downloadLevelPercentage = 75

        assertEquals(3, displayable.translationBook.downloadStatus)
        assertEquals(75, displayable.translationBook.downloadLevelPercentage)
    }

    @Test
    fun `items with the same id, status and percentage are equal even when other fields differ`() {
        val a = DisplayableTranslation(book(name = "Name A", status = 1, percentage = 50))
        val b = DisplayableTranslation(book(name = "Name B", status = 1, percentage = 50))
            .apply { author = "Someone else"; language = "fr" }

        assertEquals(a, b)
    }

    @Test
    fun `equal items have the same hash code`() {
        val a = DisplayableTranslation(book(name = "Name A", status = 1, percentage = 50))
        val b = DisplayableTranslation(book(name = "Name B", status = 1, percentage = 50))

        assertEquals(a.hashCode(), b.hashCode())
    }

    @Test
    fun `items with different ids are not equal`() {
        assertNotEquals(
            DisplayableTranslation(book(id = "a")),
            DisplayableTranslation(book(id = "b"))
        )
    }

    @Test
    fun `items with different download status are not equal`() {
        assertNotEquals(
            DisplayableTranslation(book(status = 0)),
            DisplayableTranslation(book(status = 1))
        )
    }

    @Test
    fun `items with different download percentage are not equal`() {
        assertNotEquals(
            DisplayableTranslation(book(percentage = 10)),
            DisplayableTranslation(book(percentage = 11))
        )
    }

    @Test
    fun `item is not equal to a plain translation book with the same data`() {
        val source = book()

        assertNotEquals(DisplayableTranslation(source), source)
    }
}
