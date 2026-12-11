package app.quranhub.feature.mushaf.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager.getAppLangSetting
import app.quranhub.core.data.local.prefs.AppPreferencesManager.getQuranTranslationLanguage
import app.quranhub.core.data.local.prefs.AppPreferencesManager.persistQuranTranslationLanguage
import app.quranhub.core.ui.dialogs.OptionsListDialogFragment
import app.quranhub.core.ui.interfaces.ToolbarActionsListener
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.mushaf.dialogs.OptionDialog
import app.quranhub.feature.mushaf.dialogs.TranslationsDialogFragment
import app.quranhub.feature.mushaf.ui.TafseerRoute
import app.quranhub.feature.mushaf.viewmodel.TafseerViewModel

class TafseerFragment : Fragment(), OptionDialog.ItemClickListener {

    private var navDrawerListener: ToolbarActionsListener? = null
    private lateinit var viewModel: TafseerViewModel
    private var query by mutableStateOf("")
    private var suraName by mutableStateOf("")
    private var suraNumber = 0
    private var ayaNumber by mutableIntStateOf(0)
    private var translationLanguage by mutableStateOf("")

    override fun onAttach(context: Context) {
        super.onAttach(context)
        navDrawerListener = context as? ToolbarActionsListener
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val args = requireArguments()
        suraName = args.getString(ARG_SURA_NAME).orEmpty()
        suraNumber = args.getInt(ARG_SURA_NUMBER)
        ayaNumber = args.getInt(ARG_AYA_NUMBER)
        if (savedInstanceState != null) {
            query = savedInstanceState.getString(STATE_QUERY).orEmpty()
            suraName = savedInstanceState.getString(STATE_SURA_NAME).orEmpty()
            suraNumber = savedInstanceState.getInt(STATE_SURA_NUMBER)
        }
        translationLanguage = getQuranTranslationLanguage(requireContext())
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        viewModel = ViewModelProvider(this@TafseerFragment)[TafseerViewModel::class.java]
        val args = requireArguments()
        viewModel.setSelectedBook(args.getString(ARG_BOOK_DB_NAME), args.getString(ARG_BOOK_NAME))
        viewModel.loadInitialTafseers(suraNumber)
        val appLanguage = getAppLangSetting(requireContext())
        setContent {
            QuranhubTheme {
                TafseerRoute(
                    viewModel = viewModel,
                    languageName = getString(
                        Constants.Language.NAMES_STR_IDS[Constants.Language.CODES.indexOf(translationLanguage)]
                    ),
                    suraName = suraName,
                    query = query,
                    rowsLeftToRight = appLanguage != Constants.Language.ARABIC_CODE &&
                        translationLanguage != Constants.Language.ARABIC_CODE,
                    ayaNumber = ayaNumber,
                    onMenuClick = { navDrawerListener?.onNavDrawerClick() },
                    onLanguageClick = ::onOpenLangFilter,
                    onSuraClick = ::onOpenSuraFilter,
                    onBookClick = ::onOpenBooksFilter,
                    onQueryChange = { query = it },
                )
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        childFragmentManager.setFragmentResultListener(REQUEST_TRANS_LANG, viewLifecycleOwner) { _, bundle ->
            onLanguageSelected(bundle.getInt(OptionsListDialogFragment.RESULT_ITEM_INDEX))
        }
        childFragmentManager.setFragmentResultListener(
            TranslationsDialogFragment.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            val book = TranslationsDialogFragment.bookFromResult(bundle)
            viewModel.onBookSelected(book.databaseName, book.id, book.name)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_QUERY, query)
        outState.putString(STATE_SURA_NAME, suraName)
        outState.putInt(STATE_SURA_NUMBER, suraNumber)
    }

    override fun onDetach() {
        super.onDetach()
        navDrawerListener = null
    }

    private fun onOpenSuraFilter() {
        OptionDialog.getInstance(
            ArrayList(resources.getStringArray(R.array.sura_name).toList()), suraName, 1, getString(R.string.suras)
        ).show(childFragmentManager, "trans_sura_dialog")
    }

    private fun onOpenBooksFilter() {
        TranslationsDialogFragment.newInstance(getQuranTranslationLanguage(requireContext()))
            .show(childFragmentManager, "trans_book_dialog")
    }

    private fun onOpenLangFilter() {
        OptionsListDialogFragment.getInstance(
            getString(R.string.translation_lang_setting_dialog_title),
            Constants.Language.NAMES_STR_IDS,
            Constants.Language.CODES.indexOf(translationLanguage),
            requireContext(),
            REQUEST_TRANS_LANG,
            RC_TRANS_LANG_SETTING
        ).show(childFragmentManager, "trans_lang_dialog")
    }

    private fun onLanguageSelected(index: Int) {
        val langCode = Constants.Language.CODES[index]
        persistQuranTranslationLanguage(requireContext(), langCode)
        viewModel.onTranslationLanguageChanged(langCode)
        translationLanguage = langCode
        onOpenBooksFilter()
    }

    override fun onItemClick(optionName: String?, optionIndex: Int, requestCode: Int) {
        query = ""
        suraName = optionName.orEmpty()
        suraNumber = optionIndex + 1
        ayaNumber = 1
        viewModel.onSuraSelected(suraNumber)
    }

    companion object {

        private const val RC_TRANS_LANG_SETTING = 2
        private const val REQUEST_TRANS_LANG = "TafseerFragment:trans_lang"
        private const val ARG_SURA_NAME = "ARG_SURA_NAME"
        private const val ARG_SURA_NUMBER = "ARG_PAGE_NUMBER"
        private const val ARG_BOOK_DB_NAME = "ARG_BOOK_DB_NAME"
        private const val ARG_BOOK_NAME = "ARG_BOOK_NAME"
        private const val ARG_AYA_NUMBER = "ARG_AYA_NUMBER"
        private const val STATE_QUERY = "input_search"
        private const val STATE_SURA_NAME = "sura_name"
        private const val STATE_SURA_NUMBER = "sura_number"

        fun newInstance(
            suraName: String?,
            suraNumber: Int,
            bookDbName: String?,
            bookName: String?,
            ayaNumber: Int
        ): TafseerFragment {
            val tafseerFragment = TafseerFragment()
            val bundle = Bundle()
            bundle.putString(ARG_SURA_NAME, suraName)
            bundle.putInt(ARG_SURA_NUMBER, suraNumber)
            bundle.putString(ARG_BOOK_DB_NAME, bookDbName)
            bundle.putString(ARG_BOOK_NAME, bookName)
            bundle.putInt(ARG_AYA_NUMBER, ayaNumber)
            tafseerFragment.arguments = bundle
            return tafseerFragment
        }
    }
}
