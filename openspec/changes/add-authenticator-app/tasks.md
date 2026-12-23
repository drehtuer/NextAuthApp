# Tasks

Tests come first: they are written from the spec scenarios and seen failing before the implementation. Decisions are referenced as D1 to D13 (design.md). Tasks marked "(device)" need the Pixel 10a. Each group updates the documentation its work affects.

## 1. Project setup

- [ ] 1.1 Add the devcontainer with the shared Android build image, following NextRss; verify that `devcontainer up` succeeds and the Android SDK 37 is available in it
- [ ] 1.2 Create the Gradle build with the modules of D1 and the version catalog, application ID `de.drehtuer.nextauth`; verify that `./gradlew assembleDebug` builds an APK and that the JVM target of `:ui` compiles
- [ ] 1.3 Add the test stack, ktlint, detekt and JaCoCo; verify that one trivial test per module passes and a coverage report is written
- [ ] 1.4 Add a check that `:domain`, `:vault` and `:nextcloud` have no Android dependency; verify that it fails when one is added
- [ ] 1.5 Add the CI workflow with build, tests and checks; verify that it passes on a pull request
- [ ] 1.6 Add the GPL-3.0 text as `LICENSE` and the licence notice in the README (D12); verify that the licence of every dependency is compatible with GPL-3.0
- [ ] 1.7 Write the README and the agent working rules; verify that the documented build commands run as written

## 2. Prove the KeePass library (D3)

Later groups depend on the result. If a check fails, stop and revisit D3 with the user.

- [ ] 2.1 Test that a file written with kotpass opens in `keepassxc-cli` with the same groups, fields and code, and the other way round; verify that the tests pass in CI
- [ ] 2.2 Test that opening with the stored 32-byte passphrase hash gives the same result as opening with the passphrase (D4); verify with files from kotpass and KeePassXC
- [ ] 2.3 Test which data is lost when kotpass reads and saves a file from KeePassXC with history, recycle bin, attachments and custom fields; verify that the findings are recorded in design.md
- [ ] 2.4 Measure opening time and memory use with Argon2id at 64 MiB and more (device); verify that the chosen values, about one second, are recorded in design.md

## 3. Codes and `otpauth` (`:domain`)

- [ ] 3.1 Tests, then code generation; verify against all test vectors of RFC 6238 and RFC 4226
- [ ] 3.2 Tests, then Base32 decoding that accepts spaces, lower case and missing padding; verify that invalid input is rejected
- [ ] 3.3 Tests, then reading and writing `otpauth://totp/` URIs with defaults, special characters and unsupported types; verify that writing and reading again gives the same entry
- [ ] 3.4 Tests, then remaining time and expiry warning per period; verify the period boundaries

## 4. Vault (`:domain`, `:vault`)

- [ ] 4.1 Define the entry and folder model and the vault port, with an in-memory fake; verify that a contract test passes against the fake
- [ ] 4.2 Tests, then the KDBX implementation with the mapping of D2; verify that it passes the same contract test and the exchange tests of 2.1
- [ ] 4.3 Tests, then creating and opening with the errors for a wrong passphrase, damaged file, unknown format and additional key; verify every scenario of the `vault` spec for these
- [ ] 4.4 Tests, then safe saving with temporary file, rename and previous copy; verify with simulated failures at every step that a complete vault remains
- [ ] 4.5 Tests, then changing the passphrase; verify that only the new one opens the file
- [ ] 4.6 Tests, then keeping entries without a supported code unchanged; verify that all their fields survive a save

## 5. App lock (`:domain`, `:app`)

- [ ] 5.1 Tests, then the lock state machine with quick unlock, attempts and automatic lock; verify a test for every pair of state and event
- [ ] 5.2 Tests, then the stored PIN data and the persistent attempt counter (D5); verify that the count survives a restart and the fifth failure deletes the stored hash
- [ ] 5.3 Implement the Keystore keys for fingerprint and PIN (D4, D5); verify with instrumented tests that wrong PINs fail and data from another key cannot be read
- [ ] 5.4 Implement the biometric prompt; verify recognition, cancelling, no enrolled fingerprint, and a newly enrolled fingerprint (device)
- [ ] 5.5 Block screenshots and the app switcher preview, and exclude the data from Android's backup; verify the merged manifest and the behaviour (device)

## 6. Design brief

- [ ] 6.1 Hand the brief of D11 and the specs to Claude Design; verify that it covers every surface and state of D11
- [ ] 6.2 Add the Cloudsync theme to `:ui` as the interim look (D10); verify that light and dark theme have the Cloudsync colour values

