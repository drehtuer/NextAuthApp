# Tasks

Tests come first: they are written from the spec scenarios and seen failing before the implementation. Decisions are referenced as D1 to D19 (design.md). The structure, interfaces and state machines are in `docs/architecture.adoc`. Tasks marked "(device)" need the Pixel 10a, unless the task names another phone. Each group updates the documentation its work affects.

## 1. Project setup

- [x] 1.1 Add the devcontainer with the shared Android build image, following NextRss; verify that `devcontainer up` succeeds and the Android SDK 37 is available in it
- [x] 1.2 Create the Gradle build with the modules of D1 and the version catalog, application ID `de.drehtuer.nextauth`; verify that `./gradlew assembleDebug` builds an APK and that the JVM target of `:ui` compiles
- [x] 1.3 Add the test stack, ktlint, detekt and JaCoCo; verify that one trivial test per module passes and a coverage report is written
- [x] 1.4 Add a check that `:domain`, `:vault` and `:nextcloud` have no Android dependency and that the modules depend on each other only as documented; verify that it fails for one violation of each kind
- [x] 1.5 Add the CI workflow with build, tests and checks; verify that it passes on a pull request
- [x] 1.6 Add the GPL-3.0 text as `LICENSE` and the licence notice in the README (D12); verify that the licence of every dependency is compatible with GPL-3.0
- [x] 1.7 Write the README and the agent working rules; verify that the documented build commands run as written

## 2. Prove the KeePass library and conditional uploads (D3, D6)

Later groups depend on the result. If a check fails, stop and revisit D3 or D6 with the user.

- [x] 2.1 Test that a file written with kotpass opens in `keepassxc-cli` with the same groups, fields and code, and the other way round; verify that the tests pass in CI
- [x] 2.2 Test that opening with the stored 32-byte passphrase hash gives the same result as opening with the passphrase, passing it to kotpass as key file content (D4); verify with files from kotpass and KeePassXC
- [x] 2.3 Test which data is lost when kotpass reads and saves a file from KeePassXC with history, recycle bin, attachments and custom fields; verify that the findings are recorded in design.md
- [x] 2.4 Measure opening time and memory use with Argon2id at 64 MiB and more (device); verify that the chosen values, about one second, are recorded in design.md
- [x] 2.5 Test against a real Nextcloud server that uploads with an outdated `If-Match`, and with `If-None-Match: *` on an existing file, are refused with 412, and which ETag headers a successful upload returns; verify that the findings are recorded in design.md

## 3. Codes and `otpauth` (`:domain`)

- [x] 3.1 Tests, then code generation; verify against all test vectors of RFC 6238 and RFC 4226
- [x] 3.2 Tests, then Base32 decoding that accepts spaces, lower case and missing padding; verify that invalid input is rejected
- [x] 3.3 Tests, then reading and writing `otpauth://totp/` URIs with defaults, special characters and unsupported types; verify that writing and reading again gives the same entry
- [x] 3.4 Tests, then remaining time and expiry warning per period; verify the period boundaries

## 4. Vault (`:domain`, `:vault`)

- [x] 4.1 Define the entry and folder model and the vault port, with an in-memory fake; verify that a contract test passes against the fake
- [x] 4.2 Tests, then the KDBX implementation with the mapping of D2; verify that it passes the same contract test and the exchange tests of 2.1
- [x] 4.3 Tests, then creating and opening with the errors for a wrong passphrase, damaged file, unknown format and additional key; verify every scenario of the `vault` spec for these
- [x] 4.4 Tests, then safe saving with temporary file, rename and previous copy; verify with simulated failures at every step that a complete vault remains
- [x] 4.5 Tests, then changing the passphrase; verify that only the new one opens the file
- [x] 4.6 Tests, then `VaultSession` as the only owner of the open vault (D16); verify that concurrent changes are all kept, a failed save changes nothing, and locking does not cancel a running save
- [x] 4.7 Tests, then keeping entries without a supported code unchanged; verify that all their fields survive a save

## 5. App lock (`:domain`, `:app`)

