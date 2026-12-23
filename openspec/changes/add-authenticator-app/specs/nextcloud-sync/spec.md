# Spec Delta

## Purpose

Keeps the encrypted vault on the user's own Nextcloud as a backup and shares it between devices without losing changes made on any of them.

## ADDED Requirements

### Requirement: Nextcloud is optional
The app SHALL be fully usable without a Nextcloud connection and let the user connect one at any time.

#### Scenario: Local use
- **WHEN** the user creates a vault and connects no Nextcloud
- **THEN** all functions except synchronisation work, and the app shows that no backup is set up

### Requirement: Login in the browser
The app SHALL connect with Nextcloud's Login Flow v2 in the phone's browser. The user's Nextcloud password MUST NOT be entered into the app.

#### Scenario: Successful login
- **WHEN** the user enters the server address, logs in in the browser and grants access
- **THEN** the app shows the connected server and account

#### Scenario: Login cancelled
- **WHEN** the user returns without granting access
- **THEN** the app offers to open the login page again or cancel, and stores no account

#### Scenario: Not a Nextcloud server
- **WHEN** the entered address does not answer like a Nextcloud server
- **THEN** the app says so and does not open the browser

### Requirement: Secure connection only
The app SHALL connect only over HTTPS with a certificate that the phone trusts.

#### Scenario: Plain HTTP
- **WHEN** the user enters `http://cloud.example.org`
- **THEN** the app does not contact the server and says that only HTTPS is supported

#### Scenario: Untrusted certificate
- **WHEN** the server presents a certificate that the phone does not trust
- **THEN** the app sends no credentials or vault data and names the reason

### Requirement: Only encrypted data leaves the phone
The app SHALL transfer the vault only as the encrypted file and MUST NOT send the passphrase, the PIN, keys or codes.

#### Scenario: Upload
- **WHEN** the app uploads the vault
- **THEN** the uploaded file opens only with the passphrase

### Requirement: Location of the vault
The app SHALL store the vault as `NextAuth/auth.kdbx` in the user's files unless the user chooses another path when connecting, and create missing folders.

#### Scenario: First connection
- **WHEN** the user connects and no file exists at the chosen path
- **THEN** the app creates the folder and uploads the vault

### Requirement: Existing vault on the server
When the chosen path already contains a file on first connection, the app SHALL NOT overwrite it. It offers to open it, to merge it with the vault on the phone if there is one, or to choose another path.

#### Scenario: Merge
- **WHEN** both the phone and the server have a vault and the user chooses to merge
- **THEN** the app asks for the passphrase of the server's vault, and afterwards both places contain the entries of both

### Requirement: When the app synchronises
The app SHALL synchronise after it was unlocked, after every change to the vault, and when the user asks for it. It MUST NOT delay access to the codes for this.

#### Scenario: Slow server
- **WHEN** the app is unlocked and the server answers slowly
- **THEN** the entries from the vault on the phone are listed at once and their codes can be revealed

#### Scenario: Entry added
- **WHEN** the user adds an entry while online
- **THEN** the server has the new version without further action

### Requirement: Changes made offline
The app SHALL keep changes made without a connection, show that they are not on the server yet, and send them at the next synchronisation.

#### Scenario: Offline change
- **WHEN** the user adds an entry in airplane mode and opens the app online later
- **THEN** the entry is still there and is uploaded

### Requirement: No overwriting of other changes
The app SHALL replace the file on the server only if it has not changed since the app last read it. Otherwise it merges first.

#### Scenario: Two phones offline
- **WHEN** phone A and phone B each add a different entry offline and then synchronise one after the other
- **THEN** after both have synchronised again, both have both entries

#### Scenario: Change during the upload
- **WHEN** another device changes the file between the app's download and its upload
- **THEN** the upload does not take effect, and the app merges the new version before trying again

### Requirement: Merge result
When an entry was changed on both sides, the later change SHALL win and the other version SHALL be kept in the entry's history. Different entries never affect each other.

#### Scenario: Same entry renamed twice
- **WHEN** phone A renames an entry at 10:00 and phone B renames it at 10:05, both offline
- **THEN** after synchronising both show the name from phone B, and the name from phone A is in the entry's history

#### Scenario: Moved here, renamed there
- **WHEN** one phone moves an entry to a folder and the other one renames it
- **THEN** after synchronising the entry has the new name and is in the new folder

### Requirement: Deletion does not beat a later change
When an entry was permanently deleted on one side and changed later on the other, the app SHALL keep the entry.

#### Scenario: Deleted, then changed elsewhere
- **WHEN** phone A permanently deletes an entry at 10:00 and phone B edits it at 10:05, both offline
- **THEN** after synchronising both have the edited entry

#### Scenario: Deleted without later change
- **WHEN** phone A permanently deletes an entry that phone B has not changed since
- **THEN** after synchronising it is gone on both

### Requirement: Damaged or missing server file
The app SHALL NOT replace the vault on the phone with a file it cannot open, and MUST ask the user when a previously synchronised file is missing on the server.

#### Scenario: Damaged file
- **WHEN** the file on the server cannot be opened
- **THEN** the vault on the phone stays unchanged and the app reports the problem

#### Scenario: Missing file
- **WHEN** the file was deleted on the server
- **THEN** the app keeps the vault on the phone and asks whether to upload it again

### Requirement: Passphrase changed on another device
When the file on the server no longer opens with the known passphrase, the app SHALL ask for the new one and keep working with the vault on the phone until then.

#### Scenario: New passphrase
- **WHEN** the passphrase was changed on another device and the user enters the new one
- **THEN** synchronisation continues, and the vault on this phone uses the new passphrase too

### Requirement: Synchronisation status
The app SHALL show when it last synchronised successfully and whether changes are waiting, and name the reason when synchronisation fails.

#### Scenario: Server not reachable
- **WHEN** the server cannot be reached
- **THEN** the app shows that it is offline and when it last synchronised, and the codes stay usable

#### Scenario: Access revoked
- **WHEN** the server rejects the app's credentials
- **THEN** the app stops synchronising and asks the user to connect again, and the vault on the phone stays usable

### Requirement: Disconnect
The app SHALL let the user disconnect from Nextcloud. This removes the credentials from the phone and revokes them on the server if it is reachable. The vault stays on both.

#### Scenario: Disconnect online
- **WHEN** the user disconnects and confirms
- **THEN** the app's access is no longer listed in Nextcloud, and the vault is still on the phone and on the server

#### Scenario: Disconnect with waiting changes
- **WHEN** the user disconnects while changes are waiting
- **THEN** the app warns that they are not on the server before it disconnects

#### Scenario: Server not reachable
- **WHEN** the user disconnects without a connection
- **THEN** the credentials are removed from the phone, and the app advises revoking the access in Nextcloud
