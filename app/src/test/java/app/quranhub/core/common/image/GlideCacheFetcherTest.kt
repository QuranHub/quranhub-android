package app.quranhub.core.common.image

import android.content.Context
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.toUri
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GlideCacheFetcherTest {

    @get:Rule
    val cacheDir = TemporaryFolder()

    private val pageUrl = "https://www.quranhub.app/quran-pages-images/ayat/warsh/224.png"
    private val context = mockk<Context>(relaxed = true)
    private val options = Options(context)
    private val imageLoader = mockk<ImageLoader>()
    private val factory by lazy { GlideCacheFetcher.Factory(cacheDir.root) }

    @Test
    fun `a cached page is stored under the sha-256 of its url`() {
        assertEquals(
            "a56fbbc6f47db72141f660f38029921c22a1678dd0cb5e3b52c128c2bcb4ac7f.0",
            GlideCacheFetcher.fileName(pageUrl)
        )
    }

    @Test
    fun `a page Glide cached is read from its cache file`() = runTest {
        val cached = cacheDir.newFile(GlideCacheFetcher.fileName(pageUrl))

        val result = factory.create(pageUrl.toUri(), options, imageLoader)!!.fetch() as SourceFetchResult

        assertEquals(DataSource.DISK, result.dataSource)
        assertEquals(cached.path, result.source.file().toString())
    }

    @Test
    fun `a page Glide never cached is left to the network`() = runTest {
        assertNull(factory.create(pageUrl.toUri(), options, imageLoader)!!.fetch())
    }

    @Test
    fun `a non-network uri is not handled`() {
        assertNull(factory.create("file:///sdcard/page.png".toUri(), options, imageLoader))
    }
}
