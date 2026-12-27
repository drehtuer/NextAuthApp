# Design

## Context

See proposal.md for the motivation. The repository holds no code yet. These facts shape the approach:

- The user's other apps (NextAlarm, NextGallery, NextRss) are Kotlin and Compose apps for Android 17 on the Pixel 10a, built in shared container images, without Google Play Services. NextGallery's `core/nextcloud` and NextRss's `nextcloud` modules already implement Login Flow v2 on the plain JVM.
- The user's Nextcloud has a publicly trusted certificate.
- kotpass 0.13.0 (MIT, September 2025) reads and writes KDBX 4.1 with Argon2. From reading its source: it has no merge function, its group parser ignores XML elements it does not know, and it generates a new key-derivation salt on every save. None of this has been run on the phone yet.
- KeePassXC and KeePassDX read codes from an entry's `otp` field, which holds an `otpauth://` URI.

## Goals / Non-Goals

**Goals:**

- No home-made encryption or file format.
- No failure or conflict may lose an entry. A lost entry can lock the user out of an account.
- The vault stays usable without this app, through any KDBX 4 app and the passphrase.
- Everything except the Android-specific parts can be tested on the JVM and reused by a later desktop app.

**Non-Goals:**

- Preserving data this app does not use in databases from other apps. Only the app's own file is supported.
- Synchronising in the background while the vault is locked.
- Protecting against a compromised operating system while the vault is open.

## Decisions

### D1: Kotlin and Compose Multiplatform, Android as the only product

| Module | Type | Content |
|---|---|---|
| `:domain` | Kotlin/JVM | Codes, `otpauth` and Google export parsing, sorting, searching, lock and sync state machines, merging, ports |
| `:vault` | Kotlin/JVM | KDBX reading and writing with kotpass, mapping to the domain model |
| `:nextcloud` | Kotlin/JVM | Login Flow v2 and WebDAV with OkHttp |
| `:ui` | Compose Multiplatform, targets Android and JVM | Screens, theme |
| `:app` | Android | Keystore, biometrics, camera, storage, wiring |

Android and desktop both run plain JVM modules, so the logic needs no multiplatform setup. The JVM target of `:ui` is compiled in CI but not shipped; it stops Android-only code from creeping in.

Dependencies are wired by constructor in `:app`. Hilt, used in the other apps, is Android-only.

*Alternatives:* Flutter or a Rust core would mean a new language and no reuse. Android-only Compose would make a desktop app a rewrite of the UI.

### D2: A KeePass file is the only store for entries

There is no database next to it. An entry maps to KDBX like this:

| App | KDBX |
|---|---|
| Folder | Group |
| Provider | `Title` |
| Account | `UserName` |
| Provider link | `URL` |
| Key and parameters | `otp`, protected, as an `otpauth://totp/` URI |
| Note | `Notes` |
| Favourite | The tag `Favorite` |
| Deleted entry | Moved to the KeePass recycle bin group |

The sort order is a setting of each phone and not part of the vault.

Fields and groups that the app does not show are kept as far as the library reads them.

*Alternatives:* An own encrypted format, or SQLite with SQLCipher, would need its own review and could not be opened elsewhere.

### D3: kotpass, behind an interface and proven first

`:vault` hides kotpass behind a port of `:domain`, so it can be patched, forked or replaced. The first task group tests it on the Pixel 10a before anything is built on it: opening time, memory use, and exchange with KeePassXC. If it fails, D3 is revisited before continuing.

What kotpass 0.13.0 loses when it reads and saves a file from KeePassXC 2.7.10 (task 2.3; a test compares the whole content):

- Spaces and line breaks at the start and end of values that are not protected, for example of a note. A value of only spaces becomes empty. Protected values, such as `otp` and passwords, are not affected.
- Auto-type associations without a keystroke sequence.

Everything else in the file is kept: folders, history, recycle bin, deletion records, attachments, custom fields, icons, colours, tags, times, custom data and settings. By its source, kotpass also drops XML elements it does not know, which KeePassXC does not write. The app uses none of the lost data, so this is accepted.

