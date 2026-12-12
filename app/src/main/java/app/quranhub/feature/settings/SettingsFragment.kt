package app.quranhub.feature.settings

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.quranhub.BuildConfig
import app.quranhub.R
import app.quranhub.core.common.base.BaseActivity
import app.quranhub.core.common.util.LocaleUtils.setAppLanguage
import app.quranhub.core.data.Constants
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.core.ui.dialogs.OptionsListDialogFragment
import app.quranhub.core.ui.dialogs.QuranRecitersDialogFragment
import app.quranhub.core.ui.dialogs.QuranRecitersDialogFragment.ReciterSelectionListener
import app.quranhub.core.ui.theme.QuranhubTheme

class SettingsFragment : Fragment(), OptionsListDialogFragment.ItemSelectionListener,
    ReciterSelectionListener {

    private val viewModel: SettingsViewModel by viewModels {
        viewModelFactory {
            initializer {
                SettingsViewModel(requireActivity().application)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            QuranhubTheme {
                SettingsRoute(
                    viewModel = viewModel,
                    onAppLanguageChanged = { langCode ->
                        setAppLanguage(requireContext(), langCode)
                        (requireActivity() as BaseActivity).restart()
                    },
                    onAppLanguageClick = ::showAppLanguageDialog,
                    onTranslationLanguageClick = ::showTranslationLanguageDialog,
                    onRecitationClick = ::showRecitationDialog,
                    onReciterClick = ::showRecitersDialog,
                    onAppVersionClick = {
                        Toast.makeText(
                            requireContext(), "v" + BuildConfig.VERSION_NAME, Toast.LENGTH_SHORT
                        ).show()
                    },
                    onShareAppClick = ::shareApp,
                )
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        observeDialogResults()
    }

    private fun observeDialogResults() {
        val listener =
            { _: String, bundle: Bundle ->
                onItemSelected(
                    bundle.getInt(OptionsListDialogFragment.RESULT_REQUEST_CODE),
                    bundle.getInt(OptionsListDialogFragment.RESULT_ITEM_INDEX)
                )
            }
        childFragmentManager.setFragmentResultListener(
            REQUEST_APP_LANG, viewLifecycleOwner, listener
        )
        childFragmentManager.setFragmentResultListener(
            REQUEST_TRANS_LANG, viewLifecycleOwner, listener
        )
        childFragmentManager.setFragmentResultListener(
            REQUEST_RECITATION, viewLifecycleOwner, listener
        )
    }

    private fun showAppLanguageDialog() {
        OptionsListDialogFragment.getInstance(
            getString(R.string.app_lang_setting_dialog_title),
            Constants.Language.NAMES_STR_IDS,
            Constants.Language.FLAGS_DRAWABLE_IDS,
            viewModel.uiState.value.appLangIndex,
            requireContext(),
            REQUEST_APP_LANG,
            RC_APP_LANG_SETTING
        ).show(childFragmentManager, "AppLangDialog")
    }

    private fun showTranslationLanguageDialog() {
        OptionsListDialogFragment.getInstance(
            getString(R.string.translation_lang_setting_dialog_title),
            Constants.Language.NAMES_STR_IDS,
            Constants.Language.FLAGS_DRAWABLE_IDS,
            viewModel.uiState.value.translationLangIndex,
            requireContext(),
            REQUEST_TRANS_LANG,
            RC_TRANS_LANG_SETTING
        ).show(childFragmentManager, "TransLangDialog")
    }

    private fun showRecitationDialog() {
        OptionsListDialogFragment.getInstance(
            getString(R.string.recitation_setting_dialog_title),
            Constants.Recitation.NAMES_STR_IDS,
            viewModel.uiState.value.recitationIndex,
            requireContext(),
            REQUEST_RECITATION,
            RC_RECITATION_SETTING
        ).show(childFragmentManager, "RecitationDialog")
    }

    private fun showRecitersDialog() {
        val state = viewModel.uiState.value
        QuranRecitersDialogFragment.newInstance(state.recitationIndex, state.reciterId)
            .show(childFragmentManager, "QuranRecitersDialogFragment")
    }

    private fun shareApp() {
        val shareIntent = Intent(Intent.ACTION_SEND)
        shareIntent.type = "text/plain"
        shareIntent.putExtra(
            Intent.EXTRA_TEXT,
            "https://play.google.com/store/apps/details?id=app.quranhub"
        )
        startActivity(Intent.createChooser(shareIntent, getString(R.string.share_app_title)))
    }

    override fun onItemSelected(requestCode: Int, itemIndex: Int) {
        when (requestCode) {
            RC_APP_LANG_SETTING -> viewModel.onAppLanguageSelected(itemIndex)

            RC_TRANS_LANG_SETTING -> viewModel.onTranslationLanguageSelected(itemIndex)

            RC_RECITATION_SETTING -> viewModel.onRecitationSelected(itemIndex)

            else -> Log.e(TAG, "onItemSelected() - unknown requestCode: $requestCode")
        }
    }

    override fun onReciterSelected(recitationId: Int, reciter: ReciterModel) {
        Log.d(TAG, "onReciterSelected: recitationId=" + recitationId + " , reciterId=" + reciter.id)
        viewModel.onReciterSelected(reciter)
    }

    companion object {
        private val TAG = SettingsFragment::class.java.simpleName

        private const val RC_APP_LANG_SETTING = 1
        private const val RC_TRANS_LANG_SETTING = 2
        private const val RC_RECITATION_SETTING = 3
        private const val REQUEST_APP_LANG = "SettingsFragment:app_lang"
        private const val REQUEST_TRANS_LANG = "SettingsFragment:trans_lang"
        private const val REQUEST_RECITATION = "SettingsFragment:recitation"
    }
}
