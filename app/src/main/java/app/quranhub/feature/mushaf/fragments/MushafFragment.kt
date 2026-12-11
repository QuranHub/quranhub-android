package app.quranhub.feature.mushaf.fragments

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.viewpager.widget.ViewPager
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.core.common.flowholder.DownloadFinishedHolder
import app.quranhub.databinding.FragmentMushafBinding
import app.quranhub.core.ui.dialogs.QuranRecitersDialogFragment
import app.quranhub.core.ui.dialogs.QuranRecitersDialogFragment.ReciterSelectionListener
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.adapter.QuranViewPagerAdapter
import app.quranhub.feature.mushaf.audio_manager.AyaAudioService
import app.quranhub.feature.mushaf.audio_manager.SharedRepeatModel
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
import app.quranhub.core.common.flowholder.AudioPlaybackState
import app.quranhub.core.common.flowholder.AudioPlaybackStateHolder
import app.quranhub.feature.mushaf.flowholder.QuranPageClickHolder
import app.quranhub.core.data.model.QuranPageInfo
import app.quranhub.feature.mushaf.model.RepeatModel
import app.quranhub.core.data.model.SuraVersesNumber
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel
import app.quranhub.core.common.util.InsetsUtils
import app.quranhub.core.common.util.LocaleUtils.formatNumber
import app.quranhub.core.common.util.ScreenUtils.isLandscape
import app.quranhub.core.common.util.ScreenUtils.isPortrait
import app.quranhub.core.common.util.ScreenUtils.keepScreenOn
import app.quranhub.core.data.util.SharedPrefsUtils.getBoolean
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetBehavior.BottomSheetCallback
import me.toptas.fancyshowcase.FancyShowCaseQueue
import me.toptas.fancyshowcase.FancyShowCaseView
import me.toptas.fancyshowcase.FocusShape
import kotlinx.coroutines.launch
import java.util.Locale
import androidx.activity.result.contract.ActivityResultContracts

