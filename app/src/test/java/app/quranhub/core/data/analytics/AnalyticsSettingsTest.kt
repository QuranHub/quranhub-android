package app.quranhub.core.data.analytics

import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.testutil.FakeAnalytics
import app.quranhub.testutil.InMemoryPreferencesApplication
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.ref.WeakReference
import java.util.Locale

class AnalyticsSettingsTest {

    private lateinit var originalLocale: Locale

    private val context = InMemoryPreferencesApplication()
    private val analytics = FakeAnalytics(collecting = false)

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.ENGLISH)
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    private fun follow(allowed: Boolean = true) = AnalyticsSettings(context, analytics, allowed).follow()

    private fun finishOnboarding() = AppPreferencesManager.markFirstTimeWizardDone(context)

    private fun shareUsage(share: Boolean) = AppPreferencesManager.persistShareUsageStatisticsSetting(context, share)

    private fun collectGarbage() {
        val garbage = WeakReference(Any())
        while (garbage.get() != null) System.gc()
    }

    // region the switch

    @Test
    fun `analytics is on by default`() {
        follow()

        assertTrue(analytics.collecting)
    }

    @Test
    fun `analytics stays off for a user who turned it off`() {
        analytics.collecting = true
        shareUsage(false)

        follow()

        assertFalse(analytics.collecting)
    }

    @Test
    fun `turning the switch off stops analytics at once`() {
        follow()

        shareUsage(false)

        assertFalse(analytics.collecting)
    }

    @Test
    fun `the switch still works after a garbage collection`() {
        follow()
        collectGarbage()

        shareUsage(false)

        assertFalse(analytics.collecting)
    }

    @Test
    fun `turning the switch on again starts analytics at once`() {
        shareUsage(false)
        follow()

        shareUsage(true)

        assertTrue(analytics.collecting)
    }

    @Test
    fun `a build that may not collect stays off whatever the user chose`() {
        follow(allowed = false)

        shareUsage(true)

        assertFalse(analytics.collecting)
    }

    // endregion

    // region user properties

    @Test
    fun `the settings of an existing user are sent at the start`() {
        finishOnboarding()
        AppPreferencesManager.persistRecitationSetting(context, Constants.Recitation.WARSH_ID)
        AppPreferencesManager.persistAppLangSetting(context, "fr")
        AppPreferencesManager.persistQuranTranslationLanguage(context, "ar")

        follow()

        assertEquals(
            mapOf(
                UserProperty.Recitation to "warsh",
                UserProperty.AppLanguage to "fr",
                UserProperty.TranslationLanguage to "ar",
            ),
            analytics.userProperties,
        )
    }

    @Test
    fun `nothing is sent before onboarding is done`() {
        follow()

        AppPreferencesManager.persistRecitationSetting(context, Constants.Recitation.WARSH_ID)

        assertEquals(emptyMap<UserProperty, String>(), analytics.userProperties)
    }

    @Test
    fun `finishing onboarding sends what was chosen in it`() {
        follow()
        AppPreferencesManager.persistRecitationSetting(context, Constants.Recitation.WARSH_ID)

        finishOnboarding()

        assertEquals("warsh", analytics.userProperties[UserProperty.Recitation])
    }

    @Test
    fun `a changed recitation is sent at once`() {
        finishOnboarding()
        follow()

        AppPreferencesManager.persistRecitationSetting(context, Constants.Recitation.WARSH_ID)

        assertEquals("warsh", analytics.userProperties[UserProperty.Recitation])
    }

    @Test
    fun `turning the switch on sends the settings that changed while it was off`() {
        finishOnboarding()
        shareUsage(false)
        follow()
        AppPreferencesManager.persistRecitationSetting(context, Constants.Recitation.WARSH_ID)

        shareUsage(true)

        assertEquals("warsh", analytics.userProperties[UserProperty.Recitation])
    }

    @Test
    fun `turning a page sends nothing again`() {
        finishOnboarding()
        follow()
        val writes = analytics.userPropertyWrites

        AppPreferencesManager.persistLastReadPage(context, 12)

        assertEquals(writes, analytics.userPropertyWrites)
    }

    // endregion
}
