package app.quranhub.feature.main

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranhub.R
import app.quranhub.core.ui.theme.QuranhubColors

val DrawerWidth = 320.dp

private val SelectedItemBackground = Color(0x1F2196F3)

@StringRes
private fun DrawerItem.title(): Int = when (this) {
    DrawerItem.Mushaf -> R.string.mushaf
    DrawerItem.Index -> R.string.fehris_menu
    DrawerItem.Topics -> R.string.topics_menu
    DrawerItem.Library -> R.string.library_menu
    DrawerItem.Bookmarks -> R.string.fwasil_menu
    DrawerItem.Notes -> R.string.notes_menu
    DrawerItem.Settings -> R.string.settings_menu
    DrawerItem.Downloads -> R.string.downloads_menu
}

@DrawableRes
private fun DrawerItem.icon(selected: Boolean): Int = when (this) {
    DrawerItem.Mushaf -> if (selected) R.drawable.read_quran_sidemenu_orange else R.drawable.read_quran_sidemenu_green
    DrawerItem.Index -> if (selected) R.drawable.index_gold_sidemenu_ic else R.drawable.index_green_sidemenu_ic
    DrawerItem.Topics -> if (selected) R.drawable.topics_gold_sidemenu_ic else R.drawable.topics_green_sidemenu_ic
    DrawerItem.Library -> if (selected) R.drawable.library_gold_sidemenu_ic else R.drawable.library_green_sidemenu_ic
    DrawerItem.Bookmarks -> if (selected) R.drawable.bookmark_gold_sidemenu_ic else R.drawable.bookmark_green_sidemenu_ic
    DrawerItem.Notes -> if (selected) R.drawable.notes_gold_sidemenu_ic else R.drawable.notes_green_sidemenu_ic
    DrawerItem.Settings -> if (selected) R.drawable.settings_gold_sidemenu_ic else R.drawable.settings_green_sidemenu_ic
    DrawerItem.Downloads -> if (selected) R.drawable.downloads_gold_sidemenu_ic else R.drawable.downloads_green_sidemenu_ic
}

/** The drawer's header and items; a divider separates Settings and Downloads from the screens. */
@Composable
fun MainDrawerContent(
    selected: DrawerItem,
    onItemClick: (DrawerItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .width(DrawerWidth)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        DrawerHeader()
        HorizontalDivider()
        DrawerItem.entries.forEach { item ->
            if (item == DrawerItem.Settings) HorizontalDivider()
            DrawerItemRow(item, selected = item == selected, onClick = { onItemClick(item) })
        }
    }
}

@Composable
private fun DrawerHeader() {
    Row(
        Modifier
            .statusBarsPadding()
            .padding(start = 24.dp, top = 32.dp, end = 24.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painterResource(R.drawable.quranhub_logo_144dp),
            contentDescription = null,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(R.string.quranhub),
            color = QuranhubColors.Primary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun DrawerItemRow(item: DrawerItem, selected: Boolean, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = {
            Text(
                stringResource(item.title()),
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 14.sp,
                maxLines = 1,
            )
        },
        icon = {
            Icon(
                painterResource(item.icon(selected)),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                // A tint would fill the white calligraphy of the mushaf icon.
                tint = if (selected || item == DrawerItem.Mushaf) Color.Unspecified else QuranhubColors.Primary,
            )
        },
        selected = selected,
        onClick = onClick,
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = SelectedItemBackground,
            unselectedContainerColor = Color.Transparent,
            selectedTextColor = QuranhubColors.Accent,
            unselectedTextColor = QuranhubColors.Primary,
        ),
    )
}
