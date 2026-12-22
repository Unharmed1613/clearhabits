package eu.clearhabits.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HabitLookTest {
    @Test
    fun aKeyGivesItsColorAndSymbol() {
        assertEquals(HabitColor.VIOLET, habitColor("violet"))
        assertEquals(HabitSymbol.TEETH, habitSymbol("teeth"))
    }

    @Test
    fun unknownKeysGiveBlueAndCheck() {
        assertEquals(HabitColor.BLUE, habitColor("gone"))
        assertEquals(HabitSymbol.CHECK, habitSymbol("gone"))
    }

    @Test
    fun keysAreUnique() {
        assertEquals(8, HabitColor.entries.map { it.key }.toSet().size)
        assertEquals(20, HabitSymbol.entries.map { it.key }.toSet().size)
    }
}
