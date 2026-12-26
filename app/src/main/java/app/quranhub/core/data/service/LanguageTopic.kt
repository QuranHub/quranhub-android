package app.quranhub.core.data.service

import android.content.Context
import app.quranhub.core.data.local.prefs.AppPreferencesManager

/** The topic of everyone who uses the app in the same language, so that a message can be sent in one language. */
fun languageTopic(context: Context) = "language_${AppPreferencesManager.getAppLangSetting(context)}"

/**
 * Moves the device to the topic of the app's language.
 * A request can get lost, or run in a later process, so every topic is saved before it is asked for and stays saved
 * until the device has left it.
 */
suspend fun updateLanguageTopic(
    context: Context,
    subscribe: suspend (String) -> Unit,
    unsubscribe: suspend (String) -> Unit,
) {
    val topic = languageTopic(context)
    val topics = AppPreferencesManager.getMessagesTopics(context)
    if (topics == setOf(topic)) return
    AppPreferencesManager.persistMessagesTopics(context, topics + topic)
    subscribe(topic)
    (topics - topic).forEach { unsubscribe(it) }
    AppPreferencesManager.persistMessagesTopics(context, setOf(topic))
}
