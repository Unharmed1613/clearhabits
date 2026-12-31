package eu.clearhabits.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.clearhabits.app.R
import eu.clearhabits.app.core.Habit
import eu.clearhabits.app.reminders.NotificationAccess
import eu.clearhabits.app.reminders.ReminderProblem
import eu.clearhabits.app.ui.theme.clearColors

/** A screen reached from the today screen: a title with a way back, on the page's colour. */
@Composable
fun Subscreen(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            // Opaque, because the content scrolls on behind it.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(clearColors.page)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    )
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconAction(R.drawable.ic_back, stringResource(R.string.back), onClick = onBack)
                Text(
                    text = title,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                        .heightIn(min = 48.dp)
                        .wrapContentHeight()
                        .semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    color = clearColors.heading,
                )
                actions()
            }
        },
        snackbarHost = { UndoBar() },
        containerColor = clearColors.page,
        contentWindowInsets = WindowInsets.safeDrawing,
        content = content,
    )
}

@Composable
fun IconAction(@DrawableRes icon: Int, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        val tint = clearColors.heading.copy(alpha = if (enabled) 1f else 0.38f)
        Icon(painterResource(icon), contentDescription = label, tint = tint)
    }
}

/** A chosen chip carries a check mark, as its fill alone is too faint a sign. */
@Composable
fun ChoiceChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        leadingIcon = if (selected) {
            { Icon(painterResource(R.drawable.ic_habit_check), null, Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            labelColor = clearColors.body,
            selectedContainerColor = clearColors.tint,
            selectedLabelColor = clearColors.heading,
            selectedLeadingIconColor = clearColors.heading,
        ),
    )
}

@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = clearColors.mark,
    )
}

/** The habit's symbol in its colour. Only decoration: the name always stands beside it. */
@Composable
fun HabitBadge(habit: Habit, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    Icon(
        painter = painterResource(habitSymbol(habit.symbolKey).icon),
        contentDescription = null,
        modifier = modifier.size(size),
        tint = habitColor(habit.colorKey).shade,
    )
}

/** One line to tap, which leads somewhere else. */
@Composable
fun LinkRow(title: String, value: String? = null, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .wrapContentHeight(),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = clearColors.heading)
        value?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = clearColors.mark) }
    }
}

/** A switch with its label. */
@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            Modifier.weight(1f).padding(end = 16.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = clearColors.heading,
        )
        Switch(checked, onCheckedChange = null)
    }
}

/** A time to tap, which opens the clock. */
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

/** Says that reminders do not arrive, with the way to change that. */
@Composable
fun ReminderHint(problem: ReminderProblem, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = clearColors.soft) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp)) {
            Text(
                text = stringResource(
                    when (problem) {
                        ReminderProblem.NOTIFICATIONS_OFF -> R.string.notifications_off
                        ReminderProblem.BACKGROUND_BLOCKED -> R.string.background_blocked
                    },
                ),
                modifier = Modifier.padding(end = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = clearColors.body,
            )
            Box(Modifier.align(Alignment.End)) {
                when (problem) {
                    ReminderProblem.NOTIFICATIONS_OFF -> HintButton(R.string.turn_on) { openNotificationSettings(context) }
                    ReminderProblem.BACKGROUND_BLOCKED -> HintButton(R.string.open) { openAppDetails(context) }
                }
            }
        }
    }
}

@Composable
private fun HintButton(label: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(stringResource(label), color = clearColors.mark) }
}

/** Not every device has the page for notifications; that of the app leads there too. */
fun openNotificationSettings(context: Context) =
    openFirst(context, NotificationAccess.settingsIntent(context), appDetails(context))

/** The system's page for the app, which holds the choice about the battery. It needs no permission. */
fun openAppDetails(context: Context) = openFirst(context, appDetails(context))

private fun appDetails(context: Context) = Intent(
    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
    Uri.fromParts("package", context.packageName, null),
)

private fun openFirst(context: Context, vararg intents: Intent) {
    for (intent in intents) {
        try {
            context.startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // The next one, if there is one.
        }
    }
}
