package app.quranhub.core.data.analytics

/** Collects usage statistics while the user shares them. */
interface Analytics {
    fun setEnabled(enabled: Boolean)

    fun setUserProperty(property: UserProperty, value: String)

    fun log(event: AnalyticsEvent)
}

/** A setting that every report can be split by. Google Analytics knows it by its [key]. */
enum class UserProperty(val key: String) {
    Recitation("recitation"),
    AppLanguage("app_language"),
    TranslationLanguage("translation_language"),
}

/**
 * Something the user did. It must never carry what they read, search or write, not even a page or
 * aya number: that reveals religious practice.
 */
sealed class AnalyticsEvent(val name: String, val params: Map<String, String>) {
    data class ScreenView(val screen: Screen) : AnalyticsEvent("screen_view", mapOf("screen_name" to screen.key))
}

/** A screen as reports name it: renaming a [key] splits its history in two. */
enum class Screen(val key: String) {
    Reader("reader"),
    Index("index"),
    Topics("topics"),
    TopicAyas("topic_ayas"),
    Library("library"),
    Bookmarks("bookmarks"),
    Notes("notes"),
    Search("search"),
    Tafsir("tafsir"),
    Settings("settings"),
    Downloads("downloads"),
    Onboarding("onboarding"),
}
