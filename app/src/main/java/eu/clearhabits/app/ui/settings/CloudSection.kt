package eu.clearhabits.app.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearhabits.app.R
import eu.clearhabits.app.cloud.CloudLink
import eu.clearhabits.app.cloud.CloudMessage
import eu.clearhabits.app.cloud.CloudProblem
import eu.clearhabits.app.cloud.SavedBackup
import eu.clearhabits.app.ui.LinkRow
import eu.clearhabits.app.ui.Question
import eu.clearhabits.app.ui.dayText
import eu.clearhabits.app.ui.theme.clearColors

/** Backups that need no thinking of: Android's own, and the ones at a cloud service. */
@Composable
fun CloudSection(viewModel: CloudViewModel, onBackupRead: (String) -> Unit) {
    val link by viewModel.link.collectAsStateWithLifecycle()
    if (viewModel.services.isNotEmpty() || link != null) {
        val saving by viewModel.isSaving.collectAsStateWithLifecycle()
        SettingsCard(stringResource(R.string.cloud_backup)) {
            when (val current = link) {
                null -> viewModel.services.forEach { service ->
                    CardRow(
                        R.drawable.ic_cloud,
                        stringResource(R.string.cloud_connect, service.title),
                        onClick = { viewModel.connect(service) },
                    )
                    CardDivider()
                }
                else -> Connected(current, saving, viewModel)
            }
            if (viewModel.busy || saving) LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp, 8.dp))
            Text(
                text = stringResource(R.string.cloud_backup_hint),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = clearColors.body,
            )
        }
    }
    SettingsCard(stringResource(R.string.google_backup)) {
        CardSwitch(
            R.drawable.ic_phone,
            stringResource(R.string.automatic_backup),
            stringResource(R.string.google_backup_hint),
            viewModel.googleBackupOn,
            viewModel::switchGoogleBackup,
        )
    }
    viewModel.backups?.let { backups ->
        Choice(backups, onChoose = { viewModel.read(it, onBackupRead) }, onClose = viewModel::closeChoice)
    }
    SignIn(viewModel)
    ShowMessage(viewModel)
}

@Composable
private fun Connected(link: CloudLink, saving: Boolean, viewModel: CloudViewModel) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val name = link.account?.let { "${link.service.title} ($it)" } ?: link.service.title
    val status = if (saving) stringResource(R.string.cloud_saving) else statusOf(link)
    CardRow(R.drawable.ic_cloud, stringResource(R.string.cloud_connected, name), status)
    val signInAgain = link.problem == CloudProblem.SIGN_IN_AGAIN
    val idle = !viewModel.busy && !saving
    Column(Modifier.padding(horizontal = 16.dp)) {
        Button(
            onClick = { if (signInAgain) viewModel.connect(link.service) else viewModel.saveNow() },
            modifier = Modifier.fillMaxWidth(),
            enabled = idle,
        ) { Text(stringResource(if (signInAgain) R.string.cloud_sign_in_again else R.string.cloud_save_now)) }
        // Side by side; one below the other when the words are too long for that.
        FlowRow(
            modifier = Modifier.padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!signInAgain) SideButton(R.string.cloud_restore, idle, viewModel::chooseBackup)
            SideButton(R.string.cloud_disconnect, idle) { asking = true }
        }
    }
    if (asking) {
        Question(
            title = stringResource(R.string.cloud_disconnect_question, link.service.title),
            text = stringResource(R.string.cloud_disconnect_explanation),
            confirm = stringResource(R.string.cloud_disconnect),
            onConfirm = {
                asking = false
                viewModel.disconnect()
            },
            onCancel = { asking = false },
            // Nothing is lost.
            confirmColor = clearColors.action,
        )
    }
}

@Composable
private fun FlowRowScope.SideButton(label: Int, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(onClick, Modifier.weight(1f), enabled) {
        Text(stringResource(label), textAlign = TextAlign.Center)
    }
}

@Composable
private fun statusOf(link: CloudLink): String {
    val context = LocalContext.current
    val saved = link.savedAt?.let {
        val flags = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH
        stringResource(R.string.cloud_saved_at, DateUtils.formatDateTime(context, it, flags))
    } ?: stringResource(R.string.cloud_never_saved)
    val problem = when (link.problem) {
        CloudProblem.NO_ANSWER -> stringResource(R.string.cloud_failed)
        CloudProblem.SIGN_IN_AGAIN -> stringResource(R.string.cloud_signed_out)
        null -> return saved
    }
    return "$saved\n$problem"
}

@Composable
private fun Choice(backups: List<SavedBackup>, onChoose: (SavedBackup) -> Unit, onClose: () -> Unit) {
    val resources = LocalResources.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.cloud_choose)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                backups.forEach { backup ->
                    val from = if (backup.own) R.string.cloud_this_device else R.string.cloud_other_device
                    LinkRow(dayText(resources, backup.day), stringResource(from)) { onChoose(backup) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Opens the browser or Google's window when it is time to. */
@Composable
private fun SignIn(viewModel: CloudViewModel) {
    val context = LocalContext.current
    val window = rememberLauncherForActivityResult(StartIntentSenderForResult()) { viewModel.googleAnswered(it.data) }
    val step = viewModel.step ?: return
    LaunchedEffect(step) {
        val opened = try {
            when (step) {
                is SignInStep.Page -> context.startActivity(Intent(Intent.ACTION_VIEW, step.url.toUri()))
                is SignInStep.Window -> window.launch(IntentSenderRequest.Builder(step.window.intentSender).build())
            }
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
        viewModel.stepTaken(opened)
    }
}

@Composable
private fun ShowMessage(viewModel: CloudViewModel) {
    val context = LocalContext.current
    val current by viewModel.message.collectAsStateWithLifecycle()
    val message = current ?: return
    val text = stringResource(
        when (message) {
            CloudMessage.CONNECTED -> R.string.cloud_now_connected
            CloudMessage.CONNECTED_AND_SAVED -> R.string.cloud_connected_and_saved
            CloudMessage.CONNECTED_WITHOUT_HABITS -> R.string.cloud_connected_without_habits
            CloudMessage.NOT_CONNECTED -> R.string.cloud_not_connected
            CloudMessage.NOTHING_TO_SAVE -> R.string.cloud_nothing_to_save
            CloudMessage.SAVED -> R.string.saved
            CloudMessage.NOT_SAVED -> R.string.cloud_not_saved
            CloudMessage.NO_BACKUPS -> R.string.cloud_no_backups
            CloudMessage.NOT_READ -> R.string.cloud_not_read
            CloudMessage.NO_PLAY_SERVICES -> R.string.cloud_no_play_services
        },
    )
    LaunchedEffect(message) {
        Toast.makeText(context, text, Toast.LENGTH_LONG).show()
        viewModel.messageShown()
    }
}
