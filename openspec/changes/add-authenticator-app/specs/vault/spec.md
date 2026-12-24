# Spec Delta

## Purpose

Keeps all entries in one encrypted KeePass file that belongs to this app, is protected by the user's passphrase, and can be opened by other KeePass apps if needed.

## ADDED Requirements

### Requirement: Own KeePass file
The app SHALL store all entries, including their keys, only in its own KeePass file in the KDBX 4 format. It MUST NOT store keys or account names anywhere else.

#### Scenario: Data outside the vault
- **WHEN** entries were added and the app's private storage is inspected
- **THEN** no key, provider or account name is found outside the encrypted file

### Requirement: Create a vault
The app SHALL let the user create a vault with a passphrase of their own. The passphrase must have at least 12 characters and be entered twice.

#### Scenario: Vault created
- **WHEN** the user enters the same passphrase of 20 characters twice
- **THEN** the app creates an empty vault that opens with this passphrase

#### Scenario: Passphrase too short
- **WHEN** the user enters a passphrase of 11 characters
- **THEN** the app creates no vault and names the minimum length

#### Scenario: Repetition differs
- **WHEN** the two entries of the passphrase differ
- **THEN** the app creates no vault and says that they differ

### Requirement: Passphrase storage reminder
Before creating a vault the app SHALL explain that the passphrase cannot be recovered, and advise keeping it outside this phone and apart from the user's other passwords. The user must confirm this.

#### Scenario: Not confirmed
- **WHEN** the user has not confirmed that the passphrase is stored elsewhere
- **THEN** the vault cannot be created

### Requirement: Open an existing vault
The app SHALL let the user open an existing vault with its passphrase, from Nextcloud or from a file on the phone.

#### Scenario: New phone
- **WHEN** the user chooses the vault on Nextcloud on a new phone and enters its passphrase
- **THEN** all entries and folders are available on the new phone

#### Scenario: Wrong passphrase
- **WHEN** the user enters a wrong passphrase
- **THEN** the app says so, and the file stays unchanged

#### Scenario: Not a usable file
- **WHEN** the chosen file is damaged or not a KeePass file
- **THEN** the app names the reason and does not use the file

#### Scenario: File that may need an additional key
- **WHEN** a file that was not opened on this phone before cannot be decrypted with the entered passphrase
- **THEN** the app says "Wrong passphrase, or the file also needs a key file or hardware key", because the file does not tell the two apart, and does not use the file

### Requirement: Passphrase input from a keyboard
Passphrase fields SHALL accept pasted text and input from a connected USB or Bluetooth keyboard, and treat the Enter key as confirmation.

#### Scenario: Device that types the passphrase
- **WHEN** a USB device that acts as a keyboard types the passphrase followed by Enter
- **THEN** the app takes the characters unchanged and tries to open the vault

### Requirement: Readable by other KeePass apps
Other apps that support KDBX 4 SHALL be able to open the vault with the passphrase alone, and apps that support codes in the `otp` field SHALL show the same codes.

#### Scenario: KeePassXC
- **WHEN** the vault is opened in KeePassXC with the passphrase
- **THEN** it shows the same folders, providers, accounts and links, and generates the same codes

#### Scenario: Entry added in KeePassXC
- **WHEN** an entry with a time-based code was added in KeePassXC and the app opens the file
- **THEN** the app shows the entry with the same code

### Requirement: Entries without a code
The app SHALL keep vault entries that contain no supported code, and show them as entries without a code.

#### Scenario: Password entry in the vault
- **WHEN** the vault contains an entry with only a user name and a password
- **THEN** the app shows it without a code, and it is still in the file with its password after the next save

### Requirement: No loss on failed save
A failed or interrupted save SHALL leave a complete vault with the last successfully saved content.

#### Scenario: App ends while saving
- **WHEN** the app is terminated while it saves
- **THEN** the vault opens on the next start, with the content before or after the change

#### Scenario: Storage full
- **WHEN** a change cannot be saved because the storage is full
- **THEN** the app says that the change was not saved, and the previous vault stays intact

### Requirement: Change the passphrase
The app SHALL let the user change the passphrase after entering the current one. The rules for creating a vault apply to the new passphrase.

#### Scenario: Passphrase changed
- **WHEN** the user enters the current passphrase and a valid new one
- **THEN** the vault opens only with the new passphrase, and quick unlock on this phone keeps working

#### Scenario: Older copies
- **WHEN** the user changes the passphrase
- **THEN** the app states that older copies of the file still open with the old passphrase

### Requirement: Export a copy
The app SHALL let the user save a copy of the encrypted vault to a location of their choice.

#### Scenario: Copy saved
- **WHEN** the user exports the vault to a folder on the phone
- **THEN** the copy opens with the same passphrase

### Requirement: Remove the vault from this phone
The unlock screen SHALL let the user remove the vault from this phone without the passphrase, for example when it is forgotten or the vault is damaged. This removes the vault, the quick unlock data, the settings and the Nextcloud connection from the phone, and revokes the app's access on the server if it is reachable. It MUST NOT change or delete the vault on the server or exported copies.

#### Scenario: Warning
- **WHEN** the user chooses to remove the vault
- **THEN** the app states that this cannot be undone, that copies on Nextcloud or exported ones still need their passphrase, and whether this phone has changes that are not on Nextcloud or no Nextcloud is connected

#### Scenario: Confirmed
- **WHEN** the user confirms the removal in a separate step
- **THEN** the app is as after its first start, and offers to create a vault or open one

#### Scenario: Cancelled
- **WHEN** the user does not confirm
- **THEN** nothing is removed and the app stays locked

#### Scenario: Vault on the server
- **WHEN** the vault was removed from a phone that was connected to Nextcloud
- **THEN** the file on the server is unchanged, and other devices keep synchronising with it

#### Scenario: Server not reachable
- **WHEN** the user removes the vault without a connection
- **THEN** it is removed from the phone, and the app advises revoking the access in Nextcloud

#### Scenario: Interrupted
- **WHEN** the app is terminated during the removal
- **THEN** on the next start it either has no vault, or is locked and the vault still opens with its passphrase