class MushafFragment : Fragment(), QuranFooterCallbacks,
    AyaAudioListener, StopRecordingListener, ReciterSelectionListener, AyaRecorderPlayerListener,
    AyaRepeatListener {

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
                MushafViewModel(requireActivity().application)
            }
        }
    }

    private var quranPageIndex = 0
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
    private var quranPageFragment: QuranPageFragment? = null
    private var ayaHasRecorder = false
    private var suraVersesNumberArrayList: ArrayList<SuraVersesNumber>? = null
    private var selectedAyaAudio: Aya? = null
    private var recitationId = 0
    private var isOriented = false
    private var bookDbName = "default"
    private var bookName: String? = null
    private var sheetBehavior: BottomSheetBehavior<*>? = null
    private var pagerAdapter: QuranViewPagerAdapter? = null
    private var footerbarFragment: MushafBottomBarFragment? = null
    private var headerbarFragment: MushafTopBarFragment? = null
    private var isBottomSheetVisible = false
    private var isAudioDialogOpen = false
    private var isAudioPlay = false
    private var initAudioOnFirstAya = false
    private var initAudioInRepeatGroup = false
    private var initAyaFromNotification = false
    private var startGroupRepeatPage = 0
    var firstAyaInRepeatGroup = 0
        private set
    var fromSuraDownloaded = 0
        private set
    private var notificationCurrentAya: Aya? = null
    private var audioServiceIntent: Intent? = null
    private var appliedNightMode = false
    private var appliedZoom = 1f

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("auido_dialog_state", isAudioDialogOpen)
        outState.putBoolean("auido_playing_state", isAudioPlay)
        outState.putBoolean("aya_has_recorder", ayaHasRecorder)
        outState.putInt("aya_id", ayaId)
        outState.putInt("start_group_page", startGroupRepeatPage)
        outState.putInt("first_repeat_aya", firstAyaInRepeatGroup)
        outState.putInt("from_sura_downloaded", fromSuraDownloaded)
        outState.putInt("page_index", quranPageIndex)
        if (sheetBehavior != null && sheetBehavior!!.state == BottomSheetBehavior.STATE_EXPANDED) {
            onCloseTranslationDiaog()
        }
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
        observeViewModel()

        quranPageIndex = Constants.Quran.NUM_OF_PAGES - 1
        initAyaId = -1 // No aya selected
        initFragments()
        getFragmentArguments(savedInstanceState != null)
        getPrevState(savedInstanceState)
        listenViewPagerSwipe()
        initViewPager(savedInstanceState != null)
        observeOnBottomSheetChanged()
        observeOnQuranSeekbarChange()
        if (AppPreferencesManager.getScreenReadingBacklightSetting(requireContext())) {
            // disable the screen timeout
            keepScreenOn(requireActivity(), true)
        }
        checkOrientationType()
        observeQuranPageClicks()
        observeAudioPlaybackState()
        observeDownloadFinished()
    }

    // Toggle the mushaf chrome bars whenever the user taps a Quran page image
    // (typed flow holder replacing the former QuranPageClickEvent)
    private fun observeQuranPageClicks() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                QuranPageClickHolder.pageClicks.collect { viewModel.toggleBars() }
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

    // Collect the mushaf ViewModel's state and one-time events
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
                        // Only notify the adapter when night mode actually changed:
                        // setNightMode() triggers notifyDataSetChanged() which recreates
                        // every page fragment (POSITION_NONE), making the page image
                        // flash at its unscaled size when the fragments rebuild
                        if (state.zoom != appliedZoom) {
                            appliedZoom = state.zoom
                            pagerAdapter?.setZoomScaleFactor(state.zoom)
                        }
                        if (state.nightMode != appliedNightMode) {
                            appliedNightMode = state.nightMode
                            pagerAdapter?.setNightMode(state.nightMode)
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
                                onGetAyaRecorder(event.recorderPath)
                            is MushafViewModel.MushafEvent.FromAyaPageLoaded ->
                                onGetAyaPage(event.page)
                            is MushafViewModel.MushafEvent.NotificationAyaLoaded ->
                                onGetCurrentAyaFromNotification(event.aya)
                            is MushafViewModel.MushafEvent.ShowMessage ->
                                Toast.makeText(activity, event.message, Toast.LENGTH_LONG).show()
                            is MushafViewModel.MushafEvent.PageChanged -> Unit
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
            isOriented = true
            isAudioPlay = it.getBoolean("auido_playing_state")
            isAudioDialogOpen = it.getBoolean("auido_dialog_state")
            ayaHasRecorder = it.getBoolean("aya_has_recorder")
            firstAyaInRepeatGroup = it.getInt("first_repeat_aya")
            fromSuraDownloaded = it.getInt("from_sura_downloaded")
            ayaId = it.getInt("aya_id")
            quranPageIndex = it.getInt("page_index")
            startGroupRepeatPage = it.getInt("start_group_page")
            checkAudioDialogState()
        }
    }

    private fun getFragmentArguments(withPrevState: Boolean) {
        surasName = resources.getStringArray(R.array.sura_name)
        arguments?.let {
            val selectedPage = it.getInt(ARG_INIT_PAGE, 1)
            quranPageIndex = Constants.Quran.NUM_OF_PAGES - selectedPage
            initAyaId = it.getInt(ARG_INIT_AYA, -1)
            if (it.getBoolean(ARG_FROM_NOTFICATION, false) &&
                initAyaId != -1 && !withPrevState
            ) {
                selectNotificationAya()
            }
            AppPreferencesManager.persistLastReadPage(requireActivity(), Constants.Quran.NUM_OF_PAGES - quranPageIndex)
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
        _binding?.quranViewpager?.post {
            if (!isAdded) return@post
            _binding?.let { ayaAudioPopup?.showPopup(it.quranViewpager) }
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
                binding.quranViewpager.currentItem =
                    Constants.Quran.NUM_OF_PAGES - seekBar.progress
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
                .focusOn(binding.quranViewpager)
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

    override fun onPause() {
        super.onPause()
        AppPreferencesManager.persistLastReadPage(requireActivity(), Constants.Quran.NUM_OF_PAGES - quranPageIndex)
    }

    override fun onDestroyView() {
        // Drop pending seekbar hide callbacks first; the runnable itself is
        // _binding-safe, but there is no reason to let it outlive the view.
        seekbarPageRunnable?.let { seekbarPageHandler?.removeCallbacks(it) }
        seekbarPageHandler = null
        seekbarPageRunnable = null
        super.onDestroyView()
        _binding = null
        quranPageFragment = null
        if (AppPreferencesManager.getScreenReadingBacklightSetting(requireContext())) {
            // re-enable the screen timeout
            keepScreenOn(requireActivity(), false)
        }
        dismissAudioPopup()
    }

    private fun listenViewPagerSwipe() {
        binding.quranViewpager.addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
            override fun onPageScrolled(
                position: Int,
                positionOffset: Float,
                positionOffsetPixels: Int
            ) {
            }

            override fun onPageSelected(position: Int) {
                setSelectedPageViews(position)
            }

            override fun onPageScrollStateChanged(state: Int) {}
        })
    }

    private fun setSelectedPageViews(position: Int) {
        quranPageFragment = null
        quranPageIndex = position
        setPageNumber(position)
        setSeekbarProgress(position)
        setPageDir()
        viewModel.goToPage(Constants.Quran.NUM_OF_PAGES - position, animate = false)
        onCloseTranslationDiaog()
        if (!isOriented) {
            checkAudioAutoPlay()
        } else {
            isOriented = false
        }
    }

    private fun checkAudioAutoPlay() {
        setCurrentQuranPageFragment()
        // auto play audio when user swipe to page and the audio is playing OR last aya in page is finished and will start audio for first aya in new paeg
        if (initAudioOnFirstAya || isAudioDialogOpen && isAudioPlay) {
            quranPageFragment!!.playFirstAyaAudio()
            initAudioOnFirstAya = false
        }

        // play audio for from-aya in repeating interval
        if (initAudioInRepeatGroup) {
            initAudioInRepeatGroup = false
            quranPageFragment!!.playMiddleAyaAudio()
        }

        // set current aya with draw shadow when open mushaf from audio notification
        if (initAyaFromNotification) {
            initAyaFromNotification = false
            if (getBoolean(requireActivity(), AyaAudioService.AUDIO_PLAYING, false)) {
                isAudioPlay = true
            }
            quranPageFragment!!.setCurrentAyaFromNotification(notificationCurrentAya)
        }
    }

    private fun setCurrentQuranPageFragment() {
        val cached = quranPageFragment
        if (cached != null && cached.isAdded && !cached.isDetached) return
        // Cached page is stale (detached/recycled after notifyDataSetChanged with
        // POSITION_NONE, or left over from a destroyed view) — re-resolve it.
        // Audio state events arriving in between must not act on a detached page.
        val binding = _binding ?: run {
            quranPageFragment = null
            return
        }
        val adapter = binding.quranViewpager.adapter ?: run {
            quranPageFragment = null
            return
        }
        quranPageFragment = adapter.instantiateItem(
            binding.quranViewpager,
            binding.quranViewpager.currentItem
        ) as? QuranPageFragment
    }

    private fun setPageDir() {
        if (quranPageIndex % 2 == 0) { // quranPageIndex is even
            headerbarFragment!!.setPageDir(MushafTopBarFragment.PAGE_DIR_LEFT)
        } else { // quranPageIndex is odd
            headerbarFragment!!.setPageDir(MushafTopBarFragment.PAGE_DIR_RIGHT)
        }
    }

    private fun setPageNumber(position: Int) {
        val page = formatNumber(Constants.Quran.NUM_OF_PAGES - position)
        footerbarFragment!!.setCurrentPage(page)
    }

    private fun setSeekbarProgress(position: Int) {
        binding.quranSeekbar.progress = Constants.Quran.NUM_OF_PAGES - position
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
        viewModel.goToPage(Constants.Quran.NUM_OF_PAGES - quranPageIndex, animate = false)
    }

    private fun initViewPager(isInstanceSaved: Boolean) {
        val quranImageBaseUrl: String = when (recitationId) {
            Constants.Recitation.HAFS_ID -> Constants.Quran.HAFS_IMG_BASE_URL
            Constants.Recitation.WARSH_ID -> Constants.Quran.WARSH_IMG_BASE_URL
            else -> throw RuntimeException("Cannot identify recitation")
        }
        val quranPageImages: MutableList<String> = mutableListOf()
        for (i in Constants.Quran.NUM_OF_PAGES downTo 1) {
            val imageName = when (recitationId) {
                Constants.Recitation.HAFS_ID -> String.format(Locale.US, "%d.jpg", i)
                Constants.Recitation.WARSH_ID -> String.format(Locale.US, "%d.png", i)
                else -> throw RuntimeException("Cannot identify recitation")
            }
            quranPageImages.add(quranImageBaseUrl + imageName)
        }
        pagerAdapter = QuranViewPagerAdapter(
            childFragmentManager,
            quranPageImages,
            viewModel.uiState.value.nightMode,
            viewModel.uiState.value.zoom,
            initAyaId
        )
        binding.quranViewpager.adapter = pagerAdapter
        appliedNightMode = viewModel.uiState.value.nightMode
        appliedZoom = viewModel.uiState.value.zoom
        if (!isInstanceSaved) {
            binding.quranViewpager.currentItem = quranPageIndex
        }
        setSeekbarProgress(quranPageIndex)
        // handle bug in viewpager onSelectedPage callback not called when position is 0
        if (quranPageIndex == 0) {
            setSelectedPageViews(0)
        }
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
        binding.translationBottomSheet.nextIv.setOnClickListener { onGetNextAyaTafseer() }
        binding.translationBottomSheet.prevIv.setOnClickListener { onClickPrevAya() }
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
    private fun onGetAyaRecorder(recorderPath: String) {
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

    private fun setTafseerUserAction(isClickPrev: Boolean) {
        quranPageFragment!!.drawActionShadow(isClickPrev)
        val selectedAya = quranPageFragment!!.currentAya
        if (book != null) {
            viewModel.getAyaTafseer(selectedAya!!.id)
        } else {
            onGetAyaTafseer(selectedAya!!.tafseer)
        }
    }

    // get next aya tafseer
    private fun onGetNextAyaTafseer() {
        setCurrentQuranPageFragment()
        val selectedAyaIndex = quranPageFragment!!.currentAyaIndex
        val numOfAyaInPage = quranPageFragment!!.numOfAyaInPage
        if (selectedAyaIndex != numOfAyaInPage - 1) {
            setTafseerUserAction(false)
        }
    }

    // get prev aya tafseer
    private fun onClickPrevAya() {
        setCurrentQuranPageFragment()
        val selectedAyaIndex = quranPageFragment!!.currentAyaIndex
        if (selectedAyaIndex != 0) {
            setTafseerUserAction(true)
        }
    }

    // open audio dailog actions for selected aya
    fun openAyaAudioDialog() {
        // Can be invoked from QuranPageFragment.onListenClick or notification
        // paths after onDestroyView; dereferencing binding then NPEs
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
        setCurrentQuranPageFragment()
        // if play audio with no selected aya => the audio play on first aya in page
        if (isAudioPlay) {
            togglePauseState(true)
        } else {
            // The audio popup is a PopupWindow and can still deliver clicks while this
            // fragment's view is gone or the pager has no resolved page yet (e.g. right
            // after returning from DownloadsManagerActivity). There is no page to act on.
            val page = quranPageFragment ?: return
            if (page.currentAya == null) page.playFirstAyaAudio() else togglePlayState(true)
        }
    }

    override fun onClickRepeat() {
        setCurrentQuranPageFragment()
        val currentAya = (quranPageFragment ?: return).currentAya
        val repeatDialog = getInstance(suraVersesNumberArrayList, currentAya)
        showDialog(repeatDialog, "AyaRepeatDialog")
    }

    fun playNextAyaAudio() {
        if (quranPageFragment?.currentAya != null) {
            if (quranPageFragment!!.currentAyaIndex != quranPageFragment!!.numOfAyaInPage - 1) {
                audioServiceIntent!!.action = AyaAudioService.ACTION_NEXT
                audioServiceIntent!!.putExtra(
                    AyaAudioService.AYA_ID_KEY,
                    quranPageFragment!!.currentAyaId + 1
                )
                startAudioService()
            } else {
                swipToNextQuranPage()
            }
        }
    }

    fun playPrevAyaAudio() {
        if (quranPageFragment?.currentAya != null) {
            if (quranPageFragment!!.currentAyaIndex != 0) {
                audioServiceIntent!!.action = AyaAudioService.ACTION_PREVIOUS
                audioServiceIntent!!.putExtra(
                    AyaAudioService.AYA_ID_KEY,
                    quranPageFragment!!.currentAyaId - 1
                )
                startAudioService()
            } else {
                swipToPrevQuranPage()
            }
        }
    }

    // handle user click to play next aya audio
    override fun onPlayNextAya() {
        setCurrentQuranPageFragment()
        playNextAyaAudio()
    }

    // handle user click to play prev aya audio
    override fun onPlayPrevAya() {
        setCurrentQuranPageFragment()
        playPrevAyaAudio()
    }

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
        setCurrentQuranPageFragment()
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
        _binding?.quranViewpager?.let { ayaAudioPopup?.showPopup(it) }
        ayaAudioPopup!!.setRecordState(true)
        ayaHasRecorder = true
        isAudioDialogOpen = true
    }

    override fun onClickDeleteRecorder() {
        _binding?.quranViewpager?.let { ayaAudioPopup?.showPopup(it) }
        isAudioDialogOpen = true
        ayaHasRecorder = false
        ayaAudioPopup!!.setRecordState(false)
        viewModel.deleteAyaVoiceRecorder(ayaId)
    }

    private fun autoSwipPage(page: Int) {
        val currentBinding = _binding ?: return
        isOriented = false
        isAudioPlay = false
        ayaAudioPopup!!.setPauseState()
        currentBinding.quranViewpager.setCurrentItem(page, true)
    }

    // start audio of selected aya after it downloaded its sura audios
    private fun onDownloadAudioFinished() {
        // Dialog-open is restored; selectedAyaAudio is not.
        val aya = selectedAyaAudio ?: return
        if (!isAudioDialogOpen) return
        firstAyaInRepeatGroup = aya.suraAya
        fromSuraDownloaded = aya.sura
        Log.d("ww9", "onDownloadAudioFinished: $firstAyaInRepeatGroup , $fromSuraDownloaded")
        if (quranPageIndex != Constants.Quran.NUM_OF_PAGES - aya.page) {
            initAudioInRepeatGroup = true
            autoSwipPage(Constants.Quran.NUM_OF_PAGES - aya.page)
        } else {
            setCurrentQuranPageFragment()
            quranPageFragment?.playMiddleAyaAudio()
        }
    }

    // go to next quran page after last aya audio was finished in current page
    fun swipToNextQuranPage() {
        if (quranPageIndex != 0) {
            initAudioOnFirstAya = true
            autoSwipPage(quranPageIndex - 1)
        }
    }

    fun swipToPrevQuranPage() {
        if (quranPageIndex != Constants.Quran.NUM_OF_PAGES) {
            initAudioOnFirstAya = true
            autoSwipPage(quranPageIndex + 1)
        }
    }

    // swip to from-aya interval when repeating group is finsihed
    fun swipToFirstAyaInRepeatGroup() {
        setCurrentQuranPageFragment()
        if (startGroupRepeatPage != quranPageIndex) {
            initAudioInRepeatGroup = true
            autoSwipPage(startGroupRepeatPage)
        } else {
            quranPageFragment!!.playMiddleAyaAudio()
        }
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
        var page = page
        setCurrentQuranPageFragment()
        page = Constants.Quran.NUM_OF_PAGES - page
        startGroupRepeatPage = page
        if (page != quranPageIndex) {
            initAudioInRepeatGroup = true
            autoSwipPage(page)
        } else {
            quranPageFragment!!.playMiddleAyaAudio()
        }
    }

    fun setSelectedAyaAudio(selectedAyaAudio: Aya?) {
        this.selectedAyaAudio = selectedAyaAudio
    }

    override fun onReciterSelected(recitationId: Int, reciter: ReciterModel) {
        setCurrentQuranPageFragment()
        quranPageFragment?.onListenClick()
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
        setCurrentQuranPageFragment()
        val page = quranPageFragment ?: return
        if (page.currentAya != null) {
            audioServiceIntent!!.putExtra(
                AyaAudioService.AYA_ID_KEY,
                page.currentAyaId
            )
            audioServiceIntent!!.action = AyaAudioService.ACTION_PLAY
            startAudioService()
        }
    }

    fun togglePlayState(checkPlayAudio: Boolean) {
        setCurrentQuranPageFragment()
        isAudioPlay = true
        ayaAudioPopup!!.setPlayState()
        if (checkPlayAudio) {
            val page = quranPageFragment ?: return
            if (page.isAyaAudioDownloaded) resumeAyaAudio() else playAudioService()
        }
    }

    fun togglePauseState(checkPauseAudio: Boolean) {
        isAudioPlay = false
        ayaAudioPopup!!.setPauseState()
        if (checkPauseAudio) pauseAyaAudio()
    }

    // get current aya info which it playing in audio notification
    private fun onGetCurrentAyaFromNotification(aya: Aya) {
        initAyaFromNotification = true
        notificationCurrentAya = aya
        // ViewModel event can be delivered during teardown; skip page jump then.
        _binding?.quranViewpager?.currentItem = Constants.Quran.NUM_OF_PAGES - aya.page
    }

    // Playback-state subscriber: reflect audio states from the foreground
    // service (delivered via AudioPlaybackStateHolder) in the page UI
    private fun onAudioStateChanged(audioState: AudioPlaybackState) {
        setCurrentQuranPageFragment()
        when (audioState) {
            AudioPlaybackState.PAUSED -> togglePauseState(false)
            AudioPlaybackState.RESUMED, AudioPlaybackState.PLAYING -> {
                quranPageFragment!!.isAyaAudioDownloaded = true
                togglePlayState(false)
            }
            AudioPlaybackState.PLAY_NEXT -> {
                if (quranPageFragment!!.currentAyaIndex != quranPageFragment!!.numOfAyaInPage - 1) {
                    quranPageFragment!!.drawActionShadow(false)
                    quranPageFragment!!.currentAya?.let { checkAyaRecorderState(it.id) }
                } else {
                    swipToNextQuranPage()
                }
            }
            AudioPlaybackState.PLAY_PREV -> {
                if (quranPageFragment!!.currentAyaIndex != 0) {
                    quranPageFragment!!.drawActionShadow(true)
                    quranPageFragment!!.currentAya?.let { checkAyaRecorderState(it.id) }
                } else {
                    swipToPrevQuranPage()
                }
            }
            AudioPlaybackState.STOPPED -> onClickStop()
            AudioPlaybackState.COMPLETED -> {
                if (quranPageFragment!!.currentAyaIndex == quranPageFragment!!.numOfAyaInPage - 1) {
                    swipToNextQuranPage()
                } // play audio of next aya after current aya audio was finished
                else {
                    quranPageFragment!!.drawActionShadow(false)
                    // Page ayas may still be unloaded, so currentAya is null (Crashlytics 5028a1f7).
                    quranPageFragment!!.currentAya?.let { checkAyaRecorderState(it.id) }
                }
            }
            AudioPlaybackState.NOT_DOWNLOADED -> {
                // setCurrentQuranPageFragment above already drops stale refs;
                // double-guard here — onAyaAudioNotFound needs an attached
                // page (requireContext/dialogs), audio events can win the race
                // with paging/recycling.
                val pageFragment = quranPageFragment
                if (pageFragment != null && pageFragment.isAdded && !pageFragment.isDetached) {
                    pageFragment.onAyaAudioNotFound()
                }
            }
            AudioPlaybackState.GROUP_REPEAT_COMPLETED -> swipToFirstAyaInRepeatGroup()
        }
    }

    companion object {
        private val TAG = MushafFragment::class.java.simpleName

        private const val ARG_INIT_PAGE = "ARG_INIT_PAGE"
        private const val ARG_FROM_NOTFICATION = "ARG_FROM_NOTIFICATION"
        private const val ARG_INIT_AYA = "ARG_INIT_AYA"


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