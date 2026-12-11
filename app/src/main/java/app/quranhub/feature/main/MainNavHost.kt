package app.quranhub.feature.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.quranhub.R
import app.quranhub.feature.downloads.DownloadsDestination
import app.quranhub.feature.main.Destination.Reader
import app.quranhub.feature.mushaf.ui.BookmarksDestination
import app.quranhub.feature.mushaf.ui.MushafReaderDestination
import app.quranhub.feature.mushaf.ui.NotesDestination
import app.quranhub.feature.mushaf.ui.ReaderNavigation
import app.quranhub.feature.mushaf.ui.SearchDestination
import app.quranhub.feature.mushaf.ui.SuraJuzIndexDestination
import app.quranhub.feature.mushaf.ui.TafseerDestination
import app.quranhub.feature.mushaf.ui.TopicAyasDestination
import app.quranhub.feature.mushaf.ui.TopicsDestination
import app.quranhub.feature.mushaf.ui.TranslationsLibraryDestination
import app.quranhub.feature.onboarding.FirstTimeWizardDestination
import app.quranhub.feature.settings.SettingsDestination
import kotlinx.coroutines.launch

/**
 * The drawer around the back stack's screens. [onRestart] relaunches the app after a language
 * change, reopening Settings when it is true; [onLightTopBarChanged] picks the status bar icons.
 */
@Composable
fun MainNavHost(
    viewModel: MainViewModel,
    onExit: () -> Unit,
    onRestart: (reopenSettings: Boolean) -> Unit,
    onOnboardingFinished: () -> Unit,
    onLightTopBarChanged: (Boolean) -> Unit,
) {
    val backStack by viewModel.backStack.collectAsStateWithLifecycle()
    val selectedItem by viewModel.selectedDrawerItem.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val top = backStack.last()
    val drawerAvailable = top !is Destination.Settings && top !is Destination.Downloads &&
        top !is Destination.Onboarding
    val currentOnLightTopBarChanged by rememberUpdatedState(onLightTopBarChanged)
    LaunchedEffect(top is Reader) { currentOnLightTopBarChanged(top is Reader) }

    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
    val back: () -> Unit = { if (!viewModel.back()) onExit() }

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
        // NavDisplay only handles Back with an entry to pop; single side screens return to the reader.
        BackHandler(enabled = backStack.size == 1 && top !is Reader && top !is Destination.Onboarding) { back() }
        NavDisplay(
            backStack = backStack,
            onBack = back,
            // Screens swap instantly, as the fragment transactions did.
            transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
            popTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
            predictivePopTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = { key ->
                NavEntry(key) {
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
            },
        )
        BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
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
    val openAya = { page: Int, ayaId: Int -> viewModel.goToAya(page, ayaId, keepCurrent = false) }
    when (destination) {
        is Reader -> MushafReaderDestination(
            initPage = destination.page,
            initAyaId = destination.ayaId,
            fromNotification = destination.fromNotification,
            drawerOpen = drawerOpen,
            navigation = ReaderNavigation(
                onMenuClick = openDrawer,
                onSuraClick = viewModel::openSuraIndex,
                onJuzClick = viewModel::openJuzIndex,
                onSearchClick = viewModel::openSearch,
                onOpenTafseer = { suraName, sura, bookDbName, bookName, aya ->
                    viewModel.openTafseer(Destination.Tafseer(suraName, sura, bookDbName, bookName, aya))
                },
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
                viewModel.openTafseer(Destination.Tafseer(firstSura, 1, bookDbName, bookName, 1))
            }
        }
        Destination.Bookmarks -> BookmarksDestination(openDrawer, openAya)
        Destination.Notes -> NotesDestination(openDrawer, openAya)
        Destination.Search -> SearchDestination(openDrawer) { page, ayaId ->
            viewModel.goToAya(page, ayaId, keepCurrent = true)
        }
        is Destination.Tafseer -> TafseerDestination(
            suraName = destination.suraName,
            suraNumber = destination.sura,
            bookDbName = destination.bookDbName,
            bookName = destination.bookName,
            ayaNumber = destination.aya,
            onMenuClick = openDrawer,
        )
        Destination.Settings -> SettingsDestination(onNavigateUp = back) { onRestart(true) }
        Destination.Downloads -> DownloadsDestination(onNavigateUp = back)
        Destination.Onboarding -> FirstTimeWizardDestination({ onRestart(false) }, onOnboardingFinished)
    }
}
