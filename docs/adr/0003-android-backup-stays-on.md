# Android backup stays on

Changed with version 1.2 by the owner on 26 December 2026: the backup is off until people switch it on in the settings. With the export and the cloud backup (ADR 0005) there are other ways to keep the history, and data should go to Google only when asked for. This holds for updates from 1.1 too, where it was on without a switch. Moving to a new phone directly still always works. The text below is the decision as it was made for 1.0.

clearhabits keeps its data on the phone, yet it allows Android's own backup, which can store the data with Google. Version 1.0 has no export, so without the backup a lost or replaced phone would erase years of history. Android does the transfer, and people can turn it off in the system settings and, since the cloud backup came (ADR 0005), in the app.

## Consequences

- Android has no switch per app, so a backup agent hands over nothing while it is off. Moving to a new phone directly always works. What Google already has is not deleted at once.
- Store texts and the privacy policy must not claim that data never leaves the phone.
- Since version 1.1 there is an export (ADR 0004). The backup stays on all the same, as it works without anyone thinking of it.
