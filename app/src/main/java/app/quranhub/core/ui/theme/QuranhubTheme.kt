package app.quranhub.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.quranhub.R

object QuranhubColors {
    val Primary = Color(0xFF283E4A)
    val PrimaryLight = Color(0xFF526976)
    val PrimaryDark = Color(0xFF001822)
    val Accent = Color(0xFF328CAE)
    val LightGrey = Color(0xFFF0F0F0)
    val DarkGrey = Color(0xDAA5A5A5)
    val BarButton = Color(0xFF757575)
    val DisabledBarButton = Color(0xFFDBD8D8)
    val BarShadow = Color(0x40828282)
    val DividerShadow = Color(0x40333333)
    val PageNumber = Color(0xFF212121)
    val Red = Color(0xFFDD1452)
    val SearchFieldGrey = Color(0xFFE0E0E0)
}

private val MainFont = FontFamily(Font(R.font.droid_arabic_kufi))

private val QuranhubColorScheme = lightColorScheme(
    primary = QuranhubColors.Primary,
    onPrimary = Color.White,
    primaryContainer = QuranhubColors.Primary,
    onPrimaryContainer = Color.White,
    secondary = QuranhubColors.Accent,
    onSecondary = Color.White,
    background = Color.White,
    surface = Color.White,
    onSurface = Color.Black,
)

// TextView metrics: font padding on, no fixed line height, no letter spacing.
private fun TextStyle.withMainFont() = copy(
    fontFamily = MainFont,
    lineHeight = TextUnit.Unspecified,
    letterSpacing = 0.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = true),
)

private val QuranhubTypography = Typography().run {
    copy(
        displayLarge = displayLarge.withMainFont(),
        displayMedium = displayMedium.withMainFont(),
        displaySmall = displaySmall.withMainFont(),
        headlineLarge = headlineLarge.withMainFont(),
        headlineMedium = headlineMedium.withMainFont(),
        headlineSmall = headlineSmall.withMainFont(),
        titleLarge = titleLarge.withMainFont(),
        titleMedium = titleMedium.withMainFont(),
        titleSmall = titleSmall.withMainFont(),
        bodyLarge = bodyLarge.withMainFont(),
        bodyMedium = bodyMedium.withMainFont(),
        bodySmall = bodySmall.withMainFont(),
        labelLarge = labelLarge.withMainFont(),
        labelMedium = labelMedium.withMainFont(),
        labelSmall = labelSmall.withMainFont(),
    )
}

/** Mirrors `AppTheme` (Material3 light, `main_font`). Light only. */
@Composable
fun QuranhubTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = QuranhubColorScheme,
        typography = QuranhubTypography,
        content = content,
    )
}
