package eu.clearhabits.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.clearhabits.app.R
import eu.clearhabits.app.core.DayCell
import eu.clearhabits.app.core.DayMark
import eu.clearhabits.app.core.Habit
import eu.clearhabits.app.ui.theme.clearColors

/** One day: [label] above its mark; a checkbox when it can be changed. */
@Composable
fun DayCellView(
    habit: Habit,
    cell: DayCell,
    label: String,
    onCheck: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isToday: Boolean = false,
) {
    val res = LocalResources.current
    val checked = cell.mark == DayMark.DONE || cell.mark == DayMark.EXTRA
    val day = listOfNotNull(habit.name, dayText(res, cell.day), stringResource(R.string.is_today).takeIf { isToday })
        .joinToString(", ")
    val state = when (cell.mark) {
        DayMark.DONE -> stringResource(R.string.checked)
        DayMark.EXTRA -> stringResource(R.string.checked_extra)
        DayMark.OPEN -> stringResource(R.string.not_checked)
        DayMark.FREE -> stringResource(R.string.not_due)
        DayMark.OUTSIDE -> null
    }
    val meaning = when {
        cell.canChange ->
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .toggleable(checked, role = Role.Checkbox, onValueChange = onCheck)
                .semantics {
                    contentDescription = day
                    state?.let { stateDescription = it }
                }
        else -> Modifier.clearAndSetSemantics {
            if (state != null) {
                contentDescription = day
                stateDescription = state
            }
        }
    }
    Column(
        modifier = modifier.then(meaning).heightIn(min = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = label,
            // The checkbox says the whole day.
            modifier = Modifier.clearAndSetSemantics {},
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isToday) FontWeight.Bold else null,
            color = if (isToday) clearColors.heading else clearColors.body,
            maxLines = 1,
        )
        MarkSign(cell.mark, habitColor(habit.colorKey).shade, 22.dp)
    }
}

/** The sign for [mark] in the habit's [color]; no two differ by their colour alone. */
@Composable
fun MarkSign(mark: DayMark, color: Color, size: Dp) {
    val tickOnColor = clearColors.onAction
    val quiet = clearColors.body
    Canvas(Modifier.size(size)) {
        val extent = this.size.minDimension
        val line = extent / 15
        when (mark) {
            DayMark.DONE -> drawCircle(color)
            DayMark.EXTRA, DayMark.OPEN -> drawCircle(color, radius = (extent - line) / 2, style = Stroke(line))
            DayMark.FREE -> drawCircle(quiet, radius = extent / 10)
            DayMark.OUTSIDE -> {}
        }
        if (mark == DayMark.DONE || mark == DayMark.EXTRA) {
            val tick = Path().apply {
                moveTo(extent * 0.28f, extent * 0.52f)
                lineTo(extent * 0.44f, extent * 0.68f)
                lineTo(extent * 0.73f, extent * 0.36f)
            }
            val stroke = Stroke(extent / 12, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(tick, if (mark == DayMark.DONE) tickOnColor else color, style = stroke)
        }
    }
}
