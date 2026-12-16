package app.quranhub.feature.main

import androidx.annotation.StringRes
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.quranhub.testutil.AppRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.string

class DrawerRobot(private val rule: AppRule) {

    fun open(@StringRes item: Int) {
        val node = rule.onNode(hasText(rule.string(item)) and hasClickAction()).performScrollTo()
        rule.waitUntil(TIMEOUT_MS) { node.isDisplayed() }
        node.performClick()
    }
}
