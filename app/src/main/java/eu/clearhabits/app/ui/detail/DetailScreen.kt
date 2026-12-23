package eu.clearhabits.app.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearhabits.app.R
import eu.clearhabits.app.ui.HabitBadge
import eu.clearhabits.app.ui.IconAction
import eu.clearhabits.app.ui.Question
import eu.clearhabits.app.ui.Subscreen
import eu.clearhabits.app.ui.dateText
import eu.clearhabits.app.ui.goalText
import eu.clearhabits.app.ui.longestText
import eu.clearhabits.app.ui.streakLength
import eu.clearhabits.app.ui.theme.clearColors
import eu.clearhabits.app.ui.timeText
import java.time.LocalDate

@Composable
fun DetailScreen(viewModel: DetailViewModel, onBack: () -> Unit, onEdit: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var asking by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose {}
    }
    LaunchedEffect(state) { if (state == DetailState.Gone) onBack() }

    val shown = state as? DetailState.Shown
    Subscreen(
        title = "",
        onBack = onBack,
        actions = {
            if (shown != null) {
                val archived = shown.habit.archivedOn != null
                if (!archived) IconAction(R.drawable.ic_edit, stringResource(R.string.edit), onClick = onEdit)
                MoreMenu(onArchive = if (archived) null else viewModel::archive, onDelete = { asking = true })
            }
        },
    ) { padding ->
        if (shown != null) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(padding)
                    .padding(bottom = 24.dp),
            ) { Details(shown, viewModel) }
        }
    }
    if (asking && shown != null) {
        Question(
            title = stringResource(R.string.delete_question, shown.habit.name),
            text = stringResource(R.string.delete_explanation),
            confirm = stringResource(R.string.delete),
            onConfirm = {
                asking = false
                viewModel.delete()
            },
            onCancel = { asking = false },
        )
    }
}

@Composable
private fun MoreMenu(onArchive: (() -> Unit)?, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconAction(R.drawable.ic_more, stringResource(R.string.more_options)) { open = true }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            if (onArchive != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.archive_verb)) },
                    onClick = {
                        open = false
                        onArchive()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete), color = clearColors.error) },
                onClick = {
                    open = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun Details(state: DetailState.Shown, viewModel: DetailViewModel) {
    val res = LocalResources.current
    val context = LocalContext.current
    val sides = Modifier.padding(horizontal = 20.dp)
    Row(
        modifier = sides,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HabitBadge(state.habit, size = 40.dp)
        Text(
            text = state.habit.name,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = clearColors.heading,
        )
    }
    state.habit.archivedOn?.let { ArchivedNote(it, viewModel::restore) }
    Row(
        modifier = sides.padding(top = 24.dp).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val card = Modifier.weight(1f).fillMaxHeight()
        Value(R.string.current_streak, state.streaks.run { streakLength(res, current, unit) }, card)
        Value(R.string.longest_streak, longestText(res, state.streaks), card)
    }
    // Narrower sides, so that a day is 48 dp wide on a screen of 360 dp.
    MonthCalendar(state, viewModel::showMonth, viewModel::setChecked, Modifier.padding(horizontal = 12.dp).padding(top = 16.dp))
    Column(sides) {
        Fact(R.string.goal, goalText(res, state.goal, state.weekStart))
        val reminder = state.habit.reminderTime
        Fact(R.string.reminder, reminder?.let { timeText(context, it) } ?: stringResource(R.string.off))
    }
}

@Composable
private fun ArchivedNote(day: LocalDate, onRestore: () -> Unit) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)) {
        Text(
            text = stringResource(R.string.archived_on, dateText(LocalResources.current, day)),
            style = MaterialTheme.typography.bodyLarge,
            color = clearColors.body,
        )
        OutlinedButton(onClick = onRestore, modifier = Modifier.padding(top = 4.dp)) {
            Text(stringResource(R.string.restore), color = clearColors.mark)
        }
    }
}

@Composable
private fun Value(label: Int, value: String, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(12.dp), color = clearColors.raised) {
        Column(Modifier.padding(16.dp).semantics(mergeDescendants = true) {}) {
            Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, color = clearColors.body)
            Text(
                text = value,
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.titleLarge,
                color = clearColors.heading,
            )
        }
    }
}

@Composable
private fun Fact(label: Int, value: String) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp).semantics(mergeDescendants = true) {}) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, color = clearColors.mark)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = clearColors.heading)
    }
}
