package app.quranhub.core.data.repository

import app.quranhub.core.data.model.ReciterModel
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.toObjects
import kotlinx.coroutines.tasks.await
import java.io.IOException

/** Source of the remote reciters of a recitation. */
interface RemoteReciters {
    suspend fun getRecitersForRecitation(recitationKey: String): List<ReciterModel>
}

class RecitationsRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : RemoteReciters {

    override suspend fun getRecitersForRecitation(recitationKey: String): List<ReciterModel> {
        val reciters = db.collection("recitations").document(recitationKey).collection("reciters").get().await()
        // Offline, Firestore doesn't fail: it answers with what it has, which is nothing before the first load.
        if (reciters.isEmpty && reciters.metadata.isFromCache) throw IOException("No reciters without a connection")
        return reciters.toObjects<ReciterModel>()
    }
}
