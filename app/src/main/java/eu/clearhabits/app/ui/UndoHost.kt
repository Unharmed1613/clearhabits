package eu.clearhabits.app.ui

import androidx.annotation.StringRes
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import eu.clearhabits.app.R
import eu.clearhabits.app.ui.theme.clearColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What can be undone, and how long that is offered. */
enum class UndoMessage(@StringRes val text: Int, val duration: SnackbarDuration) {
    CHECKED(R.string.undo_checked, SnackbarDuration.Short),
    ARCHIVED(R.string.undo_archived, SnackbarDuration.Long),
    DELETED(R.string.undo_deleted, SnackbarDuration.Long),
}

interface UndoOffers {
    fun offer(message: UndoMessage, undo: suspend () -> Unit)

    /** What was offered has been taken back another way. */
    fun withdraw()
}

object NoUndo : UndoOffers {
    override fun offer(message: UndoMessage, undo: suspend () -> Unit) = Unit
    override fun withdraw() = Unit
}

class UndoOffer internal constructor(val message: UndoMessage, internal val undo: suspend () -> Unit)

/** Belongs to the activity, so that an offer outlives the screen it comes from. */
class UndoHost : ViewModel(), UndoOffers {
    val snackbar = SnackbarHostState()

    private val latest = MutableStateFlow<UndoOffer?>(null)

    /** The latest offer; it takes the place of an older one. */
    val current: StateFlow<UndoOffer?> = latest.asStateFlow()

    override fun offer(message: UndoMessage, undo: suspend () -> Unit) {
        latest.value = UndoOffer(message, undo)
    }

    override fun withdraw() {
        latest.value = null
    }

    fun undo(offer: UndoOffer) {
        over(offer)
        viewModelScope.launch { offer.undo() }
    }

    fun over(offer: UndoOffer) {
        latest.compareAndSet(offer, null)
    }
}

/** Where the screens find the bar to show; null without [WithUndo]. */
val LocalUndoSnackbar: ProvidableCompositionLocal<SnackbarHostState?> = staticCompositionLocalOf { null }

/** Lets the screens in [content] show what [host] offers. */
@Composable
fun WithUndo(host: UndoHost, content: @Composable () -> Unit) {
    val offer by host.current.collectAsStateWithLifecycle()
    val undo = stringResource(R.string.undo)
    val text = offer?.let { stringResource(it.message.text) }.orEmpty()
    LaunchedEffect(offer) {
        val shown = offer ?: return@LaunchedEffect
        // With an action it would stay for good if nothing was said about the time.
        when (host.snackbar.showSnackbar(text, undo, duration = shown.message.duration)) {
            SnackbarResult.ActionPerformed -> host.undo(shown)
            SnackbarResult.Dismissed -> host.over(shown)
        }
    }
    CompositionLocalProvider(LocalUndoSnackbar provides host.snackbar, content)
}

/** For the snackbarHost of a Scaffold. */
@Composable
fun UndoBar() {
    val snackbar = LocalUndoSnackbar.current ?: return
    SnackbarHost(snackbar) {
        Snackbar(
            it,
            containerColor = clearColors.heading,
            contentColor = clearColors.page,
            actionColor = if (clearColors.isDark) clearColors.soft else clearColors.tint,
        )
    }
}
