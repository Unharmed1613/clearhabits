package eu.clearhabits.app.ui.settings

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.clearhabits.app.data.Backup
import eu.clearhabits.app.data.DecodeResult
import eu.clearhabits.app.data.ExportFile
import eu.clearhabits.app.data.Settings
import eu.clearhabits.app.data.decodeExport
import eu.clearhabits.app.reminders.BatteryLimit
import java.time.LocalTime
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What became of an export or import. */
enum class DataMessage { SAVED, NOT_SAVED, IMPORTED, NOT_READ, NOT_A_BACKUP, TOO_NEW }

data class EveningNotice(val on: Boolean, val time: LocalTime)

class SettingsViewModel(
    private val settings: Settings,
    private val refreshReminders: suspend () -> Unit,
    private val backup: Backup,
    private val notificationsAllowed: () -> Boolean,
    private val batteryLimit: () -> BatteryLimit = { BatteryLimit.NONE },
) : ViewModel() {
    /** Null until it has been read. */
    val evening: StateFlow<EveningNotice?> =
        combine(settings.eveningNotice, settings.eveningTime, ::EveningNotice)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var notificationsOff by mutableStateOf(!notificationsAllowed())
        private set

    /** Until the app is exempt from the battery optimization, which Android turns on for every app. */
    var remindersMayBeLate by mutableStateOf(batteryLimit() != BatteryLimit.NONE)
        private set

    /** Renews what may have changed outside of the app. */
    fun onResume() {
        notificationsOff = !notificationsAllowed()
        remindersMayBeLate = batteryLimit() != BatteryLimit.NONE
    }

    fun setEveningNotice(on: Boolean) = change { settings.setEveningNotice(on) }

    fun setEveningTime(time: LocalTime) = change { settings.setEveningTime(time) }

    /** Read and checked; it waits for the answer whether it may replace everything. */
    var pendingImport by mutableStateOf<ExportFile?>(null)
        private set

    var message by mutableStateOf<DataMessage?>(null)
        private set

    fun fileName(extension: String): String = backup.fileName(extension)

    fun exportJson(uri: Uri) = export { backup.exportJson(uri) }

    fun exportCsv(uri: Uri, locale: Locale, dateHeader: String) = export { backup.exportCsv(uri, locale, dateHeader) }

    private fun export(write: suspend () -> Boolean) {
        viewModelScope.launch { message = if (write()) DataMessage.SAVED else DataMessage.NOT_SAVED }
    }

    fun pickImport(uri: Uri) {
        viewModelScope.launch { offer(backup.read(uri)) }
    }

    /** For the [text] of a backup that came from elsewhere. */
    fun offerImport(text: String) {
        viewModelScope.launch { offer(withContext(Dispatchers.Default) { decodeExport(text) }) }
    }

    private fun offer(result: DecodeResult?) {
        when (result) {
            is DecodeResult.Ok -> pendingImport = result.file
            DecodeResult.TooNew -> message = DataMessage.TOO_NEW
            DecodeResult.NotABackup -> message = DataMessage.NOT_A_BACKUP
            null -> message = DataMessage.NOT_READ
        }
    }

    fun confirmImport() {
        val file = pendingImport ?: return
        pendingImport = null
        viewModelScope.launch {
            backup.import(file)
            message = DataMessage.IMPORTED
        }
    }

    fun cancelImport() {
        pendingImport = null
    }

    /** The device has no dialog to choose a file with. */
    fun noFileDialog(message: DataMessage) {
        this.message = message
    }

    fun messageShown() {
        message = null
    }

    /** Finished even when the screen is left meanwhile, so that the alarm always fits. */
    private fun change(write: suspend () -> Unit) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                write()
                refreshReminders()
            }
        }
    }
}
