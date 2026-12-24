package eu.clearhabits.app.core

import org.junit.Assert.assertEquals
import org.junit.Test

class OrderTest {
    @Test
    fun allInANewOrder() = assertEquals(listOf(3L, 1L, 2L), reordered(listOf(1, 2, 3), listOf(3, 1, 2)))

    @Test
    fun oneThatWasNotShownKeepsItsPlace() =
        assertEquals(listOf(4L, 2L, 1L, 3L), reordered(listOf(1, 2, 3, 4), listOf(4, 1, 3)))

    @Test
    fun oneThatCameMeanwhileStaysLast() = assertEquals(listOf(2L, 1L, 3L), reordered(listOf(1, 2, 3), listOf(2, 1)))

    @Test
    fun oneThatWentMeanwhileIsLeftOut() = assertEquals(listOf(3L, 1L), reordered(listOf(1, 3), listOf(3, 2, 1)))
}
