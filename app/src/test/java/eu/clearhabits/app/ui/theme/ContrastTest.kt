package eu.clearhabits.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import eu.clearhabits.app.ui.HabitColor
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG contrast: 4.5 for text, 3 for symbols and frames. */
class ContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun check(what: String, front: Color, ground: Color, least: Float) {
        val found = contrast(front, ground)
        assertTrue("$what has $found, needs $least", found >= least)
    }

    @Test
    fun textIsReadableOnEveryGround() {
        for (c in listOf(LightColors, DarkColors)) {
            val grounds = mapOf("page" to c.page, "card" to c.card, "raised" to c.raised, "soft" to c.soft)
            for ((name, ground) in grounds) {
                check("heading on $name, dark ${c.isDark}", c.heading, ground, 4.5f)
                check("body on $name, dark ${c.isDark}", c.body, ground, 4.5f)
                check("mark on $name, dark ${c.isDark}", c.mark, ground, 4.5f)
            }
            check("error on page, dark ${c.isDark}", c.error, c.page, 4.5f)
            check("onAction, dark ${c.isDark}", c.onAction, c.action, 4.5f)
            check("heading on tint, dark ${c.isDark}", c.heading, c.tint, 4.5f)
            check("line on page, dark ${c.isDark}", c.line, c.page, 3f)
            check("line on the widget, dark ${c.isDark}", c.line, c.raised, 3f)
        }
    }

    @Test
    fun habitColoursStandOutFromEveryGroundTheyAreOn() {
        for (c in listOf(LightColors, DarkColors)) for (habit in HabitColor.entries) {
            val shade = if (c.isDark) habit.dark else habit.light
            // Rows, pages, and the rows of the widget.
            for (ground in listOf(c.page, c.card, c.soft)) check("${habit.key}, dark ${c.isDark}", shade, ground, 3f)
            check("tick on ${habit.key}, dark ${c.isDark}", c.onAction, shade, 3f)
        }
    }
}