- [x] 5.1 Tests, then the lock state machine with quick unlock, attempts and automatic lock; verify a test for every pair of state and event
- [x] 5.2 Tests, then the access key (D14), the stored PIN data and the persistent attempt counter (D5); verify that the count survives a restart and ending the app during a check, the fifth failure deletes the stored hash, and the same PIN works again after the passphrase
- [x] 5.3 Tests, then storing the access data when the passphrase changes; verify with simulated interruptions at every step that the passphrase that opens the vault also finds its data, and that quick unlock keeps working
- [x] 5.4 Implement the Keystore keys for fingerprint and PIN (D4, D5); verify with instrumented tests that wrong PINs fail and data from another key cannot be read
- [x] 5.5 Implement the biometric prompt; verify recognition, cancelling, no enrolled fingerprint, and a newly enrolled fingerprint (device) (done on a Pixel 5 with Android 17; setting the fingerprint up again after a new one was enrolled was not tried there)
- [x] 5.6 Block screenshots and the app switcher preview, and exclude the data from Android's backup; verify the merged manifest and the behaviour (device) (done on a Pixel 5 with Android 17: screenshots, app switcher and merged manifest; a screen recording and a real backup or transfer were not tried)
- [x] 5.7 Tests, then removing the vault from the phone (D19); verify the scenarios of the `vault` spec, with simulated interruptions at every step, and that no data and no Keystore key remains (device) (done on a Pixel 5 with Android 17, with and without a connection to Nextcloud, and ended at three points of the removal; JVM tests end it at every step that changes a file)

## 6. Design brief

- [x] 6.1 Hand the brief of D11 and the specs to Claude Design; verify that it covers every surface and state of D11
- [x] 6.2 Add the Cloudsync theme to `:ui` as the interim look (D10); verify that light and dark theme have the Cloudsync colour values

## 7. First usable app: setup, unlock, code list

- [x] 7.1 Tests, then the navigation state machine (Screens in `docs/architecture.adoc`), with placeholders for later screens; verify a test for every pair of screen and event, and that locking leads from every screen of the unlocked app to the unlock screen
- [x] 7.2 Tests, then the screens for creating and opening a vault, with the passphrase reminder; verify the matching scenarios, including input from a hardware keyboard with Enter
- [x] 7.3 Tests, then the screens for quick unlock setup, unlocking and removing the vault; verify the matching `app-lock` and `vault` scenarios
- [x] 7.4 Tests, then the entry list with revealing one code at a time, countdown circle, expiry warning, copying and screen reader texts; verify the `otp-codes` scenarios
- [x] 7.5 Tests, then manual input of an entry; verify the scenarios for manual input and duplicates
- [x] 7.6 Compare the codes of several test accounts with KeePassXC and Google Authenticator (device); verify that they are identical

## 8. Scanning and Google import

- [x] 8.1 Tests, then the parser for the Google export and the collection of several codes (D8); verify order, repetition, foreign, missing and unsupported parts
- [x] 8.2 Implement the `QrCodes` port with ZXing, decoding camera frames and images and encoding the QR code of an entry; verify with test images, including rotated and low-contrast ones
- [x] 8.3 Tests, then the scan screen with camera permission and image selection; verify the scenarios for scanning and images
- [x] 8.4 Tests, then the import screens with progress, review and result; verify the scenarios of the Google import
- [x] 8.5 Import a real export from Google Authenticator (device); verify that all codes match, and commit no real keys as test data (done on a Pixel 5 with Android 17, which the user provided as a second phone; scanning with the camera was tested on the Pixel 10a before)
- [x] 8.6 Tests, then highlight the QR codes that the camera sees and use one only when the user taps it; verify the scenarios for scanning

## 9. Organising entries

- [x] 9.1 Tests, then sorting of folders and entries, favourites and searching in `:domain`; verify the scenarios for all of them
- [x] 9.2 Tests, then folders and moving entries, in the vault and the screens; verify the scenarios for folders and moving
- [x] 9.3 Tests, then the entry details with editing, link, and showing the key after unlocking again; verify the matching scenarios
- [x] 9.4 Tests, then recycle bin, restoring and permanent deletion; verify the scenarios, and that KeePassXC shows the same recycle bin
- [x] 9.5 Tests, then marking favourites and showing them on top, stored as a tag (D2); verify the scenarios, and that KeePassXC shows the tag
- [x] 9.6 Tests, then the settings with the licence list, passphrase change and exporting a copy; verify that the exported file opens in KeePassXC

