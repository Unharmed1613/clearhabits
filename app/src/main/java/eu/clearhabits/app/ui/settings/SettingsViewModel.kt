package eu.clearhabits.app.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.clearhabits.app.data.Settings
import java.time.LocalTime
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EveningNotice(val on: Boolean, val time: LocalTime)

class SettingsViewModel(
    private val settings: Settings,
    private val refreshReminders: suspend () -> Unit,
    private val notificationsAllowed: () -> Boolean,
) : ViewModel() {
    /** Null until it has been read. */
    val evening: StateFlow<EveningNotice?> =
        combine(settings.eveningNotice, settings.eveningTime, ::EveningNotice)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var notificationsOff by mutableStateOf(!notificationsAllowed())
        private set

    /** Renews what may have changed outside of the app. */
    fun onResume() {
        notificationsOff = !notificationsAllowed()
    }

    fun setEveningNotice(on: Boolean) = change { settings.setEveningNotice(on) }

    fun setEveningTime(time: LocalTime) = change { settings.setEveningTime(time) }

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