New files use KDBX 4.1 with Argon2id, 64 MiB of memory, 2 iterations and a parallelism of 2 (the default of kotpass). Opening then takes about one second on the Pixel 10a. Measured there with a debug build and an otherwise empty vault (task 2.4), median of three:

| Memory | Iterations | Time to open |
|---|---|---|
| 64 MiB | 1 | 0.52 s |
| **64 MiB** | **2** | **0.98 s** |
| 64 MiB | 4 | 1.90 s |
| 128 MiB | 1 | 1.14 s |
| 128 MiB | 2 | 2.09 s |

kotpass derives the key on the app's heap, which Android limits to 256 MiB on this phone. With 64 MiB, the heap held between 70 and 140 MiB, because the memory of the previous run is not always freed yet. With 128 MiB, it reached the limit. Therefore 64 MiB is the choice, although 128 MiB with 1 iteration takes about as long.

This also limits the files the app can open. If a vault that another app saved needs more memory than the app can get, about 200 MiB on this phone, the app says so. The app checks the header against its checksum before it derives the key, because kotpass does so only afterwards: with a damaged number of iterations, opening would never end.

This check is only possible for KDBX 4. A KDBX 3 file has no checksum of its header, so its number of rounds can be damaged without notice.

The checksum needs no passphrase. Someone who can write to the server could therefore ask for an endless derivation on purpose, which cannot be stopped and would block saving and unlocking (security review, task 13.3). The app refuses every file that needs more than about half a minute on the phone: more than 4096 MiB times iterations for Argon2 (a new vault has 128), or more than 200 million rounds for AES. This also rejects intact files with such settings, and the app says so. The usual settings of other KeePass apps, about a second on a computer, are far below.

A vault from another app keeps its settings unless they are weaker than those of a new vault (security review, task 13.3). When the app saves it, Argon2 then gets at least 64 MiB and at least as much work as before and as a new vault has, and AES is replaced by Argon2id. Until its first change, the file stays as it is, except for one that is older than KDBX 4: it has no checksum of its header, so it is converted as soon as the phone stores it (architecture check, task 13.4).

A KDBX file does not say that it needs a key file or hardware key: it looks the same as one with a wrong passphrase. For a file that was not opened on this phone before, the message is therefore "Wrong passphrase, or the file also needs a key file or hardware key". A vault that was already opened here is known to need only the passphrase, so unlocking it says only that the passphrase is wrong.

### D4: The passphrase encrypts the file, the Keystore only stores access to it

```
 first time    passphrase --> hash --> opens auth.kdbx
                               |
                               +--> encrypted with a Keystore key, stored on the phone

 afterwards    fingerprint or PIN --> Keystore key --> hash --> opens auth.kdbx
```

The app stores the 32-byte hash KeePass derives from the passphrase, never the passphrase itself. A random access key sits between the Keystore and the hash (D14). kotpass 0.13.0 has no function that takes this hash, but passing the 32 bytes as key file content without a passphrase gives the same key. Tests with files from kotpass and KeePassXC confirm this in both directions (task 2.2). kotpass overwrites the array it is given, so it gets a copy. The hash still opens the file, so it is treated as secret.

A Keystore key cannot leave the phone. The passphrase is therefore the only way in on a new phone, and the app says so when the vault is created.

### D5: One quick unlock method at a time

The user picks fingerprint, PIN, or none. The passphrase always works.

- **Fingerprint:** a Keystore key that requires strong biometric authentication for each use and becomes invalid when a new biometric is enrolled. The hardware enforces this.
- **PIN:** at least 6 digits. The key that encrypts the access key (D14) is derived from the PIN and from a Keystore HMAC key, so guesses can only be made on this phone, and only while it is unlocked. The app counts failures persistently, and after 5 it deletes the stored hash and asks for the passphrase.

The PIN is weaker, because the app and not the hardware enforces its limit. It exists for phones without a biometric sensor and for users who do not want biometrics.

