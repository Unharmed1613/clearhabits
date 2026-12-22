package eu.clearhabits.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearhabits.app.R
import eu.clearhabits.app.ui.ClockDialog
import eu.clearhabits.app.ui.NotificationsOffHint
import eu.clearhabits.app.ui.Subscreen
import eu.clearhabits.app.ui.SwitchRow
import eu.clearhabits.app.ui.TimeRow
import eu.clearhabits.app.ui.rememberNotificationQuestion
import eu.clearhabits.app.ui.theme.clearColors
import eu.clearhabits.app.ui.timeText

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit, onInfo: () -> Unit) {
    val evening by viewModel.evening.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose {}
    }
    Subscreen(stringResource(R.string.settings), onBack) { padding ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)) {
            evening?.let { EveningFields(it, viewModel) }
            LinkRow(stringResource(R.string.info), onClick = onInfo)
        }
    }
}

@Composable
private fun EveningFields(evening: EveningNotice, viewModel: SettingsViewModel) {
    val askForNotifications = rememberNotificationQuestion(onAnswered = viewModel::onResume)
    var picking by rememberSaveable { mutableStateOf(false) }
    SwitchRow(
        label = stringResource(R.string.evening_notice),
        checked = evening.on,
        hint = stringResource(R.string.evening_notice_hint),
    ) { on ->
        viewModel.setEveningNotice(on)
        if (on) askForNotifications()
    }
    TimeRow(timeText(LocalContext.current, evening.time)) { picking = true }
    if (evening.on && viewModel.notificationsOff) {
        NotificationsOffHint(Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
    }
    if (picking) {
        ClockDialog(
            title = R.string.evening_time,
            start = evening.time,
            onConfirm = viewModel::setEveningTime,
            onClose = { picking = false },
        )
    }
}

/** One line to tap, which leads somewhere else. */
@Composable
internal fun LinkRow(title: String, value: String? = null, onClick: () -> Unit) {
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
