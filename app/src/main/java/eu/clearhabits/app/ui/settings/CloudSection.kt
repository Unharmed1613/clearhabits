package eu.clearhabits.app.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearhabits.app.R
import eu.clearhabits.app.cloud.CloudLink
import eu.clearhabits.app.cloud.CloudMessage
import eu.clearhabits.app.cloud.CloudProblem
import eu.clearhabits.app.cloud.SavedBackup
import eu.clearhabits.app.ui.LinkRow
import eu.clearhabits.app.ui.SectionHeading
import eu.clearhabits.app.ui.SwitchRow
import eu.clearhabits.app.ui.dayText
import eu.clearhabits.app.ui.theme.clearColors

/** Backups that need no thinking of: Android's own, and the ones at a cloud service. */
@Composable
fun CloudSection(viewModel: CloudViewModel, onBackupRead: (String) -> Unit) {
    val link by viewModel.link.collectAsStateWithLifecycle()
    SectionHeading(stringResource(R.string.automatic_backup))
    SwitchRow(
        label = stringResource(R.string.google_backup),
        checked = viewModel.googleBackupOn,
        hint = stringResource(R.string.google_backup_hint),
        onChange = viewModel::switchGoogleBackup,
    )
    if (viewModel.services.isNotEmpty() || link != null) {
        SectionHeading(stringResource(R.string.cloud_backup))
        Hint(stringResource(R.string.cloud_backup_hint))
        if (viewModel.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 20.dp))
        when (val current = link) {
            null -> viewModel.services.forEach { service ->
                LinkRow(stringResource(R.string.cloud_connect, service.title)) { viewModel.connect(service) }
            }
            else -> Connected(current, viewModel)
        }
    }
    viewModel.backups?.let { backups ->
        Choice(backups, onChoose = { viewModel.read(it, onBackupRead) }, onClose = viewModel::closeChoice)
    }
    SignIn(viewModel)
    ShowMessage(viewModel)
}

@Composable
private fun Connected(link: CloudLink, viewModel: CloudViewModel) {
    val name = link.account?.let { "${link.service.title} ($it)" } ?: link.service.title
    Hint(stringResource(R.string.cloud_connected, name) + "\n" + statusOf(link))
    if (link.problem == CloudProblem.SIGN_IN_AGAIN) {
        LinkRow(stringResource(R.string.cloud_sign_in_again)) { viewModel.connect(link.service) }
    } else {
        LinkRow(stringResource(R.string.cloud_save_now), onClick = viewModel::saveNow)
        LinkRow(
            stringResource(R.string.cloud_restore),
            stringResource(R.string.read_backup_hint),
            onClick = viewModel::chooseBackup,
        )
    }
    LinkRow(
        stringResource(R.string.cloud_disconnect),
        stringResource(R.string.cloud_disconnect_hint),
        onClick = viewModel::disconnect,
    )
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
private fun Hint(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = clearColors.body,
    )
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
