package app.quranhub.feature.downloads

import androidx.annotation.PluralsRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.feature.downloads.DownloadsNavState.Companion.TAB_AUDIO
import app.quranhub.feature.downloads.model.DisplayableDownload
import app.quranhub.feature.downloads.viewmodel.DownloadsQuranImagesViewModel.QuranImagesUiState
import app.quranhub.feature.downloads.viewmodel.DownloadsUiState

private val ListDivider = Color(0xFFDDDDDD)
private val UnselectedTab = Color(0xFF757575)
private val DownloadBlue = Color(0xFF0099CC)
private val DownloadGreen = Color(0xFF99CC00)
private val ProgressTrack = Color(0xFFDEDEDE)
private val SecondaryText = Color(0xFF49454F)

/** Toolbar, tabs and the selected tab's [content]. */
@Composable
fun DownloadsManagerScreen(
    selectedTab: Int,
    editable: Boolean,
    onTabSelected: (Int) -> Unit,
    onEditClick: () -> Unit,
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier.fillMaxSize().background(Color.White)) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(QuranhubColors.Primary)
                .statusBarsPadding()
                .height(64.dp)
                .padding(start = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onNavigateUp) {
                Icon(
                    painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.back),
                    tint = Color.White,
                )
            }
            Text(
                text = stringResource(
                    if (editable) R.string.downloads_manager_edit_title
                    else R.string.downloads_manager_title
                ),
                modifier = Modifier.weight(1f).padding(start = 8.dp),
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (selectedTab == TAB_AUDIO) {
                IconButton(onClick = onEditClick) {
                    Image(
                        painterResource(if (editable) R.drawable.check_gold_ic else R.drawable.edit_gold_ic),
                        contentDescription = stringResource(if (editable) R.string.finish else R.string.edit),
                    )
                }
            }
        }
        SecondaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.White,
            indicator = {
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(selectedTab),
                    height = 3.dp,
                    color = QuranhubColors.Primary,
                )
            },
            divider = {},
        ) {
            listOf(R.string.tab_download_quran_images, R.string.tab_download_audio)
                .forEachIndexed { index, label ->
                    Tab(
                        selected = index == selectedTab,
                        onClick = { onTabSelected(index) },
                        selectedContentColor = QuranhubColors.Primary,
                        unselectedContentColor = UnselectedTab,
                    ) {
                        Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(label).uppercase(),
                                fontSize = 13.sp,
                                letterSpacing = 0.08.em,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

/** A downloads list; [downloadedAmount] words the rows' counts. */
@Composable
fun <Id : Any> DownloadsListScreen(
    state: DownloadsUiState<Id>,
    description: String,
    @PluralsRes downloadedAmount: Int?,
    editable: Boolean,
    onItemClick: ((Id) -> Unit)?,
    onActionClick: (Id) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        Description(description)
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 5.dp)) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
                items(state.downloads, key = { it.id }) { download ->
                    DownloadRow(
                        download = download,
                        amount = download.downloadedCount?.let { count ->
                            downloadedAmount?.let { pluralStringResource(it, count, count) }
                        },
                        editable = editable,
                        onClick = onItemClick?.let { { it(download.id) } },
                        onActionClick = { onActionClick(download.id) },
                    )
                    HorizontalDivider(thickness = 1.dp, color = ListDivider)
                }
            }
            if (state.loading) {
                CircularProgressIndicator(
                    Modifier.align(Alignment.Center).size(48.dp),
                    color = QuranhubColors.Accent,
                )
            }
        }
    }
}

@Composable
private fun Description(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 9.dp),
        color = SecondaryText,
        fontSize = 14.sp,
    )
}

@Composable
private fun DownloadRow(
    download: DisplayableDownload<*>,
    amount: String?,
    editable: Boolean,
    onClick: (() -> Unit)?,
    onActionClick: () -> Unit,
) {
    val actionVisible = if (editable) download.isDeletable else download.isDownloadable
    Row(
        Modifier.fillMaxWidth().padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier.semantics(mergeDescendants = true) {})
                .padding(end = 19.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = download.name,
                modifier = Modifier.weight(1f).padding(end = 5.dp),
                color = QuranhubColors.Primary,
                fontSize = 14.sp,
            )
            Text(
                text = amount.orEmpty(),
                color = QuranhubColors.PrimaryLight,
                fontSize = 14.sp,
            )
        }
        Box(Modifier.size(48.dp)) {
            if (actionVisible) {
                IconButton(onClick = onActionClick) {
                    Image(
                        painterResource(if (editable) R.drawable.ic_delete else R.drawable.ic_download),
                        contentDescription =
                            "${stringResource(if (editable) R.string.delete else R.string.download)} ${download.name}",
                    )
                }
            }
        }
    }
}

/** Mushaf choice plus the button that caches all its page images. */
@Composable
fun DownloadsQuranImagesScreen(
    state: QuranImagesUiState,
    onRecitationSelected: (recitationId: Int) -> Unit,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        Description(stringResource(R.string.download_quran_images_description))
        RecitationOption(
            stringResource(R.string.hafs_recitation),
            state.recitationId == Constants.Recitation.HAFS_ID,
        ) { onRecitationSelected(Constants.Recitation.HAFS_ID) }
        RecitationOption(
            stringResource(R.string.warsh_recitation),
            state.recitationId == Constants.Recitation.WARSH_ID,
        ) { onRecitationSelected(Constants.Recitation.WARSH_ID) }
        Box(
            Modifier.fillMaxWidth().padding(19.dp).height(64.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (state.downloading) {
                CircularProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier
                        .size(64.dp)
                        .background(Color.White, CircleShape),
                    color = DownloadBlue,
                    strokeWidth = 4.dp,
                    trackColor = ProgressTrack,
                    gapSize = 0.dp,
                )
            } else {
                Button(
                    onClick = onDownloadClick,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(16.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.completed) DownloadGreen else DownloadBlue,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(
                        stringResource(
                            if (state.completed) R.string.download_complete else R.string.download
                        ),
                        fontSize = 18.sp,
                    )
                }
            }
        }
        if (state.downloading) {
            Text(
                text = "${state.loadedPages}/${Constants.Quran.NUM_OF_PAGES}",
                modifier = Modifier.fillMaxWidth().padding(19.dp),
                color = SecondaryText,
                textAlign = TextAlign.Center,
                fontSize = 14.sp,
            )
            Text(
                text = stringResource(R.string.wait_download),
                modifier = Modifier.fillMaxWidth().padding(19.dp),
                color = SecondaryText,
                textAlign = TextAlign.Center,
                fontSize = 14.sp,
            )
        }
    }
}

@Composable
private fun RecitationOption(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 10.dp, top = 10.dp)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text, color = QuranhubColors.Primary, fontSize = 14.sp)
        if (selected) {
            Image(painterResource(R.drawable.check_gold_ic), contentDescription = null)
        }
    }
}
