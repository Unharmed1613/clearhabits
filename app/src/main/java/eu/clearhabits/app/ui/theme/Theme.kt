package eu.clearhabits.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The app's colour roles, for what the Material roles of ClearScheme.kt have no name for. The values are
 * those of the template 01 Vorlagen/clear-design/app-farben.
 */
@Immutable
data class ClearColors(
    /** Screen background. */
    val page: Color,
    /** Rows and cards on the page. */
    val card: Color,
    /** What stands out from the page or a card, and the widget's ground. */
    val raised: Color,
    /** Quiet areas: hints, the widget's rows. */
    val soft: Color,
    /** Selected chips. */
    val tint: Color,
    /** Buttons. */
    val action: Color,
    /** On buttons, and the tick on a habit's colour. */
    val onAction: Color,
    /** Titles. */
    val heading: Color,
    /** Additions. */
    val body: Color,
    /** Links, focus. */
    val mark: Color,
    /** Frames of fields. */
    val line: Color,
    /** Errors, deleting. */
    val error: Color,
    val isDark: Boolean,
)

internal val LightColors = ClearColors(
    page = Color(0xFFF7F9FB),
    card = Color(0xFFEEF2F5),
    raised = Color(0xFFFFFFFF),
    soft = Color(0xFFE0E7EC),
    tint = Color(0xFFC3D8E9),
    action = Color(0xFF0F304A),
    onAction = Color(0xFFFFFFFF),
    heading = Color(0xFF16222C),
    body = Color(0xFF47545E),
    mark = Color(0xFF2D628C),
    line = Color(0xFF6C7A85),
    error = Color(0xFFA4161A),
    isDark = false,
)

internal val DarkColors = ClearColors(
    page = Color(0xFF0D1216),
    card = Color(0xFF151B20),
    raised = Color(0xFF1D252B),
    soft = Color(0xFF283239),
    tint = Color(0xFF23445D),
    action = Color(0xFFB6CFE3),
    onAction = Color(0xFF00070D),
    heading = Color(0xFFEEF2F5),
    body = Color(0xFFC5CDD3),
    mark = Color(0xFF8FB9DC),
    line = Color(0xFF7F8D97),
    error = Color(0xFFFFB4AB),
    isDark = true,
)

val LocalClearColors: ProvidableCompositionLocal<ClearColors> = staticCompositionLocalOf { LightColors }

val clearColors: ClearColors
    @Composable @ReadOnlyComposable get() = LocalClearColors.current

@Composable
fun ClearHabitsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalClearColors provides if (darkTheme) DarkColors else LightColors) {
        MaterialTheme(colorScheme = if (darkTheme) ClearDark else ClearLight, content = content)
    }
}
