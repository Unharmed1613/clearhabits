package eu.clearhabits.app.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import eu.clearhabits.app.R
import eu.clearhabits.app.ui.ChoiceChip
import eu.clearhabits.app.ui.IconAction
import eu.clearhabits.app.ui.LinkRow
import eu.clearhabits.app.ui.ReminderHint
import eu.clearhabits.app.ui.SectionHeading
import eu.clearhabits.app.ui.UndoBar
import eu.clearhabits.app.ui.dayText
import eu.clearhabits.app.ui.theme.clearColors
import sh.calvin.reorderable.ReorderableItem

@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onArchive: () -> Unit,
    onSettings: () -> Unit,
    onInfo: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.keepCurrent() }
    }
    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAdd,
                containerColor = clearColors.action,
                contentColor = clearColors.onAction,
            ) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_habit))
            }
        },
        snackbarHost = { UndoBar() },
        containerColor = clearColors.page,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        HabitList(state, viewModel, padding, onOpen, onArchive, onSettings, onInfo)
    }
}

/**
 * Takes the state as a value: read inside the list's content, a change would lay the rows out
 * before [KeepPlace] gets its turn.
 */
@Composable
private fun HabitList(
    state: TodayState,
    viewModel: TodayViewModel,
    padding: PaddingValues,
    onOpen: (Long) -> Unit,
    onArchive: () -> Unit,
    onSettings: () -> Unit,
    onInfo: () -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val list = rememberLazyListState()
    KeepPlace(list, state)
    val dragging = rememberDragging(list, state.all, viewModel::reorder)
    LazyColumn(
        // Not as content padding: the rows would scroll through the clock of the status bar.
        modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        state = list,
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction),
            end = padding.calculateEndPadding(direction),
            // So that the last row can be scrolled out from under the button and the undo bar above it.
            bottom = padding.calculateBottomPadding() + 160.dp,
        ),
    ) {
        item(key = "header") { Header(state, viewModel::setFilter, onSettings, onInfo) }
        if (state.problem != null) {
            item(key = "blocked") {
                ReminderHint(state.problem, Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp))
            }
        }
        if (!state.loading) habits(state, viewModel, dragging, onOpen)
        // With every habit archived, the way there is on the first screen already.
        if (state.archivedCount > 0 && (state.filter == TodayFilter.ALL || state.all.isEmpty())) {
            item(key = "archive") {
                val count = pluralStringResource(R.plurals.habits, state.archivedCount, state.archivedCount)
                Box(Modifier.animateItem()) { LinkRow(stringResource(R.string.archive), count, onArchive) }
            }
        }
    }
}

/**
 * A list keeps its place by its first visible row. When that row moves to the other section, the
 * list would go along; this keeps it where it is.
 */
@Composable
private fun KeepPlace(list: LazyListState, state: TodayState) {
    val doneIds = remember(state.done) { state.done.map { it.habit.id }.toSet() }
    val before = remember { mutableStateOf(doneIds) }
    // After composition and before the rows are laid out anew.
    SideEffect {
        val firstId = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == list.firstVisibleItemIndex }?.key
        if (firstId is Long && (firstId in before.value) != (firstId in doneIds)) {
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
        before.value = doneIds
    }
}

private fun LazyListScope.habits(
    state: TodayState,
    viewModel: TodayViewModel,
    dragging: Dragging,
    onOpen: (Long) -> Unit,
) {
    @Composable
    fun Row(item: HabitItem, modifier: Modifier, dragHandle: Modifier, lifted: Boolean, up: (() -> Unit)?, down: (() -> Unit)?) =
        HabitRow(
            item = item,
            weekStart = state.weekStart,
            showAll = state.filter == TodayFilter.ALL,
            onCheck = { viewModel.checkToday(item.habit.id, state.day, it) },
            onCheckDay = { day, checked -> viewModel.setChecked(item.habit.id, day, checked) },
            onOpen = { onOpen(item.habit.id) },
            modifier = modifier,
            dragHandle = dragHandle,
            lifted = lifted,
            onMoveUp = up,
            onMoveDown = down,
        )
    fun rows(list: List<HabitItem>) = items(list, key = { it.habit.id }) { item ->
        Row(item, Modifier.animateItem(), dragHandle = Modifier, lifted = false, up = null, down = null)
    }
    fun rowsToDrag(list: List<HabitItem>) = itemsIndexed(list, key = { _, item -> item.habit.id }) { index, item ->
        ReorderableItem(dragging.list, key = item.habit.id) { lifted ->
            val handle = Modifier.longPressDraggableHandle(onDragStarted = { dragging.start() }, onDragStopped = dragging::stop)
            fun swap(with: Int): (() -> Unit)? =
                if (with in list.indices) ({ viewModel.reorder(list.map { it.habit.id }.moved(index, with)) }) else null
            Row(item, Modifier, handle, lifted, up = swap(index - 1), down = swap(index + 1))
        }
    }
    when {
        state.all.isEmpty() -> message(if (state.archivedCount == 0) R.string.no_habits else R.string.nothing_due)
        state.filter == TodayFilter.ALL -> rowsToDrag(dragging.arranged(state.all))
        else -> {
            if (state.open.isEmpty()) message(if (state.done.isEmpty()) R.string.nothing_due else R.string.all_done)
            rows(state.open)
            if (state.done.isNotEmpty()) {
                item(key = "done") { SectionHeading(stringResource(R.string.done), Modifier.animateItem()) }
                rows(state.done)
            }
        }
    }
}

private fun LazyListScope.message(text: Int) = item(key = "message") {
    Text(
        text = stringResource(text),
        modifier = Modifier.animateItem().padding(horizontal = 20.dp, vertical = 16.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = clearColors.body,
    )
}

@Composable
private fun Header(state: TodayState, onFilter: (TodayFilter) -> Unit, onSettings: () -> Unit, onInfo: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp)) {
        Row {
            Column(Modifier.weight(1f).padding(top = 4.dp)) {
                Text(
                    text = stringResource(R.string.today),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    color = clearColors.heading,
                )
                Text(
                    dayText(LocalResources.current, state.day),
                    style = MaterialTheme.typography.bodyLarge,
                    color = clearColors.body,
                )
            }
            IconAction(R.drawable.ic_settings, stringResource(R.string.settings), onClick = onSettings)
            IconAction(R.drawable.info_page_info, stringResource(R.string.info_page_title), onClick = onInfo)
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChoice(R.string.today, state.filter == TodayFilter.DUE) { onFilter(TodayFilter.DUE) }
            FilterChoice(R.string.filter_all, state.filter == TodayFilter.ALL) { onFilter(TodayFilter.ALL) }
        }
    }
}

@Composable
private fun FilterChoice(label: Int, selected: Boolean, onClick: () -> Unit) {
    ChoiceChip(selected, onClick) { Text(stringResource(label)) }
}
