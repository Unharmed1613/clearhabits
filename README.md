# clearhabits

A plain Android app for building habits: set up a habit, check it off day by day, see your streak. No ads, no account. It uses the internet only for a cloud backup you connect yourself.

Status: version 1.1 is built but not published yet.

- Goals: daily, on certain weekdays, or a number of times per week
- A reminder per habit, and an optional evening notice when something is still open
- Current and longest streaks
- Catch up on forgotten days, in the list for the last six and in a month calendar for all others
- An archive for habits you have ended, with their history
- Export to JSON as a full backup, and to CSV for spreadsheets ([format](docs/export-format.md))
- Automatic backup to your own Koofr, Google Drive or Dropbox account, once the app is registered there ([why](docs/adr/0005-cloud-backup-with-internet.md), [registration](docs/cloud-registration.md))
- English and German, light and dark, Android 8.0 and newer

Android's own backup is on unless switched off in the settings, so the data may be stored with Google if backup is enabled on the phone ([why](docs/adr/0003-android-backup-stays-on.md)).

## Code

Kotlin, Jetpack Compose, Room and DataStore. Under `app/src/main/java/eu/clearhabits/app`:

| Package | Content |
| --- | --- |
| `core` | Goals, the status of a day, the history, streaks and planning of reminders, in plain Kotlin |
| `data` | Database, settings, export and import; `HabitRepository` is the only way to the habits |
| `cloud` | Sign-in to the cloud services and the backups there |
| `reminders` | Alarm and notifications |
| `ui` | Screens |

Terms are defined in [GLOSSARY.md](GLOSSARY.md), decisions in [docs/adr](docs/adr).

Unit tests run with `./gradlew testDebugUnitTest`, device tests with `./gradlew connectedDebugAndroidTest`.

## License

The source code is public so that anyone can read and review it. It is **not open source**: using, running, building, copying, modifying or distributing it requires written permission from the rights holder, Timo Genzen. See [LICENSE](LICENSE).
