package eu.clearhabits.app.ui.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.clearhabits.app.R
import eu.clearhabits.app.ui.DayCellView
import eu.clearhabits.app.ui.IconAction
import eu.clearhabits.app.ui.locale
import eu.clearhabits.app.ui.monthText
import eu.clearhabits.app.ui.theme.clearColors
import eu.clearhabits.app.ui.weekFrom
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

/** One month of a habit's history, with the ways to the months around it. */
@Composable
fun MonthCalendar(
    state: DetailState.Shown,
    onMonth: (YearMonth) -> Unit,
    onCheck: (LocalDate, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val res = LocalResources.current
    val page = state.page
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction(R.drawable.ic_previous, stringResource(R.string.previous_month), page.hasPrevious) {
                onMonth(page.month.minusMonths(1))
            }
            Text(
                text = monthText(res, page.month),
                modifier = Modifier.weight(1f).semantics {
                    heading()
                    // The arrows change it without moving the focus.
                    liveRegion = LiveRegionMode.Polite
                },
                style = MaterialTheme.typography.titleMedium,
                color = clearColors.heading,
                textAlign = TextAlign.Center,
            )
            IconAction(R.drawable.ic_next, stringResource(R.string.next_month), page.hasNext) {
                onMonth(page.month.plusMonths(1))
            }
        }
        // Every day says its weekday itself.
        Row(Modifier.padding(vertical = 4.dp).clearAndSetSemantics {}) {
            for (day in weekFrom(state.weekStart)) {
                Text(
                    text = day.getDisplayName(TextStyle.SHORT, res.locale),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = clearColors.body,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
        val before = weekFrom(state.weekStart).indexOf(page.month.atDay(1).dayOfWeek)
        for (week in (List(before) { null } + page.days).chunked(7)) {
            Row(Modifier.fillMaxWidth()) {
                for (cell in week) {
                    if (cell == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        DayCellView(
                            habit = state.habit,
                            cell = cell,
                            label = "%d".format(res.locale, cell.day.dayOfMonth),
                            onCheck = { onCheck(cell.day, it) },
                            modifier = Modifier.weight(1f),
                            isToday = cell.day == state.today,
                        )
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
