package app.quranhub.testutil

import app.quranhub.core.data.analytics.Analytics
import app.quranhub.core.data.analytics.AnalyticsEvent
import app.quranhub.core.data.analytics.AnalyticsEvent.ScreenView
import app.quranhub.core.data.analytics.Screen
import app.quranhub.core.data.analytics.UserProperty

/** Like Firebase, it drops what it is told while it isn't [collecting]. */
class FakeAnalytics(var collecting: Boolean = true) : Analytics {

    val events = mutableListOf<AnalyticsEvent>()
    val userProperties = mutableMapOf<UserProperty, String>()

    /** How often a user property was set. */
    var userPropertyWrites = 0
        private set

    val screens: List<Screen> get() = events.filterIsInstance<ScreenView>().map { it.screen }

    override fun setEnabled(enabled: Boolean) {
        collecting = enabled
    }

    override fun setUserProperty(property: UserProperty, value: String) {
        if (!collecting) return
        userPropertyWrites++
        userProperties[property] = value
    }

    override fun log(event: AnalyticsEvent) {
        if (collecting) events += event
    }
}