## 10. Merging (`:domain`)

- [x] 10.1 Tests, then merging of entries, folders, moves, the recycle bin and deletions (D7); verify every merge scenario of the `nextcloud-sync` spec
- [x] 10.2 Add property tests with random changes on two copies; verify that no entry is lost without a deletion record, both sides end up with the same content whatever the order, merging again changes nothing, and folders never form a circle
- [x] 10.3 Tests, then merging two vaults that were created independently; verify that all entries and folders of both exist afterwards

## 11. Nextcloud (`:nextcloud`, `:app`)

- [x] 11.1 Tests, then address checking and Login Flow v2, based on the NextRss or NextGallery code; verify the login scenarios with a mock server, that no request is sent while the browser is in front, that one check follows when the app is in focus again, and that a waiting login survives locking and the end of the process
- [x] 11.2 Tests, then reading the ETag, download, conditional upload and creating folders; verify the requests and the answers 401, 404, 412, 423 and 507 with a mock server
- [x] 11.3 Tests, then the sync state machine of D6 and recognising unsent changes (D15); verify a test for every pair of state and event, an edit during a running synchronisation, and an interruption between any two steps
- [x] 11.4 Tests, then keeping the previous passphrase hash until the upload with the new passphrase succeeds (D6); verify the scenarios for a passphrase changed on this phone, and that the stored hash is unreadable without the new passphrase and deleted after the upload
- [x] 11.5 Tests, then connecting with the choice of the path, an existing vault (D18) and signing in again; verify a test for every pair of state and event, and that cancelling after access was granted revokes the app password, a vault on the phone is never replaced, and a merged vault has the server's passphrase
- [x] 11.6 Store the app password encrypted with a Keystore key; verify with an instrumented test that it is not readable in the app's files
- [x] 11.7 Tests, then the screens for connecting, status, conflicts at first connection, changed passphrase and disconnecting; verify the matching scenarios, and that removing the vault also revokes the access and leaves the file on the server unchanged
- [x] 11.8 Synchronise two devices, or a device and an emulator, with the user's Nextcloud, including offline changes on both (device); verify that all changes are on both afterwards

## 12. Apply the design

- [x] 12.1 Apply the Claude Design handoff to all screens; verify against every state of D11 and that all UI tests still pass
- [x] 12.2 Check font scaling, screen reader and contrast (device); verify that all functions are usable at 200 % font size (done: 200 % for all screens, on the JVM for those added later, except the running camera; contrast of all colour pairs; names, headings and touch areas of the controls, on a Pixel 5 and in all tests of the app; the user listened to TalkBack on the Pixel 5, on the lock screen, in the list, details and settings; the two faults it showed are fixed)

## 13. Integration checks

- [x] 13.1 Go through the loss of a phone: open the vault on a fresh installation from Nextcloud and from an exported file, and in KeePassXC (device; the fresh installation can be on a Pixel 5 with Android 17); verify that all codes match (done: from Nextcloud on a fresh Pixel 5 and Pixel 10a; from an exported file on a fresh Pixel 5, with made-up entries; the user's own export in KeePassXC)
- [x] 13.2 Check logs, app storage and network traffic for keys, codes, account names and foreign servers (device); verify that none are found (done on the Pixel 5 with 0.1.0: logs and storage in a test app with made-up entries; logs and connections of the installed release, which reached only the user's Nextcloud; the stored Nextcloud account, where only the app password is encrypted, is checked by JVM tests only)
- [x] 13.3 Run a security review of vault, lock and sync; verify that every finding is fixed or accepted by the user (done: all 17 findings are fixed or accepted, and release 0.1.0, signed with the shared key, runs on the Pixel 10a and the Pixel 5; the codes on both match)
- [x] 13.4 Check the code against `docs/architecture.adoc`; store a vault that is older than KDBX 4 in the current format when it comes from Nextcloud, and verify with tests that connecting and synchronising do so

## Workflow follow-up

- Run openspec-verify-architecture before archiving.
