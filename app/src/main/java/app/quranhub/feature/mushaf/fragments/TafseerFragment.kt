package app.quranhub.feature.mushaf.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager.getQuranTranslationLanguage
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

    override fun onAttach(context: Context) {
        super.onAttach(context)
        navDrawerListener = context as? ToolbarActionsListener
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        viewModel = ViewModelProvider(this@TafseerFragment)[TafseerViewModel::class.java]
        val args = requireArguments()
        viewModel.start(
            suraName = args.getString(ARG_SURA_NAME).orEmpty(),
            suraNumber = args.getInt(ARG_SURA_NUMBER),
            ayaNumber = args.getInt(ARG_AYA_NUMBER),
            bookDbName = args.getString(ARG_BOOK_DB_NAME),
            bookName = args.getString(ARG_BOOK_NAME),
        )
        viewModel.refreshLanguages()
        setContent {
            QuranhubTheme {
                TafseerRoute(
                    viewModel = viewModel,
                    onMenuClick = { navDrawerListener?.onNavDrawerClick() },
                    onLanguageClick = ::onOpenLangFilter,
                    onSuraClick = ::onOpenSuraFilter,
                    onBookClick = ::onOpenBooksFilter,
                )
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        childFragmentManager.setFragmentResultListener(REQUEST_TRANS_LANG, viewLifecycleOwner) { _, bundle ->
            viewModel.onTranslationLanguageChanged(
                Constants.Language.CODES[bundle.getInt(OptionsListDialogFragment.RESULT_ITEM_INDEX)]
            )
            onOpenBooksFilter()
        }
        childFragmentManager.setFragmentResultListener(
            TranslationsDialogFragment.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            val book = TranslationsDialogFragment.bookFromResult(bundle)
            viewModel.onBookSelected(book.databaseName, book.id, book.name)
        }
    }

    override fun onDetach() {
        super.onDetach()
        navDrawerListener = null
    }

    private fun onOpenSuraFilter() {
        OptionDialog.getInstance(
            ArrayList(resources.getStringArray(R.array.sura_name).toList()),
            viewModel.uiState.value.suraName,
            1,
            getString(R.string.suras)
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
            viewModel.uiState.value.languageIndex,
            requireContext(),
            REQUEST_TRANS_LANG,
            RC_TRANS_LANG_SETTING
        ).show(childFragmentManager, "trans_lang_dialog")
    }

    override fun onItemClick(optionName: String?, optionIndex: Int, requestCode: Int) {
        viewModel.onSuraSelected(optionIndex + 1, optionName.orEmpty())
    }

    companion object {

        private const val RC_TRANS_LANG_SETTING = 2
        private const val REQUEST_TRANS_LANG = "TafseerFragment:trans_lang"
        private const val ARG_SURA_NAME = "ARG_SURA_NAME"
        private const val ARG_SURA_NUMBER = "ARG_PAGE_NUMBER"
        private const val ARG_BOOK_DB_NAME = "ARG_BOOK_DB_NAME"
        private const val ARG_BOOK_NAME = "ARG_BOOK_NAME"
        private const val ARG_AYA_NUMBER = "ARG_AYA_NUMBER"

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
