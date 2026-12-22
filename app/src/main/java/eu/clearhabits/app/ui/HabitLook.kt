package eu.clearhabits.app.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import eu.clearhabits.app.R
import eu.clearhabits.app.ui.theme.clearColors

/** The colours a habit can have. The keys are stored, so they never change. */
enum class HabitColor(val key: String, val light: Color, val dark: Color, @StringRes val label: Int) {
    BLUE("blue", Color(0xFF2D628C), Color(0xFF8FB9DC), R.string.color_blue),
    TEAL("teal", Color(0xFF0F766E), Color(0xFF5FCFC2), R.string.color_teal),
    GREEN("green", Color(0xFF2E7D32), Color(0xFF86CF8A), R.string.color_green),
    OLIVE("olive", Color(0xFF6B6F00), Color(0xFFCDD06A), R.string.color_olive),
    ORANGE("orange", Color(0xFFB45309), Color(0xFFF5B26B), R.string.color_orange),
    RED("red", Color(0xFFB3261E), Color(0xFFF2A09A), R.string.color_red),
    PINK("pink", Color(0xFFA8326E), Color(0xFFF09CC4), R.string.color_pink),
    VIOLET("violet", Color(0xFF6A45A8), Color(0xFFC0A6F0), R.string.color_violet),
    ;

    /** The shade for the theme that is showing. */
    val shade: Color
        @Composable @ReadOnlyComposable get() = if (clearColors.isDark) dark else light
}

/** The symbols a habit can have. The keys are stored, so they never change. */
enum class HabitSymbol(val key: String, @DrawableRes val icon: Int, @StringRes val label: Int) {
    CHECK("check", R.drawable.ic_habit_check, R.string.symbol_check),
    WATER("water", R.drawable.ic_habit_water, R.string.symbol_water),
    RUN("run", R.drawable.ic_habit_run, R.string.symbol_run),
    WALK("walk", R.drawable.ic_habit_walk, R.string.symbol_walk),
    BIKE("bike", R.drawable.ic_habit_bike, R.string.symbol_bike),
    STRENGTH("strength", R.drawable.ic_habit_strength, R.string.symbol_strength),
    STRETCH("stretch", R.drawable.ic_habit_stretch, R.string.symbol_stretch),
    MEDITATE("meditate", R.drawable.ic_habit_meditate, R.string.symbol_meditate),
    SLEEP("sleep", R.drawable.ic_habit_sleep, R.string.symbol_sleep),
    WAKE("wake", R.drawable.ic_habit_wake, R.string.symbol_wake),
    READ("read", R.drawable.ic_habit_read, R.string.symbol_read),
    WRITE("write", R.drawable.ic_habit_write, R.string.symbol_write),
    LEARN("learn", R.drawable.ic_habit_learn, R.string.symbol_learn),
    MUSIC("music", R.drawable.ic_habit_music, R.string.symbol_music),
    FOOD("food", R.drawable.ic_habit_food, R.string.symbol_food),
    MEDICINE("medicine", R.drawable.ic_habit_medicine, R.string.symbol_medicine),
    TEETH("teeth", R.drawable.ic_habit_teeth, R.string.symbol_teeth),
    CLEAN("clean", R.drawable.ic_habit_clean, R.string.symbol_clean),
    PLANT("plant", R.drawable.ic_habit_plant, R.string.symbol_plant),
    HEART("heart", R.drawable.ic_habit_heart, R.string.symbol_heart),
}

/** A key from a later version of the app gives blue. */
fun habitColor(key: String): HabitColor = HabitColor.entries.firstOrNull { it.key == key } ?: HabitColor.BLUE

/** A key from a later version of the app gives the check mark. */
fun habitSymbol(key: String): HabitSymbol = HabitSymbol.entries.firstOrNull { it.key == key } ?: HabitSymbol.CHECK
