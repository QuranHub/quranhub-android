package app.quranhub.feature.mushaf.fragments

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.method.ScrollingMovementMethod
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import android.widget.SeekBar.OnSeekBarChangeListener
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.core.os.BundleCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.quranhub.R
import app.quranhub.core.common.flowholder.AudioPlaybackState
import app.quranhub.core.common.flowholder.AudioPlaybackStateHolder
import app.quranhub.core.common.flowholder.DownloadFinishedHolder
import app.quranhub.core.common.util.InsetsUtils
import app.quranhub.core.common.util.LocaleUtils.formatNumber
import app.quranhub.core.common.util.ScreenUtils
import app.quranhub.core.common.util.ScreenUtils.isLandscape
import app.quranhub.core.common.util.ScreenUtils.isPortrait
import app.quranhub.core.common.util.ScreenUtils.keepScreenOn
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.Note
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.model.QuranPageInfo
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.core.data.model.SuraVersesNumber
import app.quranhub.core.data.util.SharedPrefsUtils.getBoolean
import app.quranhub.core.ui.dialogs.AudioDownloadAmountDialogFragment
import app.quranhub.core.ui.dialogs.AudioDownloadAmountDialogFragment.AudioDownloadListener
import app.quranhub.core.ui.dialogs.QuranRecitersDialogFragment
import app.quranhub.core.ui.dialogs.QuranRecitersDialogFragment.ReciterSelectionListener
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.databinding.FragmentMushafBinding
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.audio_manager.AyaAudioService
import app.quranhub.feature.mushaf.audio_manager.AyaStep
import app.quranhub.feature.mushaf.audio_manager.SharedRepeatModel
import app.quranhub.feature.mushaf.dialogs.AddBookmarkDialog
import app.quranhub.feature.mushaf.dialogs.AddNoteDialog
import app.quranhub.feature.mushaf.dialogs.AddNoteDialog.AddNoteListener
import app.quranhub.feature.mushaf.dialogs.AyaActionsDialog
import app.quranhub.feature.mushaf.dialogs.AyaActionsDialog.AyaPropertiesListener
import app.quranhub.feature.mushaf.dialogs.AyaAudioPopup
import app.quranhub.feature.mushaf.dialogs.AyaAudioPopup.AyaAudioListener
import app.quranhub.feature.mushaf.dialogs.AyaRecorderDialog
import app.quranhub.feature.mushaf.dialogs.AyaRecorderDialog.StopRecordingListener
import app.quranhub.feature.mushaf.dialogs.AyaRecorderPlayerDialog
import app.quranhub.feature.mushaf.dialogs.AyaRecorderPlayerDialog.AyaRecorderPlayerListener
import app.quranhub.feature.mushaf.dialogs.AyaRepeatDialogFragment.AyaRepeatListener
import app.quranhub.feature.mushaf.dialogs.AyaRepeatDialogFragment.Companion.getInstance
import app.quranhub.feature.mushaf.dialogs.TranslationsDialogFragment
import app.quranhub.feature.mushaf.dialogs.TranslationsDialogFragment.Companion.newInstance
import app.quranhub.feature.mushaf.fragments.MushafBottomBarFragment.QuranFooterCallbacks
import app.quranhub.feature.mushaf.model.RepeatModel
import app.quranhub.feature.mushaf.ui.MushafReaderRoute
import app.quranhub.feature.mushaf.util.IntentUtils
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetBehavior.BottomSheetCallback
import kotlinx.coroutines.launch
import me.toptas.fancyshowcase.FancyShowCaseQueue
import me.toptas.fancyshowcase.FancyShowCaseView
import me.toptas.fancyshowcase.FocusShape

