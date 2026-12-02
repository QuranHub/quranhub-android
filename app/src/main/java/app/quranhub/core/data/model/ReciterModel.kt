package app.quranhub.core.data.model

import android.content.Context
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager.getAppLangSetting
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

data class ReciterModel(
    @DocumentId
    var id: String = "",
    var name: Map<String, String>? = null,
    @Exclude
    private var localizedName: String? = null,
    var nationality: Map<String, String>? = null,
    @Exclude
    private var localizedNationality: String? = null,
    @PropertyName("audio_base_url")
    var audioBaseUrl: String = ""
) {

    fun getLocalizedName(context: Context): String {
        if (localizedName != null) return localizedName!!
        return getLocalizedName(getAppLangSetting(context))
    }

    /** Same as [getLocalizedName] for an already-resolved [appLangCode] (no [Context] needed). */
    fun getLocalizedName(appLangCode: String): String {
        if (localizedName != null) return localizedName!!
        return if (name!!.containsKey(appLangCode)) name!![appLangCode]!! else name!![Constants.Language.DEFAULT_APP_LANGUAGE]!!
    }

    fun getLocalizedNationality(context: Context): String {
        if (localizedNationality != null) return localizedNationality!!
        return getLocalizedNationality(getAppLangSetting(context))
    }

    /** Same as [getLocalizedNationality] for an already-resolved [appLangCode] (no [Context] needed). */
    fun getLocalizedNationality(appLangCode: String): String {
        if (localizedNationality != null) return localizedNationality!!
        return if (nationality!!.containsKey(appLangCode)) nationality!![appLangCode]!! else nationality!![Constants.Language.DEFAULT_APP_LANGUAGE]!!
    }
}
