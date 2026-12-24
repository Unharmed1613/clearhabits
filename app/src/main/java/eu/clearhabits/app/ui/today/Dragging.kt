package eu.clearhabits.app.ui.today

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * The order of the rows from lifting one until the storage has taken it over. The rows themselves
 * keep coming from the storage, so what changes meanwhile shows at once.
 */
class Dragging internal constructor(
    val list: ReorderableLazyListState,
    private val order: DragOrder,
    private val haptics: HapticFeedback,
    private val onDrop: (List<Long>) -> Unit,
) {
    fun arranged(items: List<HabitItem>): List<HabitItem> = order.ids?.let { items.inOrder(it) } ?: items

    fun start() {
        haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        order.lift()
    }

    fun stop() {
        haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
        order.drop()?.let(onDrop)
    }
}

internal class DragOrder {
    /** What storage has at the moment. */
    var stored: List<Long> = emptyList()
        private set

    /** Null while no row has been moved. */
    var ids by mutableStateOf<List<Long>?>(null)
        private set
    private var lifted = false
    private var storedAtDrop: List<Long>? = null

    fun lift() {
        lifted = true
        storedAtDrop = null
    }

    fun move(from: Long, to: Long) {
        val now = arrange(ids ?: stored)
        val (start, end) = now.indexOf(from) to now.indexOf(to)
        if (start >= 0 && end >= 0) ids = now.moved(start, end)
    }

    /** The order to store, or null when nothing was moved. */
    fun drop(): List<Long>? {
        lifted = false
        storedAtDrop = stored
        return ids?.let(::arrange).also { if (it == stored) ids = null }
    }

    /** The own order ends as soon as storage shows another one than when the row was let go. */
    fun onStored(now: List<Long>) {
        stored = now
        if (!lifted && ids != null && now != storedAtDrop) ids = null
    }

    private fun arrange(order: List<Long>) = order.filter { it in stored } + stored.filter { it !in order }
}

@Composable
internal fun rememberDragging(list: LazyListState, items: List<HabitItem>, onDrop: (List<Long>) -> Unit): Dragging {
    val order = remember { DragOrder() }
    val haptics = LocalHapticFeedback.current
    val drop by rememberUpdatedState(onDrop)
    val stored = items.map { it.habit.id }
    LaunchedEffect(stored) { order.onStored(stored) }
    val reorderable = rememberReorderableLazyListState(list) { from, to ->
        val (a, b) = from.key to to.key
        // The header and the way to the archive are no places for a habit.
        if (a is Long && b is Long) {
            order.move(a, b)
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }
    return remember(reorderable, haptics) { Dragging(reorderable, order, haptics) { drop(it) } }
}

/** Habits that [ids] does not name come last. */
private fun List<HabitItem>.inOrder(ids: List<Long>): List<HabitItem> {
    val places = ids.withIndex().associate { (place, id) -> id to place }
    return sortedBy { places[it.habit.id] ?: ids.size }
}

internal fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }
