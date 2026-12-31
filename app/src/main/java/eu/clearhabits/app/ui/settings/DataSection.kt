package eu.clearhabits.app.ui.settings

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import eu.clearhabits.app.R
import eu.clearhabits.app.ui.Question
import eu.clearhabits.app.ui.locale

/** Export and import, through the file dialogs of the system. */
@Composable
fun DataSection(viewModel: SettingsViewModel) {
    val res = LocalResources.current
    val dateHeader = stringResource(R.string.date)
    val json = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::exportJson)
    }
    val csv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { uri ->
        uri?.let { viewModel.exportCsv(it, res.locale, dateHeader) }
    }
    val import = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let(viewModel::pickImport) }

    fun <T> ActivityResultLauncher<T>.open(input: T, otherwise: DataMessage) = try {
        launch(input)
    } catch (_: ActivityNotFoundException) {
        viewModel.noFileDialog(otherwise)
    }

    SettingsCard(stringResource(R.string.files)) {
        CardRow(R.drawable.ic_save, stringResource(R.string.save_backup), stringResource(R.string.save_backup_hint), {
            json.open(viewModel.fileName("json"), DataMessage.NOT_SAVED)
        })
        CardDivider()
        CardRow(R.drawable.ic_open_file, stringResource(R.string.read_backup), stringResource(R.string.read_backup_hint), {
            // Any type, as some file managers do not know JSON.
            import.open(arrayOf("*/*"), DataMessage.NOT_READ)
        })
        CardDivider()
        CardRow(R.drawable.ic_table, stringResource(R.string.save_table), stringResource(R.string.save_table_hint), {
            csv.open(viewModel.fileName("csv"), DataMessage.NOT_SAVED)
        })
    }
    viewModel.pendingImport?.let { file ->
        Question(
            title = pluralStringResource(R.plurals.read_question, file.habits.size, file.habits.size),
            text = stringResource(R.string.read_explanation),
            confirm = stringResource(R.string.replace),
            onConfirm = viewModel::confirmImport,
            onCancel = viewModel::cancelImport,
        )
    }
    ShowMessage(viewModel)
}

@Composable
private fun ShowMessage(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val message = viewModel.message ?: return
    val text = stringResource(
        when (message) {
            DataMessage.SAVED -> R.string.saved
            DataMessage.NOT_SAVED -> R.string.not_saved
            DataMessage.IMPORTED -> R.string.imported
            DataMessage.NOT_READ -> R.string.not_read
            DataMessage.NOT_A_BACKUP -> R.string.not_a_backup
            DataMessage.TOO_NEW -> R.string.too_new
        },
    )
    LaunchedEffect(message) {
        Toast.makeText(context, text, Toast.LENGTH_LONG).show()
        viewModel.messageShown()
    }
}
