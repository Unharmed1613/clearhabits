package eu.clearhabits.app.ui.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import eu.clearhabits.app.R
import eu.clearhabits.app.ui.HabitBadge
import eu.clearhabits.app.ui.goalText
import eu.clearhabits.app.ui.habitColor
import eu.clearhabits.app.ui.streakText
import eu.clearhabits.app.ui.theme.clearColors
import java.time.DayOfWeek

/** One habit: the row opens it, the circle at its end checks it off or takes that back. */
@Composable
fun HabitRow(
    item: HabitItem,
    weekStart: DayOfWeek,
    showGoal: Boolean,
    onCheck: (Boolean) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val res = LocalResources.current
    val details = listOfNotNull(
        goalText(res, item.goal, weekStart).takeIf { showGoal },
        item.status.week?.let { stringResource(R.string.progress, it.done, it.times) },
        item.streaks.run { streakText(res, current, unit).takeIf { current > 0 } },
    )
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
        shape = RoundedCornerShape(12.dp),
        color = clearColors.raised,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(role = Role.Button, onClick = onOpen)
                    .heightIn(min = 64.dp)
                    .padding(start = 16.dp, top = 10.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HabitBadge(item.habit)
                Column(Modifier.weight(1f)) {
                    Text(item.habit.name, style = MaterialTheme.typography.bodyLarge, color = clearColors.heading)
                    if (details.isNotEmpty()) {
                        Text(
                            text = details.joinToString(" · "),
                            modifier = Modifier.padding(top = 2.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = clearColors.body,
                        )
                    }
                }
            }
            CheckCircle(item, onCheck)
        }
    }
}

/** A checkbox named after its habit, on a target of 64 dp. */
@Composable
private fun CheckCircle(item: HabitItem, onCheck: (Boolean) -> Unit) {
    val checked = item.status.checked
    val color = habitColor(item.habit.colorKey).shade
    val tick = clearColors.onAction
    val state = listOfNotNull(
        stringResource(if (checked) R.string.checked else R.string.not_checked),
        item.status.week?.let { stringResource(R.string.week_progress, it.done, it.times) },
    ).joinToString(", ")
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .toggleable(
                value = checked,
                interactionSource = null,
                indication = ripple(),
                role = Role.Checkbox,
                onValueChange = onCheck,
            )
            .semantics {
                contentDescription = item.habit.name
                stateDescription = state
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(30.dp)) {
            val line = 2.dp.toPx()
            if (checked) {
                drawCircle(color)
                val path = Path().apply {
                    moveTo(size.width * 0.28f, size.height * 0.52f)
                    lineTo(size.width * 0.44f, size.height * 0.68f)
                    lineTo(size.width * 0.73f, size.height * 0.36f)
                }
                val stroke = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(path, tick, style = stroke)
            } else {
                drawCircle(color, radius = (size.minDimension - line) / 2, style = Stroke(line))
            }
        }
    }
}
