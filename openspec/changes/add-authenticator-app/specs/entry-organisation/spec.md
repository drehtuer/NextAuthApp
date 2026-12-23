# Spec Delta

## Purpose

Keeps a growing number of accounts manageable with folders, sorting, favourites, searching, editing and links to the providers, and protects against accidental deletion.

## ADDED Requirements

### Requirement: Folders
The app SHALL let the user create, rename and delete folders and put entries and other folders into them. Entries outside any folder are shown at the top level.

#### Scenario: Create a folder
- **WHEN** the user creates the folder `Work`
- **THEN** the folder is shown and entries can be moved into it

#### Scenario: Empty name
- **WHEN** the user confirms a folder name that is empty or only contains spaces
- **THEN** the app does not create the folder and asks for a name

### Requirement: Move entries
The app SHALL let the user move one or several entries to another folder or to the top level.

#### Scenario: Several entries
- **WHEN** the user selects three entries and moves them to `Work`
- **THEN** all three are in `Work` and no longer in their previous place

### Requirement: Delete a folder
Deleting a folder SHALL NOT delete its entries permanently. A folder with content is deleted only after confirmation, and its content goes to the recycle bin with it.

#### Scenario: Folder with entries
- **WHEN** the user deletes a folder with two entries and confirms
- **THEN** the folder is gone, and both entries can be restored from the recycle bin

### Requirement: Sorting entries
The app SHALL sort entries by provider, account or date added, ascending or descending. The chosen order applies at the top level and inside every folder. The default is by provider, ascending, and upper and lower case are treated alike.

#### Scenario: Default order
- **WHEN** a folder contains entries for `github`, `Amazon` and `Nextcloud`
- **THEN** they are shown in the order `Amazon`, `github`, `Nextcloud`

#### Scenario: Setting is kept
- **WHEN** the user sorts by date added and restarts the app
- **THEN** the entries are still sorted by date added, in every folder

### Requirement: Sorting folders
The app SHALL sort folders by name or date created, ascending or descending, independently of the order of entries. The default is by name, ascending, and upper and lower case are treated alike. Folders are shown before the entries on the same level.

#### Scenario: Folders by name, entries by date
- **WHEN** the user sorts folders by name and entries by date added
- **THEN** the folders are ordered by name and the entries, below them, by date added

### Requirement: Favourites
The app SHALL let the user mark and unmark entries as favourites. The mark is part of the vault and reaches the user's other devices.

#### Scenario: Second phone
- **WHEN** the user marks an entry as favourite and both phones have synchronised
- **THEN** the entry is a favourite on both

#### Scenario: Unmark
- **WHEN** the user removes the mark
- **THEN** the entry is shown only at its regular place

### Requirement: Favourites on top
The app SHALL show all favourites, from every folder, in an area above everything else at the top level. They are sorted by provider and then account, ascending, whatever order is chosen for entries.

#### Scenario: Favourite in a folder
- **WHEN** an entry in the folder `Work` is a favourite
- **THEN** it is shown in the favourites area with its folder

#### Scenario: Entries sorted by date
- **GIVEN** entries are sorted by date added
- **WHEN** the entries for `Nextcloud` and `Amazon` are favourites
- **THEN** the favourites area shows `Amazon` before `Nextcloud`

#### Scenario: No favourites
- **WHEN** no entry is a favourite
- **THEN** no area for favourites is shown

### Requirement: Favourites keep their regular place
A favourite SHALL also stay at its regular place, in its folder or among the entries at the top level, in the order chosen for entries. Being a favourite does not change its position there.

#### Scenario: Order inside a folder
- **WHEN** the folder `Work` contains `Amazon`, `GitHub` and `Nextcloud`, sorted by provider, and `Nextcloud` is a favourite
- **THEN** `Work` shows them in the order `Amazon`, `GitHub`, `Nextcloud`

#### Scenario: Favourite without a folder
- **WHEN** an entry at the top level is a favourite
- **THEN** it is shown in the favourites area and at its regular place below

### Requirement: Search
The app SHALL search all folders for entries whose provider, account or note contains the typed text, regardless of case, and update the results while the user types.

#### Scenario: Entry in a folder
- **WHEN** the user searches for `git` and an entry for `GitHub` is in the folder `Work`
- **THEN** the result shows the entry with its folder, and its code can be revealed there

#### Scenario: No match
- **WHEN** no entry contains the text
- **THEN** the app says that nothing was found

#### Scenario: Keys are not searched
- **WHEN** the user types a part of an entry's key
- **THEN** the entry is not found because of its key

### Requirement: Edit an entry
The app SHALL let the user change an entry's provider, account, link, note and folder. The key and the code parameters are not changed by this.

#### Scenario: Rename
- **WHEN** the user changes the provider from `Example` to `Example Shop`
- **THEN** the entry shows the new name and generates the same codes as before

### Requirement: Link to the provider
The app SHALL let the user store a web address for an entry and open it in the browser. Only `https://` and `http://` addresses are accepted.

#### Scenario: Open the link
- **WHEN** the user opens the link of an entry that has one
- **THEN** the browser shows the address

#### Scenario: No link
- **WHEN** an entry has no link
- **THEN** the app offers no action to open one

#### Scenario: Other kind of address
- **WHEN** the user enters `javascript:alert(1)` as a link
- **THEN** the app rejects it

### Requirement: No online lookups
The app SHALL NOT contact providers or other services to find links, icons or names.

#### Scenario: New entry
- **WHEN** the user adds an entry for `Example`
- **THEN** the app sends no request about it to anyone but the user's Nextcloud, which receives only the encrypted vault

### Requirement: Show the key
The app SHALL show an entry's key and its QR code only after the user unlocked again for this purpose.

#### Scenario: Unlock again
- **WHEN** the user asks for the key of an entry in the unlocked app
- **THEN** the app asks for fingerprint, PIN or passphrase first

### Requirement: Recycle bin
The app SHALL move deleted entries to a recycle bin after confirmation. The confirmation states that deleting an entry does not turn off two-factor login at the provider.

#### Scenario: Deleted entry
- **WHEN** the user deletes an entry and confirms
- **THEN** it is no longer in lists and search results, and is in the recycle bin

#### Scenario: Restore
- **WHEN** the user restores an entry from the recycle bin
- **THEN** it is shown at the top level or in its previous folder, and generates codes as before

### Requirement: Permanent deletion
The app SHALL delete entries permanently only from the recycle bin and only after a separate confirmation. It MUST NOT empty the recycle bin on its own.

#### Scenario: Empty the recycle bin
- **WHEN** the user empties the recycle bin and confirms
- **THEN** its entries are permanently removed from the vault
