package app.quranhub.core.data.repository

import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class RecitationsRepositoryTest {

    private val snapshot = mockk<QuerySnapshot>(relaxed = true)
    private val db = mockk<FirebaseFirestore> {
        every { collection("recitations").document("hafs").collection("reciters").get() } returns Tasks.forResult(snapshot)
    }

    private suspend fun load(empty: Boolean, fromCache: Boolean) = runCatching {
        every { snapshot.isEmpty } returns empty
        every { snapshot.metadata.isFromCache } returns fromCache
        RecitationsRepository(db).getRecitersForRecitation("hafs")
    }

    @Test
    fun `an empty answer from the cache is a missing connection`() = runTest {
        assertTrue(load(empty = true, fromCache = true).exceptionOrNull() is IOException)
    }

    @Test
    fun `an empty answer from the server is an empty list`() = runTest {
        assertEquals(emptyList<Any>(), load(empty = true, fromCache = false).getOrThrow())
    }

    @Test
    fun `reciters from the cache are used`() = runTest {
        assertTrue(load(empty = false, fromCache = true).isSuccess)
    }
}
