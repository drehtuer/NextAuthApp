# Design handoff: NextAuth on Cloudsync

The visual design for tasks 6.1 and 12.1. It answers [the design handover](../../../../docs/design-handover.adoc).

- **Mock-ups:** the [NextAuth screens](https://claude.ai/artifact/4ooBEPcEZaCoQpdvL41RJ1) canvas has a clickable prototype and every state, light on the left and dark on the right. Each frame is named after the ID of its state; `LIST-2b` shows codes with 7 and 8 digits. The page "Large text" shows EntryList, Unlock and CreateVault at a font size of 200 %.
- **Design system:** [Cloudsync](https://claude.ai/artifact/X3aFsDXLL1qTFopup2nsA4), in the form that NextAlarm and NextGallery use. Additions to the values of the handover are marked as *new*.
- **Files:** [`res/`](res/) holds the icons and the app icon as Android vector drawables, [`svg/`](svg/) the app icon as SVG.

The canvas is private to its owner until it is shared. Where it and this document disagree, this document wins. This applies to the icons: the frames show simple line drawings of them, and the drawables here are what counts.

## Answers to the questions of the handover

| Question | Decision | Reason |
| --- | --- | --- |
| Reveal, copy, hide | Tap an entry to show its code, tap "Copy" next to it, tap the entry again to hide it. 2 taps from the unlocked app to a copied code. | "Copy" is the only filled button in the list, so it cannot be confused with the two others. |
| Where the code appears | In the row itself, which keeps its height. The circle takes the place of the letter, the name moves into the small line, and the code takes the place of the name. | Nothing below moves, also at 200 %. |
| "About to expire" | The circle shows the remaining seconds as a number, and the line says "new code in {seconds} s". The row also changes to `secondaryContainer`. | Number and words work without colour. |
| Favourites, folders, entries | Folders are tiles in two columns with a folder icon and a number. Entries are rows with a letter in a circle. A favourite has a filled star after its name; in the area "Favourites" its second line also names the folder. | The star at both places and the folder show that it is the same entry. |
| Adding, searching, sorting, locking, sync status | Top bar: sync status, search, lock, and the menu "More" with sort, select, new folder, recycle bin and settings. "Add" is a button at the bottom right. | What is needed often is one tap away and near the thumb. |
| Entering the PIN | With keys in the app. | They are always at the same place, and no keyboard app sees the PIN. |
| "Remove the vault" | Behind "Forgot your passphrase?" on Unlock. | People in trouble look for this, and nobody taps it to unlock. |
| Passphrase warning | One coloured box with a title and two short sentences, and a tick for "I have stored it outside this phone". | The title alone says what matters. |
| CONNECT-9 | A list with both passphrases: a check mark for the one of Nextcloud, a cross for the one of this phone. | The result is visible without reading a paragraph. |

## Theme

The colours are those of the table "Cloudsync values" in the handover, which `Colors.kt` already has. There is no dynamic colour. Three additions:

| Name | Light | Dark | Used for |
| --- | --- | --- | --- |
| `onSyncOkContainer`, *new* | `#0B3D1E` | `#C8EFD2` | text on `sync-ok-container` |
| `onSyncOfflineContainer`, *new* | `#1B1B1B` | `#E6E6E6` | text on `sync-offline-container` |
| scrim behind dialogs and sheets | black, 50 % | black, 50 % | |

| Typography slot | Size / line height in sp | Weight | Used for |
| --- | --- | --- | --- |
| `headlineLarge`, *new* | 32 / 40 | 400 | titles of FirstStart and of the first QuickUnlockSetup |
| `headlineMedium`, *new* | 28 / 36 | 400 | titles of Unlock, Connect and GoogleImport; digits of the PIN keys |
| `titleLarge`, *changed* | 22 / 28 | 400 | top bar, dialogs, sheets, empty screens |
| `titleMedium` | 18 / 24 | 500 | "Opening your vault…", "2 of 3 codes read" |
| `bodyLarge` | 16 / 24 | 400 | rows, fields; 500 for titles in banners |
| `bodyMedium` | 14 / 20 | 400 | second lines, explanations, banners |
| `labelLarge` | 14 / 20 | 500 | buttons, section titles |
| `labelMedium` | 12 / 16 | 500 | small line of a revealed entry; 400 for field labels, hints and errors |
| `code`, *new*, no Material slot | 26 / 28 | 500 | the code, with tabular figures (`tnum`) |

`titleLarge` changes from 18 / 24 because the top bars of NextAlarm and NextGallery use 22 / 28.

| Shape slot | Radius | Used for |
| --- | --- | --- |
| `small` | 8 dp | fields, snackbar |
| `medium` | 12 dp | menu |
| `large`, *changed* | 16 dp | groups of rows, folder tiles, banners, "Add" |
| `extraLarge` | 28 dp | dialogs, top of sheets, large cards, camera picture |
| full | round | buttons, search field, PIN keys |

`large` changes from 28 dp, and cards and banners from 12 to 16 dp, as in NextAlarm and NextGallery. Spacing is on a grid of 4 dp, with 16 dp at the sides of a screen and 24 dp on FirstStart and Unlock.

*Contrast, calculated for light and dark:* text at least 4.5:1 on every surface it is used on, icons and the edges of controls at least 3:1.

## Icons

Material Symbols Rounded, weight 400, 24 dp, white, under the Apache License 2.0. They get their colour from the `tint` of the `Icon` that shows them. They use a plain colour value and no reference to an Android resource, so they also work as resources of Compose Multiplatform in `:ui`. Only copy the ones that are used, so that lint does not report the others.

| Drawable | Material Symbol | Used for |
| --- | --- | --- |
| `ic_back` | `arrow_back` | Back |
| `ic_chevron_right` | `chevron_right` | Rows that open a screen |
| `ic_expand` | `expand_more` | Choice of a folder, advanced settings |
| `ic_close` | `close` | Editing, key, selecting, search; "Disconnect" |
| `ic_check` | `check` | Copied, selected, PIN, success |
| `ic_add` | `add` | "Add", "New folder" when moving |
| `ic_more` | `more_vert` | Menu "More", details of an entry |
| `ic_search` | `search` | Search |
| `ic_lock` | `lock` | Lock now |
| `ic_settings` | `tune` | Settings, sliders as in NextAlarm |
| `ic_sort` | `swap_vert` | Sort |
| `ic_select` | `checklist` | Select entries, select all |
| `ic_star` | `star` | Section "Favourites" |
| `ic_star_filled` | `star`, filled | A favourite |
| `ic_folder` | `folder` | Folder |
| `ic_folder_new` | `create_new_folder` | "New folder" in the menu |
| `ic_move` | `drive_file_move` | Move to a folder |
| `ic_top_level` | `home` | Top level when moving |
| `ic_delete` | `delete` | Delete, recycle bin, remove the vault |
| `ic_restore` | `restore_from_trash` | Restore from the recycle bin |
| `ic_edit` | `edit` | Edit |
| `ic_copy` | `content_copy` | Copy a code or a key |
| `ic_open_link` | `open_in_new` | Open the website, log in with the browser |
| `ic_key` | `key` | Passphrase, key of an entry |
| `ic_visible` | `visibility` | Show the passphrase |
| `ic_hidden` | `visibility_off` | Hide the passphrase |
| `ic_fingerprint` | `fingerprint` | Fingerprint |
| `ic_pin` | `pin` | PIN |
| `ic_backspace` | `backspace` | Delete the last digit |
| `ic_scan` | `qr_code_scanner` | Scan a QR code |
| `ic_image` | `image` | Choose an image |
| `ic_keyboard` | `keyboard` | Type the key |
| `ic_phone` | `smartphone` | Import from Google Authenticator |
| `ic_file` | `draft` | KeePass file |
| `ic_export` | `download` | Export a copy |
| `ic_licences` | `description` | Licences |
| `ic_info` | `info` | Information, version |
| `ic_warning` | `warning` | Warnings and failures in banners |
| `ic_error` | `error` | Problem of a field, entry that cannot be imported |
| `ic_login` | `login` | Login expired, sign in again |
| `ic_cloud` | `cloud` | Nextcloud, and the status: none connected |
| `ic_sync_ok` | `cloud_done` | Status: synced |
| `ic_sync` | `sync` | Status: syncing; "Synchronise now" |
| `ic_sync_waiting` | `cloud_upload` | Status: changes waiting; "Upload it again" |
| `ic_sync_offline` | `cloud_off` | Status: offline |
| `ic_sync_failed` | `sync_problem` | Status: failed |
| `ic_sync_signed_out` | `account_circle` | Status: signed out |
| `ic_sync_question` | `cloud_alert` | Status: file missing, or new passphrase needed |

## Components

Every touch target is at least 48 dp. Heights are minimums; with a larger font everything grows.

| Part | Specification |
| --- | --- |
| Top bar | 64 dp on `surface`: back, title in `titleLarge`, up to 4 icon buttons in `onSurfaceVariant`. While editing or showing a key, `ic_close` replaces back. |
| Section title | `labelLarge` in `primary`, 8 dp above its content, 16 dp between sections. |
| Group of rows | `surfaceContainer`, `large`. Between rows a line of 1 dp in `outlineVariant` that begins below the text: 72 dp from the edge after a circle, 56 dp after an icon. |
| Entry | 72 dp. Circle of 40 dp in `surfaceVariant` with the first letter in `onSurfaceVariant`, 16 dp, provider in `bodyLarge` with the star at 16 dp in `secondary`, account in `bodyMedium` `onSurfaceVariant`. At the right `ic_more`, which opens EntryDetails. Names are cut off with "…" after one line. |
| Entry with its code | The same 72 dp in `primaryContainer`, text in `onPrimaryContainer`. Circle of 40 dp, stroke 5 dp, track at 25 %, emptying clockwise from the top. "{provider}, {account}" in `labelMedium`, the code in `code`. "Copy" with `ic_copy`: 48 dp, filled with `onPrimaryContainer`, text in `primaryContainer`. The menu is hidden meanwhile. |
| About to expire | As above in `secondaryContainer` and `onSecondaryContainer`, with the seconds in the circle in 16 sp bold. |
| Copied | The button shows `ic_check` and "Copied" for 2 seconds. No snackbar. |
| Folder tile | 56 dp, `large`, `surfaceContainer`, 8 dp apart, two in a row. `ic_folder` in `primary`, name, number of entries. |
| "Add" | 56 dp, `large`, `primaryContainer`, `ic_add` and text, 16 dp from the edges. The list has 104 dp of space below. It opens a sheet with the four ways. |
| Selecting | Starts with "Select entries" in the menu or a long press on an entry. The bar gets `primaryContainer` with `ic_close`, "{number} selected", move, delete and select all. Selected: `primaryContainer` and a check mark on `primary`. Not selected: an empty ring. |
| Sync status | One icon in the top bar, see [Icons](#icons). `onSurfaceVariant` as long as nothing has to be done, `primary` while running, `error` for failed, signed out, file missing and new passphrase. A tap opens a sheet with a box, the account and one action. Settings shows the same in words. |
| Buttons | 48 dp, round, padding 24 dp. One filled button per screen; then tonal (`primaryContainer`), outlined, text. What deletes or discards for good is filled in `error`. On forms and wizards the main button is at the bottom over the full width. |
| Disabled button | `surfaceContainerHigh`, text in `onSurfaceVariant`. Only while a required field is empty; all other problems are reported after the tap. |
| Field | 56 dp, `small`, edge 1 dp in `outline`, label inside at the top. Focused 2 dp in `primary`, with a problem 2 dp in `error` and the message below with `ic_error` at 16 dp. Messages appear after the button was tapped and disappear when the value is changed. |
| Passphrase field | With `ic_visible` or `ic_hidden` at the right. Accepts pasted text; Enter is the main button. |
| Tick | Box of 20 dp with a round of 4 dp and an edge of 2 dp in `onSurfaceVariant`, filled in `primary` with `ic_check` when set. The whole row is the target. |
| Choice of a few | Segmented buttons, 48 dp, selected in `primaryContainer`: algorithm, digits, lock time, sorting. |
| PIN keys | 3 × 4, 72 dp high, 10 dp apart, `surfaceContainer`. Below left delete, below right `ic_check`, which is filled in `primary` from 6 digits on. The PIN is only checked after a tap on it, because a PIN can be longer than 6 digits. |
| PIN dots | 14 dp, at least 6 of them, one more for each digit after the sixth. |
| Banner | `large`, padding 16 dp, icon, title in `bodyLarge` 500, text in `bodyMedium`, and an outlined button if there is something to do. `errorContainer` for failures, `secondaryContainer` for what can be lost, `primaryContainer` for information, `sync-ok-container` for success. |
| Large card | `extraLarge`, `surfaceContainer`, padding 24 dp: icon at 40 dp, title in `titleLarge`, text, and a button. For empty and finished screens. |
| Dialog | `surfaceContainerHigh`, `extraLarge`, buttons at the right, the safe one first. |
| Sheet | `surfaceContainerHigh`, `extraLarge` at the top, with a handle. For adding, moving, sorting and the sync status. |
| Camera picture | Square, `extraLarge`. Each QR code gets a frame of 4 dp in `#99CBFF` and the label "Tap to use" below it. The frame follows the code. |
| Snackbar | `inverseSurface`, `small`, above "Add". Only for SCAN-6. |
| QR code of a key | Black on white in both themes, with a white margin. |

*Large fonts:* folder tiles are one below the other, "Copy" shows only its icon, the app icon on Unlock is left out, buttons in a row wrap and end at the same edge, and all screens scroll. The small line of a code that is about to change begins with the seconds: "New code in 5 s, GitHub". The sheet to add an entry opens in full. Icons and circles keep their size.

*Animation:* the circle empties evenly, `ic_sync` turns slowly while running. Without animations in Android's settings, `ic_sync` stands still. Everything else uses Material's defaults.

## Wording

`{…}` stands for a value. "…" at the end means that something is running. CREATE-2, LIST-7, LIST-8, LIST-10 and LIST-11 have no texts of their own, and those of LIST-12 are the [spoken labels](#spoken-labels) of the sync status.

A number of one uses the singular, such as "1 entry" and "1 change is waiting".

### FirstStart, CreateVault and OpenVault

| State | Text |
| --- | --- |
| START-1 | "Your login codes, in a file you own" / "NextAuth keeps your codes in one encrypted KeePass file. It works offline, and a copy can live on your own Nextcloud." / "Create a new vault" / "Open one from Nextcloud" / "Open a KeePass file" |
| START-2, server not reached | "The vault is removed" / "Your Nextcloud could not be reached, so NextAuth still has access there. Revoke it in Nextcloud under Settings, Security, Devices & sessions." |
| CREATE-1 | "Create a vault" / "Nobody can reset this passphrase" / "Without it, your codes are lost. Write it down or store it outside this phone, apart from your other passwords." / "Passphrase" / "At least 12 characters. Four random words work well." / "Repeat the passphrase" / "I have stored it outside this phone" / "Create the vault" |
| CREATE-4 | "Creating your vault…" / "This takes about a second." |
| CREATE-5, OPEN-5 | "The vault was not saved" / the reason, see [Problems](#problems) / "Try again" |
| OPEN-1 | "Open a KeePass file" / {file} / "From this phone. The original stays unchanged." / "Passphrase of this file" / "Choose another file" / "Open" |
| OPEN-2 | "Opening the vault…" / "Files from other apps can take a few seconds." |
| OPEN-4 | Title and text of the reason, see [Problems](#problems) / "Choose another file" |

### QuickUnlockSetup

| State | Text |
| --- | --- |
| QUICK-1 | "How do you want to unlock?" / "For this phone only. Your passphrase always works too." / "Fingerprint" / "Fast and safe." / "PIN" / "At least 6 digits. Weaker than the fingerprint: someone could watch you type it." / "Passphrase only" / "Type the whole passphrase each time." / "Use the fingerprint", "Choose a PIN" or "Use only the passphrase" |
| QUICK-2 | "Quick unlock" / "Choose how to open the app on this phone." / "Active now." after the text of the active one |
| QUICK-4 | "Choose a PIN" / "At least 6 digits. The PIN works only on this phone. After 5 wrong tries, it is off until you enter your passphrase." / "PIN" / "Repeat the PIN" / "Use this PIN" |

### Unlock

| State | Text |
| --- | --- |
| UNLOCK-1 | "NextAuth is locked" / "Unlock with fingerprint" / "Use the passphrase" / "Forgot your passphrase?" / in Android's prompt "Confirm your fingerprint for NextAuth" and "Cancel" |
| UNLOCK-3 | "Enter your PIN" |
| UNLOCK-5 | "Passphrase" / "Unlock" |
| UNLOCK-6 | "Enter your passphrase once" / "A new fingerprint was added to this phone. To use the fingerprint again, set it up in the settings afterwards." or "5 wrong PINs were entered. After this, your PIN works again." |
| UNLOCK-8 | "Opening your vault…" |
| UNLOCK-9 | "The vault is damaged" / "It cannot be opened" / "The file on this phone is broken. Remove it here, then open your copy from Nextcloud or from a file." / "Remove it from this phone" / "Try again" |
| UNLOCK-10 | "The fingerprint does not work right now" / "The phone cannot check it at the moment. Your passphrase works." / "Try the fingerprint again". For the PIN: "The PIN does not work right now", "Try the PIN again" |
| UNLOCK-11 | "Nobody can recover the passphrase" / "If you have lost it, you can only remove the vault from this phone and start again." / the box / "Copies on Nextcloud or elsewhere stay. They still need their passphrase." / "Keep the vault" / "Go on" |
| UNLOCK-11, `OUTDATED` | "This phone has changes that are not on Nextcloud" / "They are lost with it." |
| UNLOCK-11, `NONE` | "No Nextcloud is connected" / "This may be your only copy." |
| UNLOCK-11, `CURRENT` | "Everything is on your Nextcloud", in `primaryContainer` |
| UNLOCK-12 | "Remove the vault now?" / "Your entries, the quick unlock and the settings are deleted from this phone. This cannot be undone." / "I understand that my codes on this phone are lost" / "Keep the vault" / "Remove the vault" |
| While removing | "Removing the vault…" |
| UNLOCK-13 | "The vault was not removed" / "It is still on this phone, and nothing has changed." / "Try again" |

### EntryList, Search, folders and sorting

| State | Text |
| --- | --- |
| LIST-1 | "NextAuth" / "Favourites" / "Folders" / "Entries" / "{account} in {folder}" / "Add" |
| Menu "More" | "Sort" / "Select entries" / "New folder" / "Recycle bin" / "Settings"; in a folder also "Rename the folder" and "Delete the folder" |
| LIST-2 | "{provider}, {account}" / {code} / "Copy" |
| LIST-3 | "{provider}, new code in {seconds} s" |
| LIST-4 | "Copied" |
| LIST-5 | "No code in this entry" or "This kind of code is not supported" |
| LIST-6 | "Add your first account" / "Turn on two-factor login on a website. It shows a QR code: scan it here, and NextAuth creates the codes." / "Scan a QR code" / "Import from Google Authenticator" / "Type the key" / "Recycle bin" |
| LIST-9 | "This folder is empty" / "Add an entry here, or move some from another folder." / "Move entries here" |
| LIST-13 | "Add an entry" / "Scan a QR code", "The usual way" / "Choose an image", "A screenshot with a QR code" / "Type the key", "If the website shows it as text" / "Import from Google Authenticator", "Several entries at once" |
| LIST-14 | "There is no QR code in this image" / "Choose an image that shows the whole code." / "Cancel" / "Choose another image" |
| LIST-15 | "{number} selected"; before deleting: "Delete {number} entries?" / "They go to the recycle bin, and you can restore them from there." / the warning about two-factor login as for one entry / "Keep them" / "Delete" |
| LIST-16 | "Not saved. Nothing has changed." / the reason, see [Problems](#problems) / "Try again" |
| SEARCH-1 | "Search all folders" / "Finds providers, accounts and notes in every folder." |
| SEARCH-2 | "{number} entries" |
| SEARCH-3 | "Nothing found for “{text}”" / "Entries in the recycle bin are not searched." |
| FOLDER-1 | "New folder" / "Name" / "Cancel" / "Create"; "Rename the folder" / "Rename" |
| FOLDER-2 | "Move {number} entries to" / "Top level" / "New folder" / "Move here" |
| FOLDER-3 | "Delete the folder “{name}”?" / "Its {number} entries go to the recycle bin with it. You can restore them from there. Two-factor login stays on at the providers." / "Keep it" / "Delete the folder"; without entries: "It goes to the recycle bin, and you can restore it from there." |
| SORT-1 | "Sort" / "Entries by": "Provider", "Account", "Date added" / "Folders by": "Name", "Date created" / "A to Z", "Z to A", for dates "Newest first", "Oldest first" / "Favourites are always sorted by provider and account." |

### Scan and ManualEntry

| State | Text |
| --- | --- |
| SCAN-1 | "Scan a QR code" / "Point the camera at the QR code that the website shows." / "Choose an image" / "Type the key" |
| SCAN-7 | "Tap the highlighted code you want to use." / "Tap to use" |
| SCAN-2 | "NextAuth may not use the camera" / "Allow it in Android’s settings under Permissions, Camera. The camera is only used on this screen, and no picture is stored." / "Open the settings" |
| Camera `BROKEN` | "The camera does not work" / "Choose an image, or type the key." |
| SCAN-5 | "You already have this one" / "{provider}, {account} uses the same key. Another entry would show the same codes." / "Cancel" / "Add another one" |
| SCAN-6 | "{provider} added. Enter this code on the website." |
| MANUAL-1 | "Type the key" / "Provider" / "Account" / "Key", "Spaces and lower case are fine" / "Link to the website (optional)" / "Folder", "Top level" / "Advanced settings" / "Add the entry" |
| MANUAL-2 | "Change these only if the website tells you to." / "SHA-1", "SHA-256", "SHA-512" / "6 digits", "7 digits", "8 digits" / "Seconds per code" |
| MANUAL-4 | "Discard this entry?" / "What you typed is lost." / "Keep editing" / "Discard" |

### GoogleImport

| State | Text |
| --- | --- |
| IMPORT-1 | "Import" / "Bring your codes from Google Authenticator" / "Open Google Authenticator, on this or another phone." / "In its menu, choose “Transfer accounts”, then “Export accounts”." / "Scan the QR codes it shows, or take screenshots and choose them here." / "With many accounts there are several codes. The order does not matter." / "Scan the codes" / "Choose images" |
| IMPORT-2 | "{read} of {count} codes read" / "Tap the next code. The order does not matter." / "Go on with {read} codes" |
| IMPORT-3 | "You have already read this code" / "Show the missing one." or "This code belongs to another export" / "Finish this one first." |
| IMPORT-4 | "{number} entries found" / "Already in your vault" / "Put them into", "Top level" / "Import {number} entries" |
| IMPORT-5 | "Cannot be imported" / the reason, see [Problems](#problems) / "Keep these in Google Authenticator, or set up two-factor login again at the provider." |
| IMPORT-6 | "{number} entries imported" / "They are saved in your vault." / "Delete the exported images" / "Everyone who has them can create your codes. Empty the trash of your gallery too." / "Check a few codes against Google Authenticator before you delete anything there." / "Done" |
| IMPORT-7 | "Stop the import?" / "You have read {read} codes. Nothing has been imported yet." / "Go on reading" / "Stop" |
| IMPORT-8 | "One code is missing" / "You have read {read} of {count}. The entries of the missing one are not imported. You can import them later." / "Scan it" / "Go on without it". For several: "{number} codes are missing" / "The entries of the missing ones are not imported." / "Scan them" / "Go on without them" |

### EntryDetails and RecycleBin

| State | Text |
| --- | --- |
| DETAILS-1 | {provider} / "Favourite" / "Account" / "Website" / "Note" / "Folder" / "Added" / "Show the key and QR code", "To add this entry to another device" |
| DETAILS-2 | "This entry has no code that NextAuth supports" / "It comes from another KeePass app and stays unchanged in your vault." |
| DETAILS-3 | "Edit" / the fields of MANUAL-1 and "Note" / "The key cannot be changed. If the website gave you a new one, add it as a new entry." / "Save" |
| DETAILS-5 | "Unlock to see the key" / "Whoever sees the key can create your codes." / "Enter your PIN" / "Use the passphrase" / "Cancel" |
| DETAILS-6 | "Key of {provider}" / "Show this to nobody" / "Whoever has it can create your codes." / "Scan it with the authenticator on your other device." / "Key" / "Settings", "SHA-1, 6 digits, 30 seconds" |
| DETAILS-7 | "Delete {provider}?" / "It goes to the recycle bin, and you can restore it from there." / "Two-factor login stays on" / "{provider} will still ask for a code. Turn it off there first, or you may no longer be able to log in." / "Keep it" / "Delete" |
| DETAILS-8 | "Discard your changes?" / "The entry stays as it was." / "Keep editing" / "Discard" |
| Entry is gone | "This entry is gone" / "It was deleted in the meantime." / "Back" |
| BIN-1 | "Recycle bin" / "Empty" / "Deleted entries stay here until you delete them permanently." / "{account}, deleted {date}" / "Folder with {number} entries, deleted {date}" |
| BIN-2 | "The recycle bin is empty" / "Entries you delete come here first." |
| BIN-3, one | "Delete {name} permanently?" / "This cannot be undone. If the website still asks for a code, you are locked out of the account." / "Keep it" / "Delete permanently" |
| BIN-3, all | "Empty the recycle bin?" / "{number} entries are deleted permanently. This cannot be undone. If a website still asks for a code, you are locked out of the account." / "Keep them" / "Delete permanently" |

### Connect

| State | Text |
| --- | --- |
| CONNECT-1 | "Connect Nextcloud" / "Keep a copy on your Nextcloud" / "The encrypted file goes to your own server, and from there to your other devices. Your passphrase stays with you." / "Address of your Nextcloud", "For example cloud.example.org" / "Go on" |
| CONNECT-2 | "Checking {server}…" |
| CONNECT-3 | The reason, see [Problems](#problems) / "Try again" |
| CONNECT-4 | "Log in with your browser" / "Allow access for NextAuth there, then come back. You never type your Nextcloud password into this app." / "Check now" / "The connection is waiting, even if the app locks meanwhile." / "Open the login page again" / "Cancel" |
| CONNECT-4, not granted yet | "Access is not allowed yet. Confirm it in the browser." |
| CONNECT-5 | "The login has expired" / "A login is valid for 20 minutes. Nothing has changed." / "Start again" |
| CONNECT-6 | "Where to keep the file" / "NextAuth creates this file. Missing folders are created too." / "File on your Nextcloud", "Change it only if you want another place" / "Use this place" |
| CONNECT-7 | "Your vault is already there" / "Open it on this phone with its passphrase." / "File" / "Last changed" / "Open this vault" / "Choose another place" |
| CONNECT-8 | "There is a vault already" / "You can merge it with the one on this phone. All entries of both are kept, and nothing is replaced." / "Merge the two" / "Choose another place" |
| CONNECT-9 | "Merge the vaults" / "Passphrase of the vault on Nextcloud" / "It is different from the one you use on this phone. After merging:" / "The Nextcloud passphrase", "opens the vault everywhere, also here" / "The passphrase of this phone", "no longer works" / "Fingerprint or PIN stay as they are." / "I know the Nextcloud passphrase" / "Merge" / "Cancel" |
| CONNECT-10 | "Open the vault" / "Passphrase of the vault on Nextcloud" / "Open" |
| CONNECT-11 | "Opening the vault…", "Merging the vaults…", "Uploading…" / "Your codes on this phone are safe if the connection breaks." |
| CONNECT-12 | "Connected" / "Every change goes to your Nextcloud from now on." / "Server" / "Account" / "File" / "Done" |
| CONNECT-13 | "Sign in to Nextcloud again" / "{server} no longer accepts this app. Your vault stays on this phone, and the file stays where it is." / "Log in with the browser" |

### Sync status

| State | Text |
| --- | --- |
| Title and account | "Nextcloud" / "{account} on {server}" / "Synchronise now" |
| SYNC-1 | "Synced" / "Today at {time}", "Yesterday at {time}" or "{date} at {time}" |
| SYNC-2 | "Syncing…" / "You can use all codes meanwhile." |
| SYNC-3 | "{number} changes are waiting" / "They are on this phone, but not on your Nextcloud yet. Last synced {when}." |
| SYNC-4 | "Offline" / "{number} changes will upload later. Your codes work without a connection. Last synced {when}." / "Try now". The first sentence only if changes are waiting. |
| SYNC-5 | Title and text of the reason, see [Problems](#problems) / "Synchronise now" |
| SYNC-6 | "Sign in again" / "Your Nextcloud no longer accepts this app. {number} changes are waiting." / "Sign in" |
| SYNC-7 | "The file is gone from your Nextcloud" / "{path} was moved or deleted there. Upload it again from this phone?" / "Upload it again" / "Not now" |
| SYNC-8 | "The passphrase was changed on another device" / "Enter the new one to go on syncing. Until then, everything works on this phone." / "New passphrase" / "Go on" |
| SYNC-9 | "There is no copy of your vault" / "If this phone is lost, so are your codes. Connect your Nextcloud, or export a copy from time to time." / "Connect Nextcloud" / "Export a copy" |

### Settings, ChangePassphrase and Licences

| State | Text |
| --- | --- |
| SETTINGS-1 | "Settings" / "Unlocking": "Quick unlock", "Fingerprint", "PIN" or "Passphrase only", "Change the passphrase", "Lock after leaving the app": "At once", "1 minute", "5 minutes" / "Nextcloud": "Synced {when}", "Synchronise now", "Disconnect" / "Vault": "Export a copy", "An encrypted KeePass file", "Recycle bin", "{number} entries" / "About": "Licences", "NextAuth is free software, GPL-3.0", "Version" |
| SETTINGS-2 | "Connect Nextcloud" / "There is no copy of your vault yet" |
| SETTINGS-3 | "A copy was saved" / "{file} opens with the passphrase you use now." or "The copy was not saved" / "Choose another place." |
| SETTINGS-4 | "Disconnect from Nextcloud?" / "The vault stays on this phone, and the file stays on your Nextcloud. They are no longer kept the same." / if changes are waiting "{number} changes are not on Nextcloud yet", "They reach it only if you connect again." / "Stay connected" / "Disconnect" |
| SETTINGS-5 | "Disconnected on this phone only" / "Your Nextcloud could not be reached. Revoke the access of NextAuth there under Settings, Security, Devices & sessions." |
| PASS-1 | "Change the passphrase" / "Current passphrase" / the box of CREATE-1 / "New passphrase" / "Repeat the new passphrase" / "I have stored it outside this phone" / "Change it" |
| PASS-3 | "Your passphrase is changed" / "Fingerprint or PIN work as before." / "Older copies keep the old passphrase" / "This also applies to files you exported. Keep the old one as long as you keep them." / "Done" |
| LICENCE-1 | "Licences" / "Libraries" / name and licence of each |

### Problems

The names are those of the code.

#### Input

| State | Problem | Text |
| --- | --- | --- |
| CREATE-3 | `PassphraseProblem.TOO_SHORT` | "Too short: {number} of at least 12 characters" |
| CREATE-3 | `PassphraseProblem.DIFFERENT` | "The two passphrases are different" |
| CREATE-3 | The box is not ticked | "Confirm this to go on" |
| QUICK-5 | `PinProblem.TOO_SHORT` | "Use at least 6 digits" |
| QUICK-5 | `PinProblem.NOT_ONLY_DIGITS` | "Use only the digits 0 to 9" |
| QUICK-5 | `PinProblem.DIFFERENT` | "The two PINs are different" |
| MANUAL-3 | `EntryProblem.NO_NAME` | "Enter a provider or an account" |
| MANUAL-3 | `EntryProblem.INVALID_KEY` | "Not a valid key: it has only the letters A to Z and the digits 2 to 7", or if it is empty "Enter the key" |
| MANUAL-3, DETAILS-4 | `EntryProblem.INVALID_LINK` | "Begin with https:// or http://" |
| MANUAL-3 | `EntryProblem.INVALID_PERIOD` | "Enter 1 to 300 seconds" |
| FOLDER-1 | Empty name | "Enter a name" |
| PASS-2 | `ChangeResult.WRONG_PASSPHRASE` | "This is not your current passphrase" |
| CONNECT-3 | `LoginProblem.EMPTY_ADDRESS` | "Enter the address of your Nextcloud" |
| CONNECT-3 | `LoginProblem.MALFORMED_ADDRESS` | "This is not an address. It looks like cloud.example.org" |
| CONNECT-3 | `LoginProblem.NOT_HTTPS` | "Only https is supported, because http is not encrypted" |
| CONNECT-6 | `ConnectProblem.InvalidPath` | "Enter a file name that ends with .kdbx, such as NextAuth/auth.kdbx" |

#### Unlocking and quick unlock

| State | Problem | Text |
| --- | --- | --- |
| QUICK-3 | `FingerprintSupport.NOT_ENROLLED` | "Not available: no fingerprint is set up in Android’s settings." |
| QUICK-3 | `FingerprintSupport.NO_SENSOR` | "Not available: this phone has no suitable fingerprint sensor." |
| QUICK-6 | The phone refused, or the user cancelled | "The fingerprint was not set up" / "It was cancelled or not recognised. You still unlock as before." |
| UNLOCK-2 | `KeyFailure.CANCELLED`, `KeyFailure.REJECTED` | "No fingerprint recognised. Try again, or use your passphrase." |
| UNLOCK-4 | `KeyFailure.REJECTED` for a PIN | "Wrong PIN. {number} tries left." and for the last "Wrong PIN. 1 try left, then you need your passphrase." |
| UNLOCK-7 | Wrong passphrase | "Wrong passphrase. You can try as often as you need." |

#### Files and saving

| State | Problem | Text |
| --- | --- | --- |
| OPEN-3, CONNECT-10 | `DecodeProblem.WRONG_PASSPHRASE` | "Wrong passphrase, or the file also needs a key file or hardware key" |
| OPEN-4, CONNECT-10 | `DecodeProblem.DAMAGED` | "This file is damaged" / "It cannot be opened. If you have another copy, for example on your Nextcloud, try that one." |
| OPEN-4, CONNECT-10 | `DecodeProblem.UNKNOWN_FORMAT` | "This is not a KeePass file" / "Choose a file that ends with .kdbx." |
| OPEN-4, CONNECT-10, UNLOCK-9 | `DecodeProblem.TOO_MUCH_MEMORY` | "This file needs too much memory" / "Its settings ask for more than this phone gives an app. Lower them in your KeePass app and save the file again." |
| OPEN-4 | `VaultProblem.FileNotReadable` | "The file could not be read" / "Choose it again, or another one." |
| CREATE-5, OPEN-5, LIST-16 | `STORAGE_FULL` | "The phone’s storage is full. Free some space and try again." |
| CREATE-5, OPEN-5, LIST-16 | `FAILED` | "The phone could not write the file. Try again." |

#### QR codes and import

| State | Problem | Text |
| --- | --- | --- |
| SCAN-3 | `OtpAuthProblem.NOT_OTPAUTH` | "This is not an authenticator code" / "Look for the code that the website shows for two-factor login.", for a web address after "It contains a web address." |
| SCAN-3 | `OtpAuthProblem.INVALID_KEY` | "The key in this code is not valid" / "Reload the website and try its new code." |
| SCAN-4 | `OtpAuthProblem.COUNTER_BASED` | "Counter-based codes are not supported" / "Nothing was added. Ask the website for a time-based code, often called TOTP." |
| SCAN-4 | `OtpAuthProblem.UNKNOWN_TYPE`, `UNSUPPORTED_ALGORITHM`, `UNSUPPORTED_DIGITS`, `UNSUPPORTED_PERIOD`, `UNSUPPORTED_ENCODER` | "This kind of code is not supported" / "Nothing was added. Ask the website for the usual time-based code with 6 digits." |
| IMPORT-5 | The same problems | "Counter-based codes are not supported", "Its key is not valid", "Its algorithm is not supported", "Its number of digits is not supported", "This kind of code is not supported" |
| LIST-14 | `ScanProblem.UnreadableImage` | "This image cannot be read" / "Choose another one." |

#### Nextcloud

| State | Problem | Text |
| --- | --- | --- |
| CONNECT-3 | `LoginProblem.NOT_NEXTCLOUD` | "There is no Nextcloud at this address. Check the spelling, and add a folder such as /nextcloud if you use one." |
| CONNECT-3 | `UNREACHABLE` | "The server cannot be reached. Check the address and your connection." |
| CONNECT-3, SYNC-5 | `UNTRUSTED_CERTIFICATE` | "The server’s certificate is not trusted", then "It expired on {date}.", "It is for another address." or "This phone does not know who issued it." |
| CONNECT-3, SYNC-5 | `SERVER_ERROR` | "Your Nextcloud reported an error" / while connecting "Try again later.", while synchronising "NextAuth tries again later." |
| CONNECT-7 | `ConnectProblem.NoVault` | "There is no vault at this place" / "Check the path, or create a new vault first." |
| CONNECT-11 | `ConnectProblem.AccessRejected` | The texts of CONNECT-13 |
| SYNC-4 | `SyncProblem.UNREACHABLE` | The texts of SYNC-4. This is not an error. |
| SYNC-5 | `SyncProblem.SERVER_STORAGE_FULL` | "Your Nextcloud has no space left" / "Free some space there. Your vault on this phone is complete." |
| SYNC-5 | `SyncProblem.DAMAGED_FILE` | "The file on your Nextcloud is damaged" / "It was not changed. Your vault on this phone is complete." |
| SYNC-5 | `SyncProblem.NOT_A_VAULT` | "There is something else at this place" / "{path} on your Nextcloud is not a vault. It was not changed." |
| SYNC-5 | `SyncProblem.TOO_MUCH_MEMORY` | "The file on your Nextcloud needs too much memory" / "Its settings ask for more than this phone gives an app. Lower them in your KeePass app." |
| SYNC-5 | `SyncProblem.BUSY` | "Other devices are changing the file" / "NextAuth tries again later." |
| SYNC-5 | `SyncProblem.PHONE_STORAGE_FULL` | "The phone’s storage is full" / "Free some space and try again. Nothing is lost." |
| SYNC-5 | `SyncProblem.PHONE_STORAGE_FAILED` | "The phone could not write the file" / "Try again. Nothing is lost." |
| SYNC-8 | `PassphraseNeeded.rejected` | "Wrong passphrase" |

### Spoken labels

| Control | Label |
| --- | --- |
| Entry | "Show the code of {provider}, {account}"; among the favourites and in search results followed by "in {folder}", and for a favourite by "favourite" |
| Entry with its code | "{provider}, {account}, {digits one by one}, {seconds} seconds left. Hide the code". Read once when it appears or gets the focus, not while the time runs. |
| Entry without a code | "Open the details of {provider}, {account}" |
| Entry while selecting | "Select {provider}, {account}", and "selected" |
| `ic_more` of an entry | "Details of {provider}, {account}" |
| Star | "Favourite", with "On" or "Off", also after a change |
| "Copy" | "Copy the code", then "Copied" |
| Folder | "{name}, {number} entries" |
| Top bar | "Search", "Lock now", "More", "Back", in a folder "Back to {folder above, or NextAuth}" |
| Bar while selecting | "Stop selecting", "Move to a folder", "Delete", "Select all" |
| Sync status | "Nextcloud: synced {when}", "Nextcloud: syncing", "Nextcloud: {number} changes waiting", "Nextcloud: offline", "Nextcloud: sync failed", "Nextcloud: signed out", "Nextcloud: file missing", "Nextcloud: new passphrase needed", "No Nextcloud connected" |
| Search | "Search all folders", "Close the search", "Clear" |
| Passphrase field | "Show the passphrase", "Hide the passphrase" |
| PIN | "{number} digits entered" for the dots; "Delete the last digit", "Unlock" for the keys with icons |
| Scan | "Camera picture"; "Use this QR code" for each frame |
| Import | "{number} of {number} read" for the progress |
| EntryDetails | "Edit", "Delete", "Open the website"; "Copy the key", "QR code with the key", "Close" |
| RecycleBin | "Restore {name}", "Delete {name} permanently" |

Icons next to a text and the letters in the circles are not read out. Titles of screens and sections are headings.

## App icon

A shield with a countdown ring and a keyhole, white and orange on `primary`, in line with the other Next apps. Everything is inside the safe zone of 66 dp. Copy `ic_launcher_background`, `ic_launcher_foreground` and `ic_launcher_monochrome` from [`res/drawable/`](res/drawable/), and [`ic_launcher.xml`](res/mipmap-anydpi/ic_launcher.xml). They replace the placeholder in `app/src/main/res/`, where `ic_launcher_background` is still a colour in `colors.xml`.

## Notes for the implementation

- The mock-ups leave out the status bar and the navigation bar. The app draws behind both.
- The menu "More" is only drawn in the prototype.
- The prototype unlocks after the sixth digit. The app does not, see "PIN keys".
- A state without a mock-up of its own uses the layout of the state that is named with it in the tables above.
- The app never uses the names or logos of providers for anything but text.

## Additions during the implementation

These are not in the mock-ups. For the Nextcloud screens:

- While the app disconnects, a waiting screen says "Disconnecting…".
- A certificate that is not trusted has one text with the possible reasons, because Android does not reliably tell which one it is.
- CONNECT-6 on a phone without a vault says "NextAuth opens this file on your phone."
- If both vaults have the same passphrase, CONNECT-9 shows only the field, without the list and the tick.
- Opening the first vault from Nextcloud leads straight to QuickUnlockSetup, without CONNECT-12.
- The status row in the settings opens the sheet of the sync status. When signed out, the row "Sign in" takes the place of "Synchronise now".

For GoogleImport:

- A code of something else, or a damaged one, says "This code is not part of an export" / "Use the codes that Google Authenticator shows after “Export accounts”."
- Before the first code, IMPORT-2 says "Point the camera at a code of the export."
- If images were chosen and the camera is not allowed yet, IMPORT-2 has the button "Scan the codes" in place of the camera picture, so that nobody has to allow the camera for images.
- Without a camera picture, IMPORT-2 says "Choose images of the other codes. The order does not matter."
- If the camera does not work, the text is "Choose images of the codes."
- IMPORT-3 says "Show one of the missing ones." if more than one is missing.
- Going back from IMPORT-4 leads to the camera if codes are missing. Otherwise it asks IMPORT-7, with "Go on" in place of "Go on reading".
- If nothing can be imported, IMPORT-5 has the button "Done". An entry without any name is called "Without a name".
- IMPORT-6 with one entry says "It is saved in your vault."

After the security review:

- If the server uses another address than the user has entered, the choice of the place begins with a warning: "Your Nextcloud uses another address" / "You entered {address}. The file goes to {address}. Go on only if you know this address."
- If the access of a cancelled login could not be revoked, the first start and the settings say so, in the place of START-2 and SETTINGS-5: "The login is cancelled" / the text of START-2.
- A new passphrase that the vault had before is refused at its field: "You have used this passphrase before. Choose a new one."
- A file that would block the app while its key is derived has the texts "This file takes too long to open" / "Its settings ask for far more work than this phone can do. Lower them in your KeePass app and save the file again." and, in the sync status, "The file on your Nextcloud takes too long to open" / "It was not changed. Your vault on this phone is complete. If you use another KeePass app, lower the settings of the file there.", in the places of "needs too much memory".
- Changing the quick unlock method in the settings first asks to unlock again, with the dialog of showing a key: "Unlock to change this" / "Whoever changes how the app is unlocked can open all your codes."

With a large font (150 % and more):

- The title of a top bar gets smaller, down to 16 sp, before it is cut off. At 200 %, "Change the passphrase" needs this.

After comparing every state with its mock-up:

- Sizes that only the mock-ups have, and the app follows: fields are 12 dp apart, rows with two lines are 64 dp high, the content of a sheet begins 16 dp from its edges and its title 24 dp, and "Move entries here" is only as wide as its text.
- The first QuickUnlockSetup has no top bar, but 16 dp at the sides like the other screens.
- The mock-ups differ from this document in these points, and the app follows this document: the icons of the PIN keys have 24 dp, buttons in banners have 48 dp, sections are 16 dp apart everywhere, and "Folder" is above "Advanced settings".
- The content of a screen begins 8 dp below the top bar, in the mock-ups 4 dp.
- A folder that contains only entries has no title "Entries".

## Open questions

None. The design needs no change of the screens and transitions in `docs/architecture.adoc`.
