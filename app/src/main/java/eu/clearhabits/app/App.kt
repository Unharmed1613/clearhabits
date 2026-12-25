package eu.clearhabits.app

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import eu.clearhabits.app.cloud.CloudBackup
import eu.clearhabits.app.cloud.CloudBackupJob
import eu.clearhabits.app.cloud.CloudConfig
import eu.clearhabits.app.cloud.HttpsTransport
import eu.clearhabits.app.cloud.KeystoreSealer
import eu.clearhabits.app.cloud.LinkStore
import eu.clearhabits.app.cloud.OAuth
import eu.clearhabits.app.cloud.PlayGoogleAccess
import eu.clearhabits.app.cloud.installId
import eu.clearhabits.app.cloud.linkFile
import eu.clearhabits.app.data.Backup
import eu.clearhabits.app.data.GoogleBackup
import eu.clearhabits.app.data.HabitRepository
import eu.clearhabits.app.data.HabitsDb
import eu.clearhabits.app.data.Settings
import eu.clearhabits.app.data.replaceDamagedSettings
import eu.clearhabits.app.reminders.Notifier
import eu.clearhabits.app.reminders.ReminderAlarm
import eu.clearhabits.app.reminders.Reminders
import eu.clearhabits.app.ui.deviceWeekStart
import eu.clearhabits.app.widget.AndroidWidgetHost
import eu.clearhabits.app.widget.NewDayAlarm
import eu.clearhabits.app.widget.Widgets
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val Context.settingsStore by preferencesDataStore("settings", corruptionHandler = replaceDamagedSettings)

class App : Application() {
    /** For work that no screen and no receiver owns. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings by lazy { Settings(settingsStore, ::now) }

    val repository: HabitRepository by lazy {
        val db = Room.databaseBuilder(this, HabitsDb::class.java, "habits.db").build()
        HabitRepository(db, ::now, onChanged = {
            // First, as it only makes a note for later.
            cloud.changed()
            refreshAll()
        })
    }

    val reminders: Reminders by lazy {
        Reminders(repository, settings, Notifier(this), ReminderAlarm(this), ::now) { deviceWeekStart(this) }
    }

    val backup by lazy { Backup(contentResolver, repository, settings, ::refreshAll, ::now) }

    val googleBackup by lazy { GoogleBackup(this) }

    val googleAccess by lazy { PlayGoogleAccess(this) }

    val cloud: CloudBackup by lazy {
        val oauth = OAuth(CloudConfig.REGISTERED, packageName, HttpsTransport, System::currentTimeMillis)
        CloudBackup(
            config = CloudConfig.REGISTERED,
            store = LinkStore(linkFile(this), KeystoreSealer),
            oauth = oauth,
            google = googleAccess,
            transport = HttpsTransport,
            installId = { installId(this) },
            export = backup::text,
            clock = ::now,
            schedule = { CloudBackupJob.schedule(this) },
            cancelScheduled = { CloudBackupJob.cancel(this) },
        )
    }

    override fun onCreate() {
        super.onCreate()
        scope.launch { refreshAll() }
    }

    val widgets: Widgets by lazy {
        Widgets(repository, AndroidWidgetHost(this), NewDayAlarm(this), ::now) { deviceWeekStart(this) }
    }

    /** Brings everything outside of the app's screens in line with what is stored. */
    suspend fun refreshAll() {
        reminders.refresh()
        widgets.refresh()
    }

    // Read anew each time, so that a new time zone counts at once.
    fun now(): ZonedDateTime = ZonedDateTime.now()
}
