# Registering clearhabits with the cloud services

A service appears in the settings once its values are in `CloudConfig.REGISTERED` (`app/src/main/java/eu/clearhabits/app/cloud/CloudConfig.kt`). None of the values is a secret. The debug build has a package of its own, `eu.clearhabits.app.debug`, so it needs its own entries.

## Koofr

app.koofr.net › Preferences › Developer › OAuth applications

- Redirect URIs: `eu.clearhabits.app://oauth/koofr`, `eu.clearhabits.app.debug://oauth/koofr`
- Scopes: `mounts.read`, `files.read`, `files.edit`
- Koofr has to approve the app for public use.
- Values: `koofrClientId`, `koofrClientSecret`

## Dropbox

dropbox.com/developers › App Console › Create app

- Scoped access, access type "App folder", name clearhabits
- Permissions: `files.metadata.read`, `files.content.read`, `files.content.write`
- Redirect URIs: `eu.clearhabits.app://oauth/dropbox`, `eu.clearhabits.app.debug://oauth/dropbox`
- Allow public clients (PKCE), and enable additional users: until then only the owner's account can connect. More than 500 users need production status.
- Value: `dropboxAppKey` (the app key; the app secret is not needed)

## Google Drive

console.cloud.google.com, in a project of its own, because all apps of one project share the hidden Drive folder

- Enable the Google Drive API
- Consent screen: external, in production, scope `https://www.googleapis.com/auth/drive.appdata`. No logo, as that calls for a review by Google.
- New clients can take from five minutes to a few hours to work.
- One OAuth client of type Android for each package and signing key, with its SHA-1: `eu.clearhabits.app` with the key of Google Play's app signing, and `eu.clearhabits.app.debug` with `keystore/debug.keystore`
- Value: `googleRegistered = true`
