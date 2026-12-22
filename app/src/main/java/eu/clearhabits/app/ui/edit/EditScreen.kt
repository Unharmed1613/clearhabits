package eu.clearhabits.app.ui.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import eu.clearhabits.app.R
import eu.clearhabits.app.ui.ClockDialog
import eu.clearhabits.app.ui.HabitColor
import eu.clearhabits.app.ui.HabitSymbol
import eu.clearhabits.app.ui.NotificationsOffHint
import eu.clearhabits.app.ui.Question
import eu.clearhabits.app.ui.SectionHeading
import eu.clearhabits.app.ui.Subscreen
import eu.clearhabits.app.ui.habitColor
import eu.clearhabits.app.ui.habitSymbol
import eu.clearhabits.app.ui.locale
import eu.clearhabits.app.ui.rememberNotificationQuestion
import eu.clearhabits.app.ui.theme.clearColors
import eu.clearhabits.app.ui.timeText
import eu.clearhabits.app.ui.weekFrom
import java.time.DayOfWeek
import java.time.format.TextStyle

/** [onClose] leaves the form, saved or not. */
@Composable
fun EditScreen(viewModel: EditViewModel, weekStart: DayOfWeek, onClose: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val leave = { if (viewModel.hasChanges) asking = true else onClose() }
    BackHandler(enabled = viewModel.hasChanges) { asking = true }
    LaunchedEffect(viewModel.finished) { if (viewModel.finished) onClose() }
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose {}
    }

    Subscreen(
        title = stringResource(if (viewModel.isNew) R.string.new_habit else R.string.edit_habit),
        onBack = leave,
        actions = {
            TextButton(onClick = viewModel::save, enabled = !viewModel.loading && viewModel.draft.canSave) {
                Text(stringResource(R.string.save))
            }
        },
    ) { padding ->
        if (!viewModel.loading) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(padding)
                    .padding(bottom = 24.dp),
            ) {
                NameField(viewModel)
                GoalFields(viewModel, weekStart)
                ReminderFields(viewModel)
                ColorChoice(viewModel)
                SymbolChoice(viewModel)
            }
        }
    }
    if (asking) {
        Question(
            title = stringResource(R.string.discard_question),
            confirm = stringResource(R.string.discard),
            cancel = stringResource(R.string.keep_editing),
            onConfirm = {
                asking = false
                onClose()
            },
            onCancel = { asking = false },
        )
    }
}

@Composable
private fun NameField(viewModel: EditViewModel) {
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    // Once, not again after a rotation.
    var focused by rememberSaveable { mutableStateOf(!viewModel.isNew) }
    LaunchedEffect(Unit) {
        if (!focused) {
            focus.requestFocus()
            focused = true
        }
    }
    OutlinedTextField(
        value = viewModel.draft.name,
        onValueChange = { viewModel.edit { copy(name = shortened(it)) } },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).focusRequester(focus),
        label = { Text(stringResource(R.string.name)) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        singleLine = true,
    )
}

@Composable
private fun GoalFields(viewModel: EditViewModel, weekStart: DayOfWeek) {
    val draft = viewModel.draft
    SectionHeading(stringResource(R.string.goal))
    Choices(Modifier.selectableGroup()) {
        val labels = mapOf(
            GoalChoice.DAILY to R.string.daily,
            GoalChoice.WEEKDAYS to R.string.choice_weekdays,
            GoalChoice.WEEKLY to R.string.choice_weekly,
        )
        for ((choice, label) in labels) {
            FilterChip(
                selected = draft.choice == choice,
                onClick = { viewModel.edit { copy(choice = choice) } },
                label = { Text(stringResource(label)) },
            )
        }
    }
    when (draft.choice) {
        GoalChoice.DAILY -> {}
        GoalChoice.WEEKDAYS -> Weekdays(draft.weekdays, weekStart) { viewModel.edit { copy(weekdays = it) } }
        GoalChoice.WEEKLY -> Times(draft.times) { viewModel.edit { copy(times = it) } }
    }
    if (viewModel.goalChanged) {
        val text = listOfNotNull(
            stringResource(R.string.goal_from_today),
            stringResource(R.string.new_streak).takeIf { viewModel.startsNewStreak },
        ).joinToString(" ")
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = clearColors.body,
        )
    }
}

