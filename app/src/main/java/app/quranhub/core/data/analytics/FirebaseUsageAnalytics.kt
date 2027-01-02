package app.quranhub.core.data.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

class FirebaseUsageAnalytics(context: Context) : Analytics {

    private val firebase = FirebaseAnalytics.getInstance(context)

    override fun setEnabled(enabled: Boolean) = firebase.setAnalyticsCollectionEnabled(enabled)

    override fun setUserProperty(property: UserProperty, value: String) = firebase.setUserProperty(property.key, value)

    override fun log(event: AnalyticsEvent) =
        firebase.logEvent(event.name, Bundle().apply { event.params.forEach(::putString) })
}
