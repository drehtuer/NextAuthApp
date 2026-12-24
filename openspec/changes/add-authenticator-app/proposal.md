# Proposal

## Why

Common authenticator apps keep their backups with their vendor. The user wants the same everyday function, two-factor codes on the phone, with the backup on their own Nextcloud, in an open file format that other apps can read if this one is ever unavailable.

## What Changes

- New Android app in Kotlin and Compose Multiplatform for Android 17, with the Pixel 10a as the reference device.
- Time-based one-time codes (TOTP, RFC 6238). A code is shown only after tapping its entry, with a circle for the time it remains valid.
- The entries live in the app's own KeePass file (KDBX 4), encrypted with a passphrase the user chooses. The file is separate from any password database.
- The passphrase is entered once per phone. After that the app opens with a fingerprint or, as an alternative, an app PIN, backed by the Android Keystore.
- Entries are added by scanning a QR code, by reading one from an image, by typing the key, or by importing a Google Authenticator export.
- Folders, sorting of folders and entries, favourites on top, searching, and an optional link to the provider's website on each entry.
- Synchronisation of the file with the user's Nextcloud. Changes made on two devices are merged, not overwritten.
- The visual design comes from Claude Design, on the Cloudsync design system the other Next apps share.

### Out of scope

- **Windows/Linux app.** Keeping the codes on the PC weakens the second factor. The module structure keeps a later desktop app possible.
- **Import from Microsoft Authenticator.** It has no export, and the user has no entries there.
- **Web frontend or Nextcloud server app.**
- **Opening or managing other KeePass databases.**
- **Counter-based codes (HOTP) and vendor formats such as Steam.** They are recognised and reported, not imported.
- **YubiKey integration.** Whether and how to integrate one is an open decision until the user has tried theirs (see design.md, Open Questions). This change works without a YubiKey.
- **Revocation tools for a lost phone.** Codes work offline, so only changing the entries at each provider revokes them. A checklist for this and Nextcloud's remote wipe are candidates for a later change; the provider link on each entry already helps.

## Capabilities

### New Capabilities

- `otp-codes`: Generating the codes, revealing them one at a time with their remaining time, and copying them.
- `vault`: The app's KeePass file: creating, opening, saving, exporting and removing it, its compatibility with other KeePass apps, and its passphrase.
- `app-lock`: Opening the app with fingerprint, PIN or passphrase, automatic locking, and hiding its content from screenshots and the app switcher.
- `entry-import`: Adding entries by QR code, image, manual input and Google Authenticator export.
- `entry-organisation`: Folders, sorting, favourites, searching, editing, provider links and deletion.
- `nextcloud-sync`: Connecting to Nextcloud, synchronising the vault, merging concurrent changes, and disconnecting.

### Modified Capabilities

None. This is the first change in the project.

## Impact

- The project is licensed under GPL-3.0, like the user's other Next apps. All dependencies must be compatible with it.
- New Gradle build, devcontainer and CI workflow, following the user's other Next apps.
- New dependencies: Compose Multiplatform, kotpass (KeePass files), OkHttp, CameraX, ZXing (QR codes), AndroidX Biometric and DataStore. No Google Play Services.
- Uses Nextcloud Login Flow v2 and WebDAV on the user's server. The app contacts no other server.
- Requires the camera (optional, for scanning), biometric and internet permissions.
