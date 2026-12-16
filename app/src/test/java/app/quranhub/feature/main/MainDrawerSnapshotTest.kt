package app.quranhub.feature.main

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.testutil.ArabicRtl
import app.quranhub.testutil.RightToLeft
import app.quranhub.testutil.snapshotPaparazzi
import org.junit.Rule
import org.junit.Test

class MainDrawerSnapshotTest {

    @get:Rule
    val paparazzi = snapshotPaparazzi()

    @Test
    fun `drawer with the mushaf selected`() = paparazzi.snapshot {
        QuranhubTheme { MainDrawerContent(DrawerItem.Mushaf, {}, Modifier.background(Color.White)) }
    }

    @Test
    fun `drawer with bookmarks selected`() = paparazzi.snapshot {
        QuranhubTheme { MainDrawerContent(DrawerItem.Bookmarks, {}, Modifier.background(Color.White)) }
    }
}

class MainDrawerArabicSnapshotTest {

    @get:Rule
    val paparazzi = snapshotPaparazzi(ArabicRtl)

    @Test
    fun `drawer in arabic`() = paparazzi.snapshot {
        QuranhubTheme {
            RightToLeft { MainDrawerContent(DrawerItem.Mushaf, {}, Modifier.background(Color.White)) }
        }
    }
}
