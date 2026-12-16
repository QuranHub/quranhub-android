package app.quranhub

import coil3.ColorImage
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.test.FakeImageLoaderEngine

/** Serves a blank page for every image request, so the reader works offline. */
class TestQuranhubApplication : QuranhubApplication() {

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(FakeImageLoaderEngine.Builder().default(ColorImage(PAGE_COLOR, 1024, 1656)).build()) }
            .build()

    private companion object {
        const val PAGE_COLOR = 0xFFFFFFF0.toInt()
    }
}