class MushafFragment : Fragment(), QuranFooterCallbacks,
    AyaAudioListener, StopRecordingListener, ReciterSelectionListener, AyaRecorderPlayerListener,
    AyaRepeatListener, AyaPropertiesListener, AddNoteListener, AudioDownloadListener {

    private var _binding: FragmentMushafBinding? = null

    private val requestRecordingPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                startAyaRecording()
            } else {
                Toast.makeText(activity, getString(R.string.accept_perm), Toast.LENGTH_LONG).show()
            }
        }
    private val binding: FragmentMushafBinding get() = _binding!!

    private val viewModel: MushafViewModel by viewModels {
        viewModelFactory {
            initializer {
                MushafViewModel(
                    requireActivity().application,
                    savedStateHandle = createSavedStateHandle(),
                    initialPage = arguments?.getInt(ARG_INIT_PAGE, 1) ?: 1
                )
            }
        }
    }

    private val pageViewModel: QuranPageViewModel by viewModels {
        viewModelFactory {
            initializer {
                QuranPageViewModel(requireActivity().application, savedStateHandle = createSavedStateHandle())
            }
        }
    }

    private val currentPage: Int get() = viewModel.uiState.value.page

    private var initAyaId = 0
    private var ayaNumber = 0
    private var suraNumber = 0
    private var ayaId = 0
    private var currentSuraName: String? = null
    private var book: TranslationBook? = null
    private var currentTafseerId: String? = null
    private var currentTafseerLang: String? = null
    private var seekbarPageHandler: Handler? = null
    private var seekbarPageRunnable: Runnable? = null
    private var pageSuras: ArrayList<ArrayList<Int>>? =
        null // 2D list include suras numbers in each page
    private var surasName: Array<String> = arrayOf()
    private var ayaAudioPopup: AyaAudioPopup? = null
    private var ayaHasRecorder = false
    private var suraVersesNumberArrayList: ArrayList<SuraVersesNumber>? = null
    private var selectedAyaAudio: Aya? = null
    private var recitationId = 0
    private var bookDbName = "default"
    private var bookName: String? = null
    private var sheetBehavior: BottomSheetBehavior<*>? = null
    private var footerbarFragment: MushafBottomBarFragment? = null
    private var headerbarFragment: MushafTopBarFragment? = null
    private var isBottomSheetVisible = false
    private var isAudioDialogOpen = false
    private var isAudioPlay = false
    private var notificationAudioPlaying = false
    private var noteDialogOpen = false
    private var shownPage = 0
    private var startGroupRepeatPage = 0
    var firstAyaInRepeatGroup = 0
        private set
    var fromSuraDownloaded = 0
        private set
    private var audioServiceIntent: Intent? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("auido_dialog_state", isAudioDialogOpen)
        outState.putBoolean("auido_playing_state", isAudioPlay)
        outState.putBoolean("aya_has_recorder", ayaHasRecorder)
        outState.putInt("aya_id", ayaId)
        outState.putInt("start_group_page", startGroupRepeatPage)
        outState.putInt("first_repeat_aya", firstAyaInRepeatGroup)
        outState.putInt("from_sura_downloaded", fromSuraDownloaded)
        outState.putBoolean("open_note_dialog", noteDialogOpen)
        outState.putParcelable("selected_note", pageViewModel.uiState.value.selectedAyaNote)
        if (sheetBehavior != null && sheetBehavior!!.state == BottomSheetBehavior.STATE_EXPANDED) {
            onCloseTranslationDiaog()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Created here, before the bar fragments fetch it with the default factory and page 1.
        viewModel
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMushafBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        InsetsUtils.padBottomMarginForNavigationBar(binding.quranSeekbar)
        attachListeners()
        observeTranslationDialogResult()

        initAyaId = -1 // No aya selected
        initFragments()
        getFragmentArguments(savedInstanceState == null)
        getPrevState(savedInstanceState)
        setupPager()
        observeViewModel()
        observeOnBottomSheetChanged()
        observeOnQuranSeekbarChange()
        if (AppPreferencesManager.getScreenReadingBacklightSetting(requireContext())) {
            // disable the screen timeout
            keepScreenOn(requireActivity(), true)
        }
        checkOrientationType()
        observeAudioPlaybackState()
        observeDownloadFinished()
    }

    private fun setupPager() {
        binding.quranPager.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        binding.quranPager.setContent {
            QuranhubTheme {
                MushafReaderRoute(
                    viewModel = viewModel,
                    pageViewModel = pageViewModel,
                    recitationId = recitationId,
                    onAyaLongPressed = ::onAyaLongPressed,
                )
            }
        }
    }

    // Refresh the audio repeat-group setup when a downloader service finished
    // its downloads (typed flow holder replacing the former DownloadFinishEvent)
    private fun observeDownloadFinished() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                DownloadFinishedHolder.finished.collect { onDownloadAudioFinished() }
            }
        }
    }

    // Reflect the audio service's playback state (typed flow holder replacing
    // the former greenrobot AudioStateEvent) in the player popup and page UI
    private fun observeAudioPlaybackState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var firstEmission = true
                AudioPlaybackStateHolder.state.collect { update ->
                    if (firstEmission) {
                        // The holder replays its latest state on every
                        // (re)subscription; act only on transitions arriving
                        // while started, like the fire-and-forget EventBus
                        // contract this replaces.
                        firstEmission = false
                    } else {
                        onAudioStateChanged(update.state)
                    }
                }
            }
        }
    }

    // Collect the mushaf ViewModels' state and one-time events
    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        state.pageInfo?.let { showQuranPageInfo(it) }
                        pageSuras = state.pageSuras
                        if (state.suraVersesNumbers != null) {
                            suraVersesNumberArrayList = state.suraVersesNumbers
                            setAudioService()
                        }
                        if (state.page != shownPage) {
                            shownPage = state.page
                            showPageNumber(state.page)
                        }
                        binding.barsGroup.visibility =
                            if (state.barsVisible) View.VISIBLE else View.GONE
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            is MushafViewModel.MushafEvent.AyaTafseerLoaded ->
                                onGetAyaTafseer(event.tafseer)
                            is MushafViewModel.MushafEvent.TranslationBookLoaded ->
                                onGetTafseerBook(event.book)
                            is MushafViewModel.MushafEvent.NoTranslationBooks ->
                                onNoBooksExist()
                            is MushafViewModel.MushafEvent.AyaRecorderFound ->
                                onGetAyaRecorder()
                            is MushafViewModel.MushafEvent.FromAyaPageLoaded ->
                                onGetAyaPage(event.page)
                            is MushafViewModel.MushafEvent.NotificationAyaLoaded ->
                                onGetCurrentAyaFromNotification(event.aya)
                            is MushafViewModel.MushafEvent.ShowMessage ->
                                Toast.makeText(activity, event.message, Toast.LENGTH_LONG).show()
                            is MushafViewModel.MushafEvent.PageChanged ->
                                onPageChanged(event.page)
                        }
                    }
                }
                launch {
                    pageViewModel.events.collect { event ->
                        when (event) {
                            is QuranPageViewModel.QuranPageEvent.ShowBookmarkTypePicker ->
                                showDialog(AddBookmarkDialog(), "AddBookmarkDialog")
                            is QuranPageViewModel.QuranPageEvent.BookmarkRemoved -> {
                                (childFragmentManager.findFragmentByTag("AyaActionsDialog") as? DialogFragment)
                                    ?.dismiss()
                                Toast.makeText(
                                    activity, getString(R.string.bookmark_removed), Toast.LENGTH_SHORT
                                ).show()
                            }
                            is QuranPageViewModel.QuranPageEvent.ShowMessage ->
                                Toast.makeText(activity, event.message, Toast.LENGTH_SHORT).show()
                            is QuranPageViewModel.QuranPageEvent.PlayAya -> {
                                checkAyaRecorderState(event.aya.id)
                                playAyaAudio(event.aya.id)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun observeOnBottomSheetChanged() {
        sheetBehavior!!.addBottomSheetCallback(object : BottomSheetCallback() {
            override fun onStateChanged(view: View, newState: Int) {
                if (newState == BottomSheetBehavior.STATE_HIDDEN) {
                    isBottomSheetVisible = false
                }
            }

            override fun onSlide(view: View, v: Float) {}
        })
    }

    private fun getPrevState(savedInstanceState: Bundle?) {
        savedInstanceState?.let {
            isAudioPlay = it.getBoolean("auido_playing_state")
            isAudioDialogOpen = it.getBoolean("auido_dialog_state")
            ayaHasRecorder = it.getBoolean("aya_has_recorder")
            firstAyaInRepeatGroup = it.getInt("first_repeat_aya")
            fromSuraDownloaded = it.getInt("from_sura_downloaded")
            ayaId = it.getInt("aya_id")
            startGroupRepeatPage = it.getInt("start_group_page")
            checkAudioDialogState()
            if (it.getBoolean("open_note_dialog")) {
                openAddNoteDialog(BundleCompat.getParcelable(it, "selected_note", Note::class.java))
            }
        }
    }

    private fun getFragmentArguments(firstCreation: Boolean) {
        surasName = resources.getStringArray(R.array.sura_name)
        val args = arguments ?: return
        initAyaId = args.getInt(ARG_INIT_AYA, -1)
        if (!firstCreation || initAyaId == -1) return
        if (args.getBoolean(ARG_FROM_NOTFICATION, false)) {
            selectNotificationAya()
        } else {
            pageViewModel.highlightAyaOn(currentPage, initAyaId)
        }
    }

    private fun selectNotificationAya() {
        viewModel.getNotificationAya(initAyaId)
        openAyaAudioDialog()
        checkAyaRecorderState(initAyaId)
        if (getBoolean(requireActivity(), AyaAudioService.AUDIO_PLAYING, false)) {
            ayaAudioPopup!!.setPlayState()
        }
    }

    private fun checkAudioDialogState() {
        if (isAudioDialogOpen) {
            // View may be gone on config-restore path; posting to a null
            // binding is what crashed (Crashlytics 23256484d76e6392bb6e25aecd751bc6).
            if (_binding == null || !isAdded) return
            showAudioPopupOnNextLayout()
            if (isAudioPlay) {
                ayaAudioPopup!!.setPlayState()
            }
            ayaAudioPopup!!.setRecordState(ayaHasRecorder)
        }
    }

    // Show the audio popup on the next layout pass; skip when the fragment
    // view is already torn down (a posted runnable can outlive onDestroyView).
    // Both the post() call and the runnable must be null-safe: Crashlytics
    // issue 23256484d76e6392bb6e25aecd751bc6 shows getBinding() NPEs from
    // openAyaAudioDialog/checkAudioDialogState lambdas firing via Handler
    // after onDestroyView nulled the binding.
    private fun showAudioPopupOnNextLayout() {
        _binding?.quranPager?.post {
            if (!isAdded) return@post
            _binding?.let { ayaAudioPopup?.showPopup(it.quranPager) }
        }
    }

    // hide quran seekbar in landscape mode
    private fun checkOrientationType() {
        if (isLandscape(requireActivity())) {
            binding.quranSeekbar.visibility = View.GONE
        }
    }

    // observe on seek bar changes from user to show its progress for page number and sura name
    private fun observeOnQuranSeekbarChange() {
        seekbarPageHandler = Handler(Looper.getMainLooper())
        seekbarPageRunnable = Runnable { _binding?.pageSeekTv?.visibility = View.GONE }
        binding.quranSeekbar.setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
            override fun onStartTrackingTouch(seekBar: SeekBar) {
                seekbarPageHandler!!.removeCallbacks(seekbarPageRunnable!!)
            }

            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    setSeekPageInfo(progress)
                }
            }

            override fun onStopTrackingTouch(seekBar: SeekBar) {
                viewModel.goToPage(seekBar.progress, animate = false)
                seekbarPageHandler!!.postDelayed(seekbarPageRunnable!!, 1000)
            }
        })
    }

    // set page and its suras when change progress of fast Quran seekbar
    private fun setSeekPageInfo(progress: Int) {
        var progress1 = progress
        if (progress1 == 0) progress1 = 1
        var surahsInPage = ""
        val progressStr = formatNumber(progress1)
        binding.pageSeekTv.visibility = View.VISIBLE
        if (pageSuras != null) {
            val numOfSurasInPage = pageSuras!![progress1].size
            for (i in 0 until numOfSurasInPage) {
                surahsInPage += surasName[pageSuras!![progress1][i] - 1]
                if (i != numOfSurasInPage - 1) {
                    surahsInPage += " , "
                }
            }
        }
        binding.pageSeekTv.text = """
             $surahsInPage
             $progressStr
             """.trimIndent()
    }

    private fun setupMus7afShowcase() {
        if (isPortrait(requireActivity())) { // FancyShowCaseView works very bad on landscape
            // Showcase to notify the user about the clicking action on the sura name in `toolbarFragment`
            val suraNameShowCaseView: FancyShowCaseView =
                FancyShowCaseView.Builder(requireActivity())
                    .focusOn(headerbarFragment!!.requireView())
                    .title(getString(R.string.showcase_title_sura_index))
                    .enableAutoTextPosition()
                    .focusShape(FocusShape.ROUNDED_RECTANGLE)
                    .roundRectRadius(90)
                    .fitSystemWindows(true)
                    .delay(300)
                    .showOnce("sura_name_showcase")
                    .build()

            // Showcase to notify the user about long clicking ayas in screen
            val ayaShowCaseView: FancyShowCaseView = FancyShowCaseView.Builder(requireActivity())
                .focusOn(binding.quranPager)
                .title(getString(R.string.showcase_title_aya_longclick))
                .focusCircleRadiusFactor(0.4)
                .fitSystemWindows(true)
                .showOnce("aya_longclick_showcase")
                .build()
            FancyShowCaseQueue()
                .add(suraNameShowCaseView)
                .add(ayaShowCaseView)
                .show()
        }
    }

    override fun onStart() {
        super.onStart()
        setupMus7afShowcase()
    }

    override fun onDestroyView() {
        // Drop pending seekbar hide callbacks first; the runnable itself is
        // _binding-safe, but there is no reason to let it outlive the view.
        seekbarPageRunnable?.let { seekbarPageHandler?.removeCallbacks(it) }
        seekbarPageHandler = null
        seekbarPageRunnable = null
        super.onDestroyView()
        _binding = null
        if (AppPreferencesManager.getScreenReadingBacklightSetting(requireContext())) {
            // re-enable the screen timeout
            keepScreenOn(requireActivity(), false)
        }
        dismissAudioPopup()
    }

    private fun onPageChanged(page: Int) {
        pageViewModel.onPageChanged(page)
        onCloseTranslationDiaog()
        // auto play audio when user swipe to page while the audio is playing
        if (isAudioDialogOpen && isAudioPlay) {
            pageViewModel.playFirstAyaOn(page)
        }
        if (notificationAudioPlaying) {
            notificationAudioPlaying = false
            isAudioPlay = true
        }
    }

    private fun showPageNumber(page: Int) {
        footerbarFragment!!.setCurrentPage(formatNumber(page))
        binding.quranSeekbar.progress = page
        headerbarFragment!!.setPageDir(
            if (page % 2 == 0) MushafTopBarFragment.PAGE_DIR_LEFT else MushafTopBarFragment.PAGE_DIR_RIGHT
        )
    }

    private fun initFragments() {
        currentTafseerId = AppPreferencesManager.getQuranTranslationBook(requireActivity())
        currentTafseerLang = AppPreferencesManager.getQuranTranslationLanguage(requireActivity())
        recitationId = AppPreferencesManager.getRecitationSetting(requireContext())
        ayaAudioPopup = AyaAudioPopup(requireActivity(), this)
        bookName = getString(R.string.translation_muyassar)
        binding.translationBottomSheet.translationSheetTv.movementMethod =
            ScrollingMovementMethod()
        sheetBehavior = BottomSheetBehavior.from(binding.translationBottomSheet.bottomSheet)
        val fragmentManager = childFragmentManager
        footerbarFragment =
            fragmentManager.findFragmentById(R.id.footerbar_fragment) as MushafBottomBarFragment?
        headerbarFragment =
            fragmentManager.findFragmentById(R.id.top_bar_fragment) as MushafTopBarFragment?
    }

    private fun showQuranPageInfo(quranPageInfo: QuranPageInfo) {
        val suraName = resources.getStringArray(R.array.sura_name)[quranPageInfo.sura - 1]
        val guz2Name = resources.getStringArray(R.array.agza2_name)[quranPageInfo.juz - 1]
        headerbarFragment!!.setSuraText(suraName)
        headerbarFragment!!.setGuz2Text(guz2Name)
    }

    fun dismissAudioPopup() {
        ayaAudioPopup?.dismissPopup()
        isAudioDialogOpen = false
    }

    override fun openSearchFragment() {
        val activity = activity as MainActivity?
        activity?.openSearchFragment()
    }

    private fun attachListeners() {
        binding.translationBottomSheet.closeBtn.setOnClickListener { onCloseTranslationDiaog() }
        binding.translationBottomSheet.tvBookName.setOnClickListener { onBookNameClicked() }
        binding.translationBottomSheet.moreBtn.setOnClickListener { onClickMore() }
        binding.translationBottomSheet.nextIv.setOnClickListener { stepTafseer(forward = true) }
        binding.translationBottomSheet.prevIv.setOnClickListener { stepTafseer(forward = false) }
    }

    private fun onAyaLongPressed(page: Int, index: Int, menuY: Int) {
        pageViewModel.onLongPress(page, index)
        if (pageViewModel.selectedAyaOn(page) == null) return
        val dialog = AyaActionsDialog()
        dialog.arguments = bundleOf(AyaActionsDialog.ARG_Y_LOCATION to menuY)
        showDialog(dialog, "AyaActionsDialog")
    }

    override fun onShareClick() {
        val aya = pageViewModel.selectedAyaOn(currentPage) ?: return
        startActivity(IntentUtils.getShareIntent(aya.text, requireActivity()))
    }

    override fun onFasilClick() {
        if (pageViewModel.uiState.value.selectedAyaBookmarkType != null) {
            pageViewModel.removeBookmark()
        } else {
            pageViewModel.loadBookmarkTypes()
        }
    }

    override fun onListenClick() {
        openAyaAudioDialog()
        pageViewModel.selectedAyaOn(currentPage)?.let { checkAyaRecorderState(it.id) }
        playAudioService()
    }

    override fun onTafseerClick() {
        pageViewModel.selectedAyaOn(currentPage)?.let { openTranslationDialog(it) }
    }

    @SuppressLint("SourceLockedOrientationActivity")
    override fun onNoteClick() {
        if (ScreenUtils.getOrientationState(requireActivity()) == ScreenUtils.PORTRAIT_STATE) {
            openAddNoteDialog(pageViewModel.uiState.value.selectedAyaNote)
        } else {
            noteDialogOpen = true
        }
        requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    private fun openAddNoteDialog(note: Note?) {
        noteDialogOpen = false
        val dialog = if (note != null) {
            AddNoteDialog.getInstance(note)
        } else {
            AddNoteDialog.getInstance(pageViewModel.uiState.value.selectedAya?.id ?: return)
        }
        showDialog(dialog, "AddNoteDialog")
    }

    override fun onAddNote(note: Note?, isEditable: Boolean) {
        requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (note != null) {
            pageViewModel.saveNote(note)
        }
        val message = if (isEditable) R.string.note_edited else R.string.note_added
        Toast.makeText(activity, getString(message), Toast.LENGTH_LONG).show()
    }

    override fun onDismissDialog() {
        requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    private fun onCloseTranslationDiaog() {
        // sheetBehavior wraps a destroyed view after onDestroyView; no-op then.
        if (_binding == null) return
        val behavior = sheetBehavior ?: return
        if (behavior.peekHeight > 0) {
            behavior.peekHeight = 0
            behavior.state = BottomSheetBehavior.STATE_COLLAPSED
            isBottomSheetVisible = false
        }
    }

    fun openTranslationDialog(selectedAya: Aya) {
        dismissAudioPopup()
        binding.translationBottomSheet.sheetProgreesBar.visibility = View.VISIBLE
        // show default tafseer from locale db when tafseer lang is arabic
        if (currentTafseerId == null && currentTafseerLang == Constants.Language.ARABIC_CODE) {         // get aya tafseer from default book ("EL-Meyser")
            onGetAyaTafseer(selectedAya.tafseer)
            binding.translationBottomSheet.nextIv.visibility = View.VISIBLE
            binding.translationBottomSheet.prevIv.visibility = View.VISIBLE
        } else if (book == null) {
            // load translation book from TranslationDB if exist to get aya translation from it
            val tafseerId = currentTafseerId
            if (tafseerId == null) {
                onNoBooksExist()
            } else {
                viewModel.loadTafseerBook(tafseerId)
            }
        } else {
            viewModel.getAyaTafseer(selectedAya.id)
        }
        ayaId = selectedAya.id
        ayaNumber = selectedAya.suraAya
        suraNumber = selectedAya.sura
        currentSuraName = resources.getStringArray(R.array.sura_name)[selectedAya.sura - 1]
    }

    private fun onGetAyaTafseer(tafseer: String) {
        binding.translationBottomSheet.sheetProgreesBar.visibility = View.GONE
        binding.translationBottomSheet.translationSheetTv.scrollTo(0, 0)
        if (!isBottomSheetVisible) {
            sheetBehavior!!.peekHeight =
                resources.getDimension(com.intuit.sdp.R.dimen._105sdp).toInt()
        }
        binding.translationBottomSheet.translationSheetTv.text = tafseer
    }

    // load translation book successfully from TranslationDB
    private fun onGetTafseerBook(book: TranslationBook) {
        bookDbName = book.databaseName
        binding.translationBottomSheet.tvBookName.text = book.name
        viewModel.getAyaTafseer(ayaId)
        this.book = book
        bookName = book.name
        binding.translationBottomSheet.nextIv.visibility = View.VISIBLE
        binding.translationBottomSheet.prevIv.visibility = View.VISIBLE
    }

    // selected translation book is not exist in TranslationDB
    private fun onNoBooksExist() {
        onGetAyaTafseer(getString(R.string.no_downloaded_books))
        binding.translationBottomSheet.tvBookName.text = getString(R.string.choose_book)
    }

    // when selected aya has recorder
    private fun onGetAyaRecorder() {
        if (ayaAudioPopup != null) {
            ayaAudioPopup!!.setRecordState(true)
            ayaHasRecorder = true
        }
    }

    // deliver the book picked in TranslationsDialogFragment (Fragment Result API)
    private fun observeTranslationDialogResult() {
        childFragmentManager.setFragmentResultListener(
            TranslationsDialogFragment.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            onTranslationSelected(TranslationsDialogFragment.bookFromResult(bundle))
        }
    }

    // show list of available books for translation language
    private fun onBookNameClicked() {
        val transLang = AppPreferencesManager.getQuranTranslationLanguage(requireContext())
        val translationsDialog = newInstance(transLang)
        showDialog(translationsDialog, "trans_dialog")
    }

    // open tafseer screen to show its Ayas with thier translation
    private fun onClickMore() {
        val activity = activity as MainActivity?
        activity?.openTafseerScreen(currentSuraName, suraNumber, bookDbName, bookName, ayaNumber)
    }

    // User choose book from available downloaded translation books
    private fun onTranslationSelected(translationBook: TranslationBook) {
        viewModel.selectTranslationBook(translationBook)
        currentTafseerId = translationBook.id
    }

    // show the tafseer of the next or previous aya on the page
    private fun stepTafseer(forward: Boolean) {
        val selectedAya = pageViewModel.stepWithinPage(currentPage, forward) ?: return
        if (book != null) {
            viewModel.getAyaTafseer(selectedAya.id)
        } else {
            onGetAyaTafseer(selectedAya.tafseer)
        }
    }

    // open audio dailog actions for selected aya
    fun openAyaAudioDialog() {
        // Can be invoked from aya actions or notification paths after
        // onDestroyView; dereferencing binding then NPEs
        // (Crashlytics 23256484d76e6392bb6e25aecd751bc6).
        val currentBinding = _binding ?: return
        if (!isAdded) return
        onCloseTranslationDiaog()
        currentBinding.barsGroup.visibility = View.GONE
        if (!isAudioDialogOpen) {
            showAudioPopupOnNextLayout()
            isAudioDialogOpen = true
        }
    }

    // check if selected aya has user recorder voice
    fun checkAyaRecorderState(ayaId: Int) {
        this.ayaId = ayaId
        viewModel.checkAyaHasRecorder(ayaId)
        ayaHasRecorder = false
        ayaAudioPopup!!.setRecordState(false)
    }

    override fun checkPlayPauseState() {
        // if play audio with no selected aya => the audio play on first aya in page
        if (isAudioPlay) {
            togglePauseState(true)
        } else if (pageViewModel.selectedAyaOn(currentPage) == null) {
            pageViewModel.playFirstAyaOn(currentPage)
        } else {
            togglePlayState(true)
        }
    }

    override fun onClickRepeat() {
        val repeatDialog = getInstance(suraVersesNumberArrayList, pageViewModel.selectedAyaOn(currentPage))
        showDialog(repeatDialog, "AyaRepeatDialog")
    }

    // handle user click to play next or previous aya audio
    private fun playNeighbourAyaAudio(forward: Boolean) {
        val currentAya = pageViewModel.selectedAyaOn(currentPage) ?: return
        when (val step = pageViewModel.peekStep(currentPage, forward)) {
            is AyaStep.ToAya -> {
                audioServiceIntent!!.action =
                    if (forward) AyaAudioService.ACTION_NEXT else AyaAudioService.ACTION_PREVIOUS
                audioServiceIntent!!.putExtra(
                    AyaAudioService.AYA_ID_KEY,
                    if (forward) currentAya.id + 1 else currentAya.id - 1
                )
                startAudioService()
            }
            is AyaStep.ToPage -> {
                pageViewModel.playFirstAyaOn(step.page)
                autoSwipPage(step.page)
            }
            AyaStep.None -> Unit
        }
    }

    override fun onPlayNextAya() = playNeighbourAyaAudio(forward = true)

    override fun onPlayPrevAya() = playNeighbourAyaAudio(forward = false)

    override fun onPressRecord() {
        if (isAudioPlay) {
            togglePauseState(true)
        }
        ayaAudioPopup!!.dismissPopup()
        // open aya recorder player if selected aya has recorder voice
        if (ayaHasRecorder) {
            openAyaRecorderPlayer()
        } else {
            // get permission to access microphone and mobile storage to save user voice recorder on phone
            getRecordingPerm()
        }
    }

    override fun onClickReciter() {
        val recitersDialogFragment = QuranRecitersDialogFragment
            .newInstance(recitationId)
        showDialog(recitersDialogFragment, "QuranRecitersDialogFragment")
    }

    override fun onClickStop() {
        // Audio service can emit STOPPED after this fragment has already
        // detached (leave mushaf, process teardown, config-change race).
        // requireActivity() then throws IllegalStateException (issue #354).
        if (!isAdded) {
            // Never leave the popup (its Stop button re-enters this method)
            // showing for a detached fragment.
            ayaAudioPopup?.dismissPopup()
            return
        }
        isAudioPlay = false
        ayaHasRecorder = false
        isAudioDialogOpen = false
        ayaAudioPopup?.dismissPopup()
        activity?.stopService(audioServiceIntent)
    }

    private fun openAyaRecorderPlayer() {
        isAudioDialogOpen = false
        val dialog = AyaRecorderPlayerDialog.getInstance(ayaId)
        showDialog(dialog, "AyaRecorderPlayerDialog")
    }

    private fun getRecordingPerm() {
        val permission = Manifest.permission.RECORD_AUDIO
        if (ContextCompat.checkSelfPermission(
                requireActivity(),
                permission
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            startAyaRecording()
        } else {
            requestRecordingPermissionLauncher.launch(permission)
        }
    }

    /**
     * Dialog shows can be requested after onSaveInstanceState (queued click,
     * permission result while the activity is stopping), and DialogFragment.show()
     * then throws IllegalStateException. The user is leaving the screen anyway,
     * so drop the show instead of committing. The manager is resolved after the
     * isAdded check because child/parentFragmentManager throw once detached.
     */
    private fun showDialog(
        dialog: DialogFragment,
        tag: String,
        useParentFragmentManager: Boolean = false,
    ) {
        if (!isAdded) return
        val fragmentManager =
            if (useParentFragmentManager) parentFragmentManager else childFragmentManager
        if (fragmentManager.isStateSaved) return
        dialog.show(fragmentManager, tag)
    }

    // start voice recording of selected aya
    private fun startAyaRecording() {
        isAudioDialogOpen = false
        val recorderDialog = AyaRecorderDialog.getInstance(ayaId)
        showDialog(recorderDialog, "AyaRecorderDialog")
    }

    override fun onStopRecording(filePath: String?) {
        viewModel.saveRecorderPath(ayaId, filePath!!)
        // Recorder dialog callback can land after onDestroyView; skip the
        // popup show when the view is gone but keep the state updates.
        _binding?.quranPager?.let { ayaAudioPopup?.showPopup(it) }
        ayaAudioPopup!!.setRecordState(true)
        ayaHasRecorder = true
        isAudioDialogOpen = true
    }

    override fun onClickDeleteRecorder() {
        _binding?.quranPager?.let { ayaAudioPopup?.showPopup(it) }
        isAudioDialogOpen = true
        ayaHasRecorder = false
        ayaAudioPopup!!.setRecordState(false)
        viewModel.deleteAyaVoiceRecorder(ayaId)
    }

    private fun autoSwipPage(page: Int) {
        if (_binding == null) return
        isAudioPlay = false
        ayaAudioPopup!!.setPauseState()
        viewModel.goToPage(page, animate = true)
    }

    // play the aya a repeat starts from, turning to its page first
    private fun playRepeatStart(page: Int) {
        pageViewModel.playRepeatStartOn(page, fromSuraDownloaded, firstAyaInRepeatGroup)
        if (page != currentPage) autoSwipPage(page)
    }

    // start audio of selected aya after it downloaded its sura audios
    private fun onDownloadAudioFinished() {
        // Dialog-open is restored; selectedAyaAudio is not.
        val aya = selectedAyaAudio ?: return
        if (!isAudioDialogOpen) return
        firstAyaInRepeatGroup = aya.suraAya
        fromSuraDownloaded = aya.sura
        Log.d("ww9", "onDownloadAudioFinished: $firstAyaInRepeatGroup , $fromSuraDownloaded")
        playRepeatStart(aya.page)
    }

    /**
     * when select start repeat
     * set first aya of repeating to shadow it and play its audio after group is finished (if repeating group > 1)
     * get first aya of repeating page to swip to it and start play audio
     *
     * @param repeatModel
     */
    override fun onAyasRepeat(repeatModel: RepeatModel?) {
        SharedRepeatModel.repeatModel = repeatModel
        SharedRepeatModel.isRepeatModelChanged = true
        firstAyaInRepeatGroup = repeatModel!!.fromAya
        fromSuraDownloaded = repeatModel.fromSura
        viewModel.getFromAyaPage(repeatModel.fromAyaId)
    }

    // swipe to page which contain from-aya interval in repeating
    private fun onGetAyaPage(page: Int) {
        startGroupRepeatPage = page
        playRepeatStart(page)
    }

    override fun onReciterSelected(recitationId: Int, reciter: ReciterModel) {
        if (childFragmentManager.findFragmentByTag(TAG_RECITER_FOR_DOWNLOAD) != null) {
            openDownloadAmountDialog(reciter.id)
        } else {
            onListenClick()
        }
    }

    override fun onClickDownload() {
        selectedAyaAudio = pageViewModel.selectedAyaOn(currentPage)
    }

    private fun onAyaAudioNotFound() {
        if (!isAdded || childFragmentManager.isStateSaved) return
        togglePauseState(false)
        pageViewModel.audioPrepared = false
        val reciterId = AppPreferencesManager.getReciterSheikhSetting(requireContext())
        if (reciterId != null) {
            openDownloadAmountDialog(reciterId)
        } else {
            // user didn't choose any reciter yet
            showDialog(QuranRecitersDialogFragment.newInstance(recitationId), TAG_RECITER_FOR_DOWNLOAD)
        }
    }

    private fun openDownloadAmountDialog(reciterId: String) {
        val sura = pageViewModel.selectedAyaOn(currentPage)?.sura
        val dialog = if (sura != null) {
            AudioDownloadAmountDialogFragment.newInstance(recitationId, reciterId, sura)
        } else {
            AudioDownloadAmountDialogFragment.newInstance(recitationId, reciterId)
        }
        showDialog(dialog, "AudioDownloadAmountDialogFragment")
    }

    private fun setAudioService() {
        if (audioServiceIntent == null) {
            audioServiceIntent = Intent(activity, AyaAudioService::class.java)
            audioServiceIntent!!.putExtra(
                AyaAudioService.SURA_VERSES_KEY,
                suraVersesNumberArrayList
            )
        }
    }

    // Popup buttons and service callbacks can reach the fragment after it
    // detached; requireActivity() would then throw (same class as #354).
    private fun startAudioService() {
        activity?.startService(audioServiceIntent)
    }

    // play audio for selected aya
    fun resumeAyaAudio() {
        audioServiceIntent!!.action = AyaAudioService.ACTION_RESUME
        startAudioService()
    }

    // pause audio of selected aya
    fun pauseAyaAudio() {
        audioServiceIntent!!.action = AyaAudioService.ACTION_PAUSE
        startAudioService()
    }

    fun playAudioService() {
        pageViewModel.selectedAyaOn(currentPage)?.let { playAyaAudio(it.id) }
    }

    private fun playAyaAudio(ayaId: Int) {
        val intent = audioServiceIntent ?: return
        intent.putExtra(AyaAudioService.AYA_ID_KEY, ayaId)
        intent.action = AyaAudioService.ACTION_PLAY
        startAudioService()
    }

    fun togglePlayState(checkPlayAudio: Boolean) {
        isAudioPlay = true
        ayaAudioPopup!!.setPlayState()
        if (checkPlayAudio) {
            if (pageViewModel.audioPrepared) resumeAyaAudio() else playAudioService()
        }
    }

    fun togglePauseState(checkPauseAudio: Boolean) {
        isAudioPlay = false
        ayaAudioPopup!!.setPauseState()
        if (checkPauseAudio) pauseAyaAudio()
    }

    // get current aya info which it playing in audio notification
    private fun onGetCurrentAyaFromNotification(aya: Aya) {
        val playing = getBoolean(requireActivity(), AyaAudioService.AUDIO_PLAYING, false)
        pageViewModel.highlightAyaOn(aya.page, aya.id)
        if (aya.page == currentPage) {
            if (playing) isAudioPlay = true
        } else {
            notificationAudioPlaying = playing
            viewModel.goToPage(aya.page, animate = false)
        }
    }

    // Playback-state subscriber: reflect audio states from the foreground
    // service (delivered via AudioPlaybackStateHolder) in the page UI
    private fun onAudioStateChanged(audioState: AudioPlaybackState) {
        when (audioState) {
            AudioPlaybackState.PAUSED -> togglePauseState(false)
            AudioPlaybackState.RESUMED, AudioPlaybackState.PLAYING -> {
                pageViewModel.audioPrepared = true
                togglePlayState(false)
            }
            AudioPlaybackState.PLAY_NEXT, AudioPlaybackState.COMPLETED -> followAudio(forward = true)
            AudioPlaybackState.PLAY_PREV -> followAudio(forward = false)
            AudioPlaybackState.STOPPED -> onClickStop()
            AudioPlaybackState.NOT_DOWNLOADED -> onAyaAudioNotFound()
            AudioPlaybackState.GROUP_REPEAT_COMPLETED -> playRepeatStart(startGroupRepeatPage)
        }
    }

    // move the highlight with the audio, turning the page past its first or last aya
    private fun followAudio(forward: Boolean) {
        when (val step = pageViewModel.stepAudio(currentPage, forward)) {
            is AyaStep.ToAya -> pageViewModel.selectedAyaOn(currentPage)?.let { checkAyaRecorderState(it.id) }
            is AyaStep.ToPage -> autoSwipPage(step.page)
            AyaStep.None -> Unit
        }
    }

    companion object {
        private const val ARG_INIT_PAGE = "ARG_INIT_PAGE"
        private const val ARG_FROM_NOTFICATION = "ARG_FROM_NOTIFICATION"
        private const val ARG_INIT_AYA = "ARG_INIT_AYA"
        private const val TAG_RECITER_FOR_DOWNLOAD = "ReciterForDownloadDialog"

        fun newInstance(): MushafFragment {
            return MushafFragment()
        }

        /**
         * Create a MushafFragment instance initialized at the given page.
         *
         * @param initPageNumber
         * @return
         */
        fun newInstance(initPageNumber: Int): MushafFragment {
            val mushafFragment = MushafFragment()
            val bundle = Bundle()
            bundle.putInt(ARG_INIT_PAGE, initPageNumber)
            mushafFragment.arguments = bundle
            return mushafFragment
        }

        /**
         * Create a MushafFragment instance initialized at the given page & highlighting the given aya.
         *
         * @param initPageNumber
         * @param initAyaId
         * @return
         */
        fun newInstance(initPageNumber: Int, initAyaId: Int): MushafFragment {
            val mushafFragment = MushafFragment()
            val bundle = Bundle()
            bundle.putInt(ARG_INIT_PAGE, initPageNumber)
            bundle.putInt(ARG_INIT_AYA, initAyaId)
            mushafFragment.arguments = bundle
            return mushafFragment
        }

        fun newNotificationInstance(ayaId: Int): MushafFragment {
            val mushafFragment = MushafFragment()
            val bundle = Bundle()
            bundle.putBoolean(ARG_FROM_NOTFICATION, true)
            bundle.putInt(ARG_INIT_AYA, ayaId)
            mushafFragment.arguments = bundle
            return mushafFragment
        }
    }
}