*Alternative:* PIN as a fallback for the fingerprint. This would lower the protection of everyone who uses the fingerprint to that of the PIN.

### D6: Synchronise the whole file, conditionally

The app keeps a local copy, and the ETag and SHA-256 of the last synchronised version. There are unsent changes if the SHA-256 of the local copy differs (D15). It synchronises after unlocking, after each change, and on request.

| Remote changed | Local changed | Action |
|---|---|---|
| no | no | Nothing |
| no | yes | Upload with `If-Match` |
| yes | no | Download, merge. Usually this gives the version of the server, which replaces the local copy |
| yes | yes | Download, merge, upload with `If-Match` |

The app also merges without local changes (security review, task 13.3): somebody with access to the server can put back an old version, which would otherwise silently remove the entries added since from every phone. With the merge, the phone keeps them and uploads them again. The price is that an entry comes back if another app deleted it without writing the usual deletion record.

If the server refuses the upload because the file changed again (412), the cycle restarts, at most three times. If the file is locked by another upload (423), the app waits briefly and then does the same, and both answers count towards the three times. Nothing can be overwritten, because every upload is conditional. If the file is still locked after that, synchronisation fails with this reason, and the changes stay on the phone until the next one. The first upload uses `If-None-Match: *`, so that it can never replace an existing vault.

Tested with Nextcloud 35.0.4 and local storage, the official container image (task 2.5):

| Request | Answer |
|---|---|
| `PUT` with `If-None-Match: *`, no file there | 201 |
| `PUT` with `If-None-Match: *`, file exists | 412, file unchanged |
| `PUT` with the current ETag in `If-Match` | 204 |
| `PUT` with an outdated ETag in `If-Match` | 412, file unchanged |
| `PUT` with `If-Match`, file was deleted | 412, no file created |
| `PUT` into a folder that does not exist | 404 |
| Two `PUT` at the same moment with the same current ETag | One 204, the other 412 or 423 |
| `GET` with the current ETag in `If-None-Match` | 304 |
| `MKCOL`, folder exists | 405 |

- Every successful upload returned the new ETag, for new and for replaced files, in both `ETag` and `OC-ETag`.
- For files on local storage, Nextcloud computes the ETag from the modification time in seconds, the size and the file's place on the disk, not from the content. Two uploads within the same second often had the same ETag, although their content differed.

Another device that read the first of two such versions would not notice the second and could overwrite it. Before an upload, the app therefore waits until the version on the server is at least one second old, by the server's `Last-Modified` and `Date`. If the server did not send them, as after an upload, the second counts from its answer. Every version then has its own ETag. This cannot protect against another program that replaces the file twice within a second.

*Alternatives:* Downloading the file again after each upload, which costs more traffic and only notices the loss afterwards. Accepting the risk.

If the passphrase was changed on this phone, the file on the server still needs the previous one. The app therefore keeps the hash that opens the last synchronised version also after an upload with the new passphrase succeeded, for the last three changes. An old version that is put back on the server is thus recognised by its passphrase, is merged, and gets the current passphrase again. Without this, the app would ask for the old, perhaps leaked passphrase and return to it. For the same reason, a passphrase from before cannot be chosen again. The hash is stored encrypted with AES-GCM under a key derived from the new hash with HKDF. This way it is available after every kind of unlock, also without quick unlock, and is never readable without the new passphrase. If the remote file opens with neither hash, the passphrase was changed on another device, and the app asks for it.

If the remote file is missing although it was synchronised before, the app asks instead of uploading or deleting anything.

Local files are written to a temporary file, flushed, and renamed. The previous version is kept as a second copy. If it has to replace a damaged vault, the app first forgets which version was synchronised last. The older copy would otherwise look like an unsent change and replace the newer version on the server; without that version, both are merged.

*Alternatives:* Uploading without a condition loses changes. One file per entry would reveal the number of entries and break compatibility.

### D7: Merge by entry, in favour of keeping data

