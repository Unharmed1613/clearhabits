package eu.clearhabits.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import eu.clearhabits.app.App
import kotlinx.coroutines.launch

/** Keeps the process alive until [work] is done and everything outside of the app's screens is up to date. */
fun BroadcastReceiver.refreshAll(context: Context, work: suspend App.() -> Unit = {}) {
    val app = context.applicationContext as App
    // Null when it was asked for before, as a restored widget is reported twice in one go.
    val pending: BroadcastReceiver.PendingResult? = goAsync()
    app.scope.launch {
        try {
            app.work()
            app.refreshAll()
        } finally {
            pending?.finish()
        }
    }
}
