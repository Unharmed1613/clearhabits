package eu.clearhabits.app.ui.settings

import android.app.PendingIntent
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.clearhabits.app.cloud.CloudBackup
import eu.clearhabits.app.cloud.CloudException
import eu.clearhabits.app.cloud.CloudLink
import eu.clearhabits.app.cloud.CloudMessage
import eu.clearhabits.app.cloud.CloudService
import eu.clearhabits.app.cloud.GoogleAccess
import eu.clearhabits.app.cloud.GoogleGrant
import eu.clearhabits.app.cloud.SaveResult
import eu.clearhabits.app.cloud.SavedBackup
import eu.clearhabits.app.cloud.SignInNeededException
import eu.clearhabits.app.data.GoogleBackup
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Where the person has to go to sign in. */
sealed interface SignInStep {
    data class Page(val url: String) : SignInStep
    class Window(val window: PendingIntent) : SignInStep
}

class CloudViewModel(
    private val cloud: CloudBackup,
    private val google: GoogleAccess,
    private val googleBackup: GoogleBackup,
) : ViewModel() {
    val services: List<CloudService> = cloud.config.services
    val link: StateFlow<CloudLink?> = cloud.link
    val message: StateFlow<CloudMessage?> = cloud.message
    val isSaving: StateFlow<Boolean> = cloud.isSaving

    var googleBackupOn by mutableStateOf(googleBackup.on)
        private set

    /** Something is under way that a second tap must not start again. */
    var busy by mutableStateOf(false)
        private set

    var step by mutableStateOf<SignInStep?>(null)
        private set

    /** To choose from; null while no choice is open. */
    var backups by mutableStateOf<List<SavedBackup>?>(null)
        private set

    fun switchGoogleBackup(on: Boolean) {
        googleBackup.on = on
        googleBackupOn = on
    }

    fun connect(service: CloudService) = work {
        if (service != CloudService.GOOGLE_DRIVE) {
            step = SignInStep.Page(cloud.signInPage(service))
        } else if (!google.available()) {
            cloud.tell(CloudMessage.NO_PLAY_SERVICES)
        } else {
            try {
                take(google.authorize())
            } catch (_: CloudException) {
                cloud.tell(CloudMessage.NOT_CONNECTED)
            } catch (_: SignInNeededException) {
                cloud.tell(CloudMessage.NOT_CONNECTED)
            }
        }
    }

    fun googleAnswered(answer: Intent?) = work { take(google.grantFrom(answer)) }

    private suspend fun take(grant: GoogleGrant?) {
        when (grant) {
            is GoogleGrant.Granted -> cloud.finishGoogle(grant.token)
            is GoogleGrant.Ask -> step = SignInStep.Window(grant.window)
            null -> cloud.tell(CloudMessage.NOT_CONNECTED)
        }
    }

    /** The page or window is open, or could not be opened. */
    fun stepTaken(opened: Boolean) {
        step = null
        if (!opened) cloud.tell(CloudMessage.NOT_CONNECTED)
    }

    fun disconnect() = work { cloud.disconnect() }

    fun saveNow() = work {
        when (cloud.save(always = true)) {
            SaveResult.SAVED, SaveResult.UNCHANGED -> cloud.tell(CloudMessage.SAVED)
            SaveResult.EMPTY -> cloud.tell(CloudMessage.NOTHING_TO_SAVE)
            SaveResult.FAILED, SaveResult.SIGN_IN_AGAIN -> cloud.tell(CloudMessage.NOT_SAVED)
            SaveResult.NOT_LINKED -> Unit
        }
    }

    fun chooseBackup() = work {
        val found = cloud.backups()
        when {
            found == null -> cloud.tell(CloudMessage.NOT_READ)
            found.isEmpty() -> cloud.tell(CloudMessage.NO_BACKUPS)
            else -> backups = found
        }
    }

    fun closeChoice() {
        backups = null
    }

    /** Hands the text to [onText], which asks before it replaces anything. */
    fun read(backup: SavedBackup, onText: (String) -> Unit) {
        backups = null
        work {
            val text = cloud.read(backup)
            if (text == null) cloud.tell(CloudMessage.NOT_READ) else onText(text)
        }
    }

    fun messageShown() = cloud.messageShown()

    private fun work(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                busy = false
            }
        }
    }
}
