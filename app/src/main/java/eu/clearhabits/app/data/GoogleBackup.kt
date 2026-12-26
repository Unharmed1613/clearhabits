package eu.clearhabits.app.data

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.content.Context
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.content.edit

/**
 * Whether Android may back up the app with Google; not until people switch it on. In preferences of its own, because the agent
 * runs without [eu.clearhabits.app.App] and has to know at once.
 */
class GoogleBackup(context: Context) {
    private val preferences = context.getSharedPreferences("google_backup", Context.MODE_PRIVATE)

    var on: Boolean
        get() = preferences.getBoolean("on", false)
        // At once: the next backup may run in another process.
        set(value) = preferences.edit(commit = true) { putBoolean("on", value) }
}

/** Moving to a new phone directly involves no server, so it always works (known from API 28 on). */
internal fun mayBackUp(on: Boolean, apiLevel: Int, transportFlags: Int): Boolean =
    on || (apiLevel >= 28 && transportFlags and BackupAgent.FLAG_DEVICE_TO_DEVICE_TRANSFER != 0)

/** Hands nothing to Android while [GoogleBackup] is off. */
class HabitsBackupAgent : BackupAgent() {
    override fun onFullBackup(data: FullBackupDataOutput) {
        val flags = if (Build.VERSION.SDK_INT >= 28) data.transportFlags else 0
        if (mayBackUp(GoogleBackup(this).on, Build.VERSION.SDK_INT, flags)) super.onFullBackup(data)
    }

    // Only for key-value backups, which the manifest rules out.
    override fun onBackup(old: ParcelFileDescriptor?, data: BackupDataOutput?, new: ParcelFileDescriptor?) = Unit

    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, new: ParcelFileDescriptor?) = Unit
}