@Composable
private fun Weekdays(chosen: Set<DayOfWeek>, weekStart: DayOfWeek, onChange: (Set<DayOfWeek>) -> Unit) {
    val locale = LocalResources.current.locale
    Choices {
        for (day in weekFrom(weekStart)) {
            val fullName = day.getDisplayName(TextStyle.FULL_STANDALONE, locale)
            FilterChip(
                selected = day in chosen,
                onClick = { onChange(if (day in chosen) chosen - day else chosen + day) },
                label = {
                    Text(
                        text = day.getDisplayName(TextStyle.SHORT_STANDALONE, locale),
                        modifier = Modifier.clearAndSetSemantics { contentDescription = fullName },
                    )
                },
            )
        }
    }
}

@Composable
private fun Times(times: Int, onChange: (Int) -> Unit) {
    Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        StepButton(R.drawable.ic_remove, R.string.fewer_times, enabled = times > 1) { onChange(times - 1) }
        Text(
            text = pluralStringResource(R.plurals.times_a_week, times, times),
            modifier = Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyLarge,
            color = clearColors.heading,
        )
        StepButton(R.drawable.ic_add, R.string.more_times, enabled = times < 6) { onChange(times + 1) }
    }
}

@Composable
private fun StepButton(icon: Int, label: Int, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) { Icon(painterResource(icon), stringResource(label)) }
}

@Composable
private fun ReminderFields(viewModel: EditViewModel) {
    val draft = viewModel.draft
    val context = LocalContext.current
    val askForNotifications = rememberNotificationQuestion(onAnswered = viewModel::onResume)
    var picking by rememberSaveable { mutableStateOf(false) }
    SwitchRow(stringResource(R.string.reminder), draft.reminderOn) { on ->
        viewModel.edit { copy(reminderOn = on) }
        if (on) askForNotifications()
    }
    if (draft.reminderOn) {
        TimeRow(timeText(context, draft.reminderTime)) { picking = true }
        if (viewModel.notificationsOff) NotificationsOffHint(Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
    }
    if (picking) {
        ClockDialog(
            title = R.string.reminder_time,
            start = draft.reminderTime,
            onConfirm = { viewModel.edit { copy(reminderTime = it) } },
            onClose = { picking = false },
        )
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, hint: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = clearColors.heading)
            hint?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = clearColors.body) }
        }
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
fun TimeRow(time: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.time),
            Modifier.weight(1f).padding(end = 16.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = clearColors.heading,
        )
        Text(time, style = MaterialTheme.typography.titleMedium, color = clearColors.mark)
    }
}

@Composable
private fun ColorChoice(viewModel: EditViewModel) {
    val chosen = habitColor(viewModel.draft.colorKey)
    SectionHeading(stringResource(R.string.color))
    Choices(Modifier.selectableGroup()) {
        for (color in HabitColor.entries) {
            Swatch(stringResource(color.label), color == chosen, { viewModel.edit { copy(colorKey = color.key) } }) {
                Box(Modifier.size(32.dp).background(color.shade, CircleShape), Alignment.Center) {
                    if (color == chosen) {
                        Icon(painterResource(R.drawable.ic_habit_check), null, Modifier.size(24.dp), clearColors.onAction)
                    }
                }
            }
        }
    }
}

@Composable
private fun SymbolChoice(viewModel: EditViewModel) {
    val chosen = habitSymbol(viewModel.draft.symbolKey)
    val color = habitColor(viewModel.draft.colorKey).shade
    SectionHeading(stringResource(R.string.symbol))
    Choices(Modifier.selectableGroup()) {
        for (symbol in HabitSymbol.entries) {
            Swatch(stringResource(symbol.label), symbol == chosen, { viewModel.edit { copy(symbolKey = symbol.key) } }) {
                Icon(painterResource(symbol.icon), null, Modifier.size(28.dp), if (symbol == chosen) color else clearColors.body)
            }
        }
    }
}

/** One of several to pick from; the picked one has a frame. */
@Composable
private fun Swatch(label: String, selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(if (selected) clearColors.raised else Color.Transparent)
            .then(if (selected) Modifier.border(2.dp, clearColors.mark, shape) else Modifier)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun Choices(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}
