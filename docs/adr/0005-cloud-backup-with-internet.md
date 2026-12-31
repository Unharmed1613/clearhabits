# Cloud backup, and with it the internet permission

People can connect Koofr, Google Drive or Dropbox, and the app then keeps a backup there by itself. This gives up the promise of having no internet permission: Android's file dialog reaches cloud apps only by hand, and not every service offers itself there. The owner decided so on 24 December 2026. The connection follows that of clearnotes.

## Considered Options

- **Share the file by hand.** Needs no permission and no registration, but a backup nobody thinks of is the one that is missing.
- **Sync between devices.** Habits have no identity across devices (ADR 0004). This is a backup only, and restoring one replaces everything after the same question as an import.
- **Encrypt with a password.** A forgotten password would make the backup worthless, and the file would no longer be the public export format. The settings say that the app does not encrypt it.

## Consequences

- The app speaks to the three services only (`HttpsTransport`), and only while one is connected or being connected. There is no server of clearhabits in between.
- The first backup is made right when a service is connected, so that one can see that it works. If it fails, it is tried again like any other.
- A backup is made about a minute after a change, once there is a network. There is one file per day and installation, and the last 7 days are kept. The app deletes only files of its own installation.
- An app without habits never makes a backup: a new phone must not replace the backup it is about to restore.
- Tokens are encrypted with a key of the Android keystore and lie outside of Android's backup. For Google, Play services keep them.
- Dropbox and Google Drive let the app see only its own folder. Koofr has no such folder, so its permission covers all files; the app touches only `/clearhabits`.
- A service is offered once clearhabits is registered with it (`docs/cloud-registration.md`).