Merging follows the KeePass approach and is a pure function in `:domain`:

- Entries and groups are matched by UUID.
- If both sides have an entry, the one modified later wins. The other becomes part of its history.
- The folder of an entry is decided separately, by the time it was last moved.
- Moving an entry to the recycle bin, by itself or with its folder, wins only if it is later than the last modification on the other side. Otherwise the entry returns to its folder from the other side, or to the top level if that folder is in the recycle bin or gone. Its move time becomes the time of that modification, so that both sides reach the same result.
- A permanent deletion wins only if it is later than the last modification on the other side.
- For both rules, moving an entry to another folder counts as a modification. An entry that was moved into a folder after the other side had recycled it is therefore not lost with it.
- Two versions of an entry are the same if their time and everything the app knows of them are the same. What the app does not interpret is then taken from the server, because the app never changes it.
- An entry that exists on one side only, without a deletion record, is kept.
- If the folder moves of both sides together would put a folder inside itself, the oldest of these moves is undone.
- Of two recycle bins, which only vaults created independently have, the one set up last is kept and takes in the content of the other.

### D8: Scanning without Google Play Services

CameraX delivers the frames and ZXing decodes them. The app highlights the codes in the picture, and the user taps the one to use, so nothing is added by accident and it is clear which one is meant if there are several. Images are chosen with the system photo picker, which needs no storage permission. The Google export format is unofficial but stable in practice; Aegis publishes a schema for it.

### D9: Network and data protection

- HTTPS only, with the system's certificate checks.
- The Nextcloud app password is encrypted with a Keystore key.
- Android's own cloud backup and device transfer are disabled for the app's data.
- No secret, code, account name or `otpauth` URI is ever logged.
- Only one code is visible at a time, so someone looking over the user's shoulder sees no more than necessary.
- No icons or links are looked up online, because that would reveal which providers the user has.

### D10: Visual design from Claude Design

