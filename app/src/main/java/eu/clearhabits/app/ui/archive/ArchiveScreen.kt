package eu.clearhabits.app.ui.archive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearhabits.app.R
import eu.clearhabits.app.ui.HabitBadge
import eu.clearhabits.app.ui.Subscreen
import eu.clearhabits.app.ui.goalText
import eu.clearhabits.app.ui.longestText
import eu.clearhabits.app.ui.periodText
import eu.clearhabits.app.ui.theme.clearColors
import java.time.DayOfWeek

/** The habits that were ended; a tap shows the history of one. */
@Composable
fun ArchiveScreen(viewModel: ArchiveViewModel, weekStart: DayOfWeek, onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    Subscreen(stringResource(R.string.archive), onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            items(items.orEmpty(), key = { it.habit.id }) { item ->
                ArchivedRow(item, weekStart, { onOpen(item.habit.id) }, Modifier.animateItem())
            }
            if (items?.isEmpty() == true) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.archive_empty),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = clearColors.body,
                    )
                }
            }
        }
    }
}

@Composable
private fun ArchivedRow(item: ArchivedItem, weekStart: DayOfWeek, onOpen: () -> Unit, modifier: Modifier) {
    val res = LocalResources.current
    val period = item.habit.archivedOn?.let { periodText(res, item.from, it) }
    val details = listOf(
        listOfNotNull(goalText(res, item.goal, weekStart), period).joinToString(" · "),
        stringResource(R.string.longest_is, longestText(res, item.streaks)),
    )
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
        shape = RoundedCornerShape(12.dp),
        color = clearColors.raised,
    ) {
        Row(
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onOpen)
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HabitBadge(item.habit)
            Column(Modifier.weight(1f)) {
                Text(item.habit.name, style = MaterialTheme.typography.bodyLarge, color = clearColors.heading)
                for (line in details) {
                    Text(
                        text = line,
                        modifier = Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = clearColors.body,
                    )
                }
            }
        }
    }
}
