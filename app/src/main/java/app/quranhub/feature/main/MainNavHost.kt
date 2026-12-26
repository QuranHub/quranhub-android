package app.quranhub.feature.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.quranhub.R
import app.quranhub.feature.downloads.DownloadsDestination
import app.quranhub.feature.main.Destination.Reader
import app.quranhub.feature.mushaf.bookmarks.BookmarksDestination
import app.quranhub.feature.mushaf.common.OpenAya
import app.quranhub.feature.mushaf.index.SuraJuzIndexDestination
import app.quranhub.feature.mushaf.notes.NotesDestination
import app.quranhub.feature.mushaf.reader.MushafReaderDestination
import app.quranhub.feature.mushaf.reader.ReaderNavigation
import app.quranhub.feature.mushaf.search.SearchDestination
import app.quranhub.feature.mushaf.tafsir.TafseerArgs
import app.quranhub.feature.mushaf.tafsir.TafseerDestination
import app.quranhub.feature.mushaf.tafsir.TranslationsLibraryDestination
import app.quranhub.feature.mushaf.topics.TopicAyasDestination
import app.quranhub.feature.mushaf.topics.TopicsDestination
import app.quranhub.feature.onboarding.FirstTimeWizardDestination
import app.quranhub.feature.settings.SettingsDestination
import kotlinx.coroutines.launch

/**
 * The drawer around the back stack's screens. [onRestart] relaunches the app after a language
 * change, reopening Settings when it is true; [onLightTopBarChanged] picks the status bar icons.
 * A refused notification permission shows a snackbar whose action calls [onOpenNotificationSettings].
 */
@Composable
fun MainNavHost(
    viewModel: MainViewModel,
    onRestart: (reopenSettings: Boolean) -> Unit,
    onOnboardingFinished: () -> Unit,
    onLightTopBarChanged: (Boolean) -> Unit,
    onOpenNotificationSettings: () -> Unit,
) {
    val backStack by viewModel.backStack.collectAsStateWithLifecycle()
    val selectedItem by viewModel.selectedDrawerItem.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val canGoBack by viewModel.canGoBack.collectAsStateWithLifecycle()
    val drawerAvailable by viewModel.drawerAvailable.collectAsStateWithLifecycle()
    val top = backStack.last()
    val currentOnLightTopBarChanged by rememberUpdatedState(onLightTopBarChanged)
    LaunchedEffect(top is Reader) { currentOnLightTopBarChanged(top is Reader) }

    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
    val back: () -> Unit = viewModel::back

    val snackbarHostState = remember { SnackbarHostState() }
    val deniedMessage = stringResource(R.string.msg_notification_permission_denied, stringResource(R.string.app_name))
    val settingsLabel = stringResource(R.string.settings_menu)
    val currentOnOpenNotificationSettings by rememberUpdatedState(onOpenNotificationSettings)
    LaunchedEffect(viewModel) {
        viewModel.notificationPermissionDenied.collect {
            val result = snackbarHostState.showSnackbar(
                message = deniedMessage,
                actionLabel = settingsLabel,
                // The View snackbar's LENGTH_LONG was 2.75 s; Short (4 s) is the nearest Compose duration.
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) currentOnOpenNotificationSettings()
        }
    }

    Box(Modifier.fillMaxSize()) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            // Closed, the pages' horizontal swipes win; the drawer opens from the menu button.
            gesturesEnabled = drawerAvailable && drawerState.isOpen,
            drawerContent = {
                ModalDrawerSheet(
                    drawerState = drawerState,
                    drawerShape = RectangleShape,
                    drawerContainerColor = Color.White,
                ) {
                    MainDrawerContent(
                        selected = selectedItem,
                        onItemClick = { item ->
                            scope.launch { drawerState.close() }
                            viewModel.onDrawerItemClick(item)
                        },
                    )
                }
            },
        ) {
            // NavDisplay handles Back only while it has an entry to pop.
            BackHandler(enabled = canGoBack, onBack = back)
            NavDisplay(
                backStack = backStack,
                onBack = back,
                transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
                popTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
                predictivePopTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                entryProvider = { key ->
                    NavEntry(key) {
                        Box(Modifier.testTag(key::class.java.simpleName)) {
                            Screen(
                                destination = key,
                                viewModel = viewModel,
                                drawerOpen = drawerState.targetValue == DrawerValue.Open,
                                openDrawer = openDrawer,
                                back = back,
                                onRestart = onRestart,
                                onOnboardingFinished = onOnboardingFinished,
                            )
                        }
                    }
                },
            )
            BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

@Composable
private fun Screen(
    destination: Destination,
    viewModel: MainViewModel,
    drawerOpen: Boolean,
    openDrawer: () -> Unit,
    back: () -> Unit,
    onRestart: (reopenSettings: Boolean) -> Unit,
    onOnboardingFinished: () -> Unit,
) {
    val openAya: OpenAya = viewModel::goToAya
    when (destination) {
        is Reader -> MushafReaderDestination(
            initPage = destination.page,
            initAyaId = destination.ayaId,
            playingAya = destination.playingAya,
            drawerOpen = drawerOpen,
            navigation = ReaderNavigation(
                onMenuClick = openDrawer,
                onSuraClick = viewModel::openSuraIndex,
                onJuzClick = viewModel::openJuzIndex,
                onSearchClick = viewModel::openSearch,
                onOpenTafseer = { viewModel.openTafseer(Destination.Tafseer(it)) },
            ),
        )
        is Destination.Index -> SuraJuzIndexDestination(destination.tab, openDrawer, viewModel::goToPage)
        Destination.Topics -> TopicsDestination(openDrawer) {
            viewModel.openTopicAyas(Destination.TopicAyas(it))
        }
        is Destination.TopicAyas -> TopicAyasDestination(destination.category, openDrawer, openAya)
        Destination.Library -> {
            val firstSura = stringArrayResource(R.array.sura_name)[0]
            TranslationsLibraryDestination(openDrawer) { bookDbName, bookName ->
                viewModel.openTafseer(Destination.Tafseer(TafseerArgs(firstSura, 1, bookDbName, bookName, 1)))
            }
        }
        Destination.Bookmarks -> BookmarksDestination(openDrawer, openAya)
        Destination.Notes -> NotesDestination(openDrawer, openAya)
        Destination.Search -> SearchDestination(openDrawer, openAya)
        is Destination.Tafseer -> TafseerDestination(destination.args, openDrawer)
        Destination.Settings -> SettingsDestination(onNavigateUp = back) { onRestart(true) }
        Destination.Downloads -> DownloadsDestination(onNavigateUp = back)
        Destination.Onboarding -> FirstTimeWizardDestination({ onRestart(false) }, onOnboardingFinished)
    }
}