The design is delivered as a handoff based on [Cloudsync](https://claude.ai/artifact/X3aFsDXLL1qTFopup2nsA4), as for the other Next apps. Until then the screens use the plain Cloudsync theme (Material 3, neutral greys, blue accent, light and dark, no wallpaper colours), so building does not wait for it.

The handoff is in [handoff/](handoff/README.md). It has the decisions, sizes, wording and spoken labels, the icons and the app icon. Task 12.1 applies it to the screens.

### D11: Screen brief for Claude Design

Only the phone is designed now. A desktop version may follow, so the design should not rule out wide windows.

The complete handover for Claude Design, with every state, is `docs/design-handover.adoc`.

| Surface | Elements and states |
|---|---|
| App icon | Launcher icon, themed icon |
| First start | Create a vault, open one from Nextcloud, open one from a file |
| Create vault | Passphrase twice, too short, not matching, advice on where to keep it, confirmation that it is stored elsewhere |
| Quick unlock setup | Fingerprint, PIN, none; no fingerprint enrolled; PIN entry and repeat |
| Unlock | Fingerprint prompt, PIN with remaining attempts, passphrase, wrong input, opening (about one second), why the passphrase is needed again, remove the vault with warning and confirmation |
| Entry list | Favourites, folders, entries without code, one revealed code with countdown circle and copy action, about to expire, copied, empty vault, sync status |
| Search | Input, results with their folder, no results |
| Folder | Content in the chosen order, favourites marked but not moved, empty, create, rename, delete, move entries |
| Sorting | Criterion and direction, separately for folders and entries |
| Add entry | Choice of scan, image, manual, Google import |
| Scan | Viewfinder, highlighted codes, camera denied, not a usable code, unsupported type |
| Manual entry | Provider, account, key, link, folder; advanced: algorithm, digits, period; invalid key |
| Duplicate | Keep both or cancel |
| Google import | Progress over several codes, codes missing, review with selection, duplicates, unsupported entries, result |
| Entry details | Edit, favourite, open link, show key and QR code after unlocking again, delete |
| Recycle bin | List, restore, delete permanently, empty |
| Nextcloud connection | Server address, waiting for the browser, errors, file location, existing vault found |
| Sync | Up to date, running, changes waiting, offline, failed, signed out, remote file missing, passphrase changed elsewhere |
| Settings | Quick unlock, auto-lock time, change passphrase, export a copy, Nextcloud account, version, licences |

Points for the designer:

- Only one code is visible at a time, together with its countdown circle. Revealing, copying and hiding must be easy to tell apart, and the list must not jump when a code appears.
- A favourite appears twice: in the favourites area, with its folder, and at its regular place. Revealing its code in one place does not reveal it in the other.
- "About to expire" must not depend on colour alone.
- Codes need digits of equal width and visible grouping, such as `123 456`.

### D12: Licence

The project is licensed under GPL-3.0, like the other Next apps. The planned libraries use the MIT licence (kotpass) or Apache-2.0 (OkHttp, ZXing, AndroidX, Compose Multiplatform); both can be used in a GPL-3.0 project. The app lists all licences in its settings.

### D13: Testing

Tests come first and run on the JVM wherever possible. Code generation is checked against the test vectors of RFC 6238 and RFC 4226. The lock and sync state machines have a test for every pair of state and event. CI exchanges vault files with `keepassxc-cli` in both directions. Keystore, biometrics and camera are tested on the Pixel 10a.

### D14: A random access key between quick unlock and the passphrase hash

Fingerprint and PIN protect a random access key, and this key encrypts the hash. The access key is also stored encrypted under a key derived from the hash. Without it, changing the passphrase, or entering the passphrase after five wrong PINs, would need the fingerprint or the PIN again to store the new hash, because the Keystore key asks for a fingerprint for encrypting too.

*Alternative:* A Keystore key pair, whose public half encrypts without a fingerprint. It covers only the fingerprint, and the PIN would need a second mechanism.

### D15: Unsent changes are recognised by comparing content

A stored flag can disagree with the file when the app ends between writing the two. The SHA-256 of the file cannot.

### D16: One owner for the open vault

All changes, also those of a merge, go through one session object, one after the other. Otherwise an edit made during a synchronisation could be overwritten by its result.

*Alternative:* Locking the vault for edits while synchronising. It would delay the user on a slow server.

### D17: The domain model carries all data of the file

Merging in `:domain` needs history, times and deletion records, and must not lose fields the app does not show. The model therefore contains them, the unknown ones as opaque parts.

*Alternative:* Merging kotpass objects in `:vault`. The most critical logic would then depend on a library that D3 wants to be replaceable.

### D18: First connection never replaces the phone's vault

If both sides have a vault, the app offers only merging or another path, because replacing could lose entries that exist only on the phone. The merged vault takes the server's passphrase: other devices already use it, and D6 has the same rule for a passphrase changed on another device.

*Alternatives:* Replacing after a warning. Keeping the phone's passphrase, which would make every other device ask for it.

### D19: The vault can be removed on the unlock screen

Without the passphrase and quick unlock, the app would otherwise be stuck on the unlock screen until the user clears its data in Android. Removing asks for no secret, because whoever holds the unlocked phone could uninstall the app as well. The vault on the server is never touched.

*Alternative:* Leaving it to Android's settings. It works, but gives no warning about unsent changes and does not revoke the access on the server.

## Architecture

The implementation must follow `docs/architecture.adoc`. A deviation is raised with the user first. The document is new; all its sections belong to this change:

- Building blocks, Ports: the modules of D1, their dependencies and the interfaces between them
- Vault model, Vault session: content of the model, and who may change it
- Lock, Access to the vault: the lock state machine, and the keys behind each way to unlock
- Merge: the properties synchronisation relies on
- Synchronisation, Connecting: their state machines and the order of the steps
- Screens: the navigation as one state machine
- Nextcloud: the WebDAV requests
- Stored data: what is on the phone outside the vault

The check after the implementation (task 13.4) changed the document in these places, because the code is right there:

- No request follows a redirect, not only those that change something. A redirect could send the app password to another place, and the login already tells the server's real address.
- Exporting is no operation of `VaultFiles`: a copy is what `VaultStore` reads. The cipher for the app password is a part of `:app`, because `:domain` never uses it.
- The navigation can start with a login in progress, and a renewed login that cannot be stored leads to choosing the path. Both were missing in the diagrams.
- Connecting a phone that has a vault starts no cycle, because uploading or merging has just made both sides equal.
- The stored files name the version of their format, which later versions of the app rely on.

Two rules came from the security review (task 13.3):

- Changing the quick unlock method needs unlocking again. Otherwise, whoever holds the unlocked phone for a moment could give themselves a lasting way in.
- Requests have time limits: 20 seconds, and two minutes for the vault, whose size is limited to 32 MiB. A server that sends a little from time to time would otherwise block synchronisation for ever.

## Risks / Trade-offs

- [kotpass is unmaintained or has a defect] → Interface (D3), early test on the phone, exchange tests with KeePassXC in CI. The MIT licence permits a fork.
- [Someone with the unlocked phone removes the vault] → Possible without this function too, by uninstalling the app. The copy on Nextcloud stays.
- [The user loses the passphrase and the phone] → Nothing can open the vault. Creating a vault requires confirming that the passphrase is stored elsewhere.
- [Nextcloud's login needs a code from this app, and the phone is lost] → The app suggests keeping Nextcloud's recovery codes, and can export a copy of the vault.
- [One leaked password database reveals this vault's passphrase] → The app cannot prevent it. It advises keeping the passphrase apart from other passwords. See Open Questions.
- [Wrong clock on a device makes the merge pick the older change] → The losing version stays in the entry's history.
- [Someone with access to the server puts back an old version of the file] → Not reported, but merged, so that no phone loses an entry or returns to an old passphrase it knows (D6). A phone that never had the old passphrase would ask for it.
- [The PIN is guessed] → Five attempts, tied to this phone's hardware (D5).
- [Secrets stay in memory after locking] → Accepted. The app drops its references when it locks, but overwrites nothing: Compose, kotpass and the JVM keep copies that it cannot reach. Reading the memory of a release build needs a phone whose protection is already broken.
- [Guava 33.2.1, which CameraX 1.7.0 brings along, has the known vulnerability CVE-2026-102554 in its deserialisation] → Accepted until CameraX brings a newer one. The app deserialises no Java objects, so nothing reaches that code.
- [A debug build runs on the phone] → Everyone with access to the debugging interface can read its files and memory. For real use there is a release build, signed with the key that all of the user's apps share (README.adoc). It is in the Actions secrets of their repositories, so everyone who can push to one of them could sign an update of this app.
- [A file asks for an endless key derivation] → Refused before it starts (D3). A file just below the limit still blocks the app for about half a minute after each synchronisation.
- [Google changes its export format] → Unknown data is reported, not guessed.

## Open Questions

- **Is a YubiKey integrated, and how?** The user has ordered a YubiKey C (5 series) and has no experience with it yet. Decide after trying it. This change works without one in any case, because the user does not always carry the key. The options so far:
  - *Recovery file, no app code:* the passphrase is kept in a separate KeePass file protected by a password and the YubiKey (challenge-response in KeePassXC). The user types it into the phone.
  - *Typed by the key, no app code:* one part is remembered, the YubiKey types the rest over USB-C. The key needs only a touch for this, no PIN, so the remembered part is required.
  - *Part of the vault's encryption:* the strongest link, but the vault then opens only with the key, and with kotpass every save needs it again, because the salt changes each time. This conflicts with using the app without the key, unless a way around it is found.
  - *A PIN-protected YubiKey function that releases the passphrase:* needs its own code in the app, and other KeePass apps could not use it.
  - *Not at all.*

  The first two need nothing beyond the keyboard input that the `vault` spec already requires. The others would be a separate change.