## 7. First usable app: setup, unlock, code list

- [ ] 7.1 Tests, then the screens for creating and opening a vault, with the passphrase reminder; verify the matching scenarios, including input from a hardware keyboard with Enter
- [ ] 7.2 Tests, then the screens for quick unlock setup and unlocking; verify the matching `app-lock` scenarios
- [ ] 7.3 Tests, then the entry list with revealing one code at a time, countdown circle, expiry warning, copying and screen reader texts; verify the `otp-codes` scenarios
- [ ] 7.4 Tests, then manual input of an entry; verify the scenarios for manual input and duplicates
- [ ] 7.5 Compare the codes of several test accounts with KeePassXC and Google Authenticator (device); verify that they are identical

## 8. Scanning and Google import

- [ ] 8.1 Tests, then the parser for the Google export and the collection of several codes (D8); verify order, repetition, foreign, missing and unsupported parts
- [ ] 8.2 Implement decoding QR codes from camera frames and images with ZXing; verify with test images, including rotated and low-contrast ones
- [ ] 8.3 Tests, then the scan screen with camera permission and image selection; verify the scenarios for scanning and images
- [ ] 8.4 Tests, then the import screens with progress, review and result; verify the scenarios of the Google import
- [ ] 8.5 Import a real export from Google Authenticator (device); verify that all codes match, and commit no real keys as test data

## 9. Organising entries

- [ ] 9.1 Tests, then sorting of folders and entries, favourites and searching in `:domain`; verify the scenarios for all of them
- [ ] 9.2 Tests, then folders and moving entries, in the vault and the screens; verify the scenarios for folders and moving
- [ ] 9.3 Tests, then the entry details with editing, link, and showing the key after unlocking again; verify the matching scenarios
- [ ] 9.4 Tests, then recycle bin, restoring and permanent deletion; verify the scenarios, and that KeePassXC shows the same recycle bin
- [ ] 9.5 Tests, then marking favourites and showing them on top, stored as a tag (D2); verify the scenarios, and that KeePassXC shows the tag
- [ ] 9.6 Tests, then the settings with the licence list, passphrase change and exporting a copy; verify that the exported file opens in KeePassXC

## 10. Merging (`:domain`)

- [ ] 10.1 Tests, then merging of entries, folders, moves, the recycle bin and deletions (D7); verify every merge scenario of the `nextcloud-sync` spec
- [ ] 10.2 Add property tests with random changes on two copies; verify that no entry is lost without a deletion record, and that both sides end up with the same content
- [ ] 10.3 Tests, then merging two vaults that were created independently; verify that all entries and folders of both exist afterwards

## 11. Nextcloud (`:nextcloud`, `:app`)

- [ ] 11.1 Tests, then address checking and Login Flow v2, based on the NextRss or NextGallery code; verify the login scenarios with a mock server
- [ ] 11.2 Tests, then reading the ETag, download, conditional upload and creating folders; verify the requests and the answers 401, 404, 412, 423 and 507 with a mock server
- [ ] 11.3 Tests, then the sync state machine of D6; verify a test for every pair of state and event
- [ ] 11.4 Tests, then keeping the previous passphrase hash until the upload with the new passphrase succeeds (D6); verify the scenarios for a passphrase changed on this phone, and that the stored hash is unreadable without the new passphrase and deleted after the upload
- [ ] 11.5 Store the app password encrypted with a Keystore key; verify with an instrumented test that it is not readable in the app's files
- [ ] 11.6 Tests, then the screens for connecting, status, conflicts at first connection, changed passphrase and disconnecting; verify the matching scenarios
- [ ] 11.7 Synchronise two devices, or a device and an emulator, with the user's Nextcloud, including offline changes on both (device); verify that all changes are on both afterwards

## 12. Apply the design

- [ ] 12.1 Apply the Claude Design handoff to all screens; verify against every state of D11 and that all UI tests still pass
- [ ] 12.2 Check font scaling, screen reader and contrast (device); verify that all functions are usable at 200 % font size

## 13. Integration checks

- [ ] 13.1 Go through the loss of a phone: open the vault on a fresh installation from Nextcloud and from an exported file, and in KeePassXC (device); verify that all codes match
- [ ] 13.2 Check logs, app storage and network traffic for keys, codes, account names and foreign servers (device); verify that none are found
- [ ] 13.3 Run a security review of vault, lock and sync; verify that every finding is fixed or accepted by the user
