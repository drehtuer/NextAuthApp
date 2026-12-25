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

#### Scenario: Login cancelled without a connection
- **WHEN** the user cancels after granting access, and the server cannot be reached
- **THEN** the app advises revoking the access in Nextcloud

#### Scenario: Another address
- **WHEN** the server names another address than the entered one after the login
- **THEN** the app shows both before the vault is sent there

#### Scenario: Not a Nextcloud server
- **WHEN** the entered address does not answer like a Nextcloud server
- **THEN** the app says so and does not open the browser

### Requirement: Check after returning from the browser
While the login page is open in the browser, the app SHALL wait and send no request to the server. When the app is in focus again, it SHALL check whether access was granted, after unlocking if it was locked meanwhile. The user can also start the check. A waiting login MUST NOT be lost when the app is locked or ended by the system.

#### Scenario: Browser in front
- **WHEN** the login page is open in the browser and the app is not in focus
- **THEN** the app sends no request to the server

#### Scenario: Return after granting access
- **WHEN** the user has granted access and returns to the app
- **THEN** the app checks the login without further action and continues with the connection

#### Scenario: Return too early
- **WHEN** the user returns before granting access, then goes back to the browser, grants it and returns again
- **THEN** the app keeps waiting after the first return and continues with the connection after the second

#### Scenario: Locked meanwhile
- **WHEN** the app was locked while the user logged in in the browser
- **THEN** the app asks to be unlocked first, and then checks the login

#### Scenario: Login expired
- **WHEN** the user returns after the login has expired on the server without access having been granted
- **THEN** the app says so and offers to start the login again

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
When the chosen path already contains a file on first connection, the app SHALL NOT overwrite it. Without a vault on the phone, it offers to open the file or to choose another path. With a vault on the phone, it offers to merge the two or to choose another path, and MUST NOT offer to replace the vault on the phone.

#### Scenario: No vault on the phone
- **WHEN** the phone has no vault and the chosen path contains one
- **THEN** the app offers to open it or to choose another path

#### Scenario: Vault on the phone
- **WHEN** both the phone and the server have a vault
- **THEN** the app offers to merge them or to choose another path, but not to open the server's vault in place of the phone's

#### Scenario: Merge
- **WHEN** both the phone and the server have a vault and the user chooses to merge
- **THEN** the app asks for the passphrase of the server's vault, and afterwards both places contain the entries of both

### Requirement: Passphrase after merging at first connection
After merging at first connection, the merged vault SHALL have the passphrase of the server's vault on both sides. The app states this before merging if the phone's vault has a different one.

#### Scenario: Different passphrases
- **GIVEN** the vaults on the phone and on the server have different passphrases
- **WHEN** the user merges them
- **THEN** the vault on the phone and on the server opens only with the passphrase of the server's vault, and quick unlock on this phone keeps working

#### Scenario: Other device
- **WHEN** another device that already uses the server's vault synchronises after the merge
- **THEN** it does not ask for a passphrase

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

### Requirement: Recycle bin does not beat a later change
When an entry was moved to the recycle bin on one side, by itself or with its folder, and changed later on the other, the app SHALL take it out of the recycle bin. It is then in its folder from the side that changed it, or at the top level if that folder is in the recycle bin or no longer exists.

#### Scenario: Recycled, then changed elsewhere
- **WHEN** phone A moves an entry to the recycle bin at 10:00 and phone B edits it at 10:05, both offline
- **THEN** after synchronising both show the edited entry in its folder, and it is not in the recycle bin

#### Scenario: Changed, then recycled elsewhere
- **WHEN** phone B edits an entry at 10:00 and phone A moves it to the recycle bin at 10:05, both offline
- **THEN** after synchronising the entry is in the recycle bin on both, with the change from phone B

#### Scenario: Folder recycled, entry changed elsewhere
- **WHEN** phone A deletes the folder `Work` at 10:00 and phone B edits one of its two entries at 10:05, both offline
- **THEN** after synchronising the edited entry is at the top level on both, and `Work` with the other entry stays in the recycle bin

### Requirement: Damaged or missing server file
The app SHALL NOT replace the vault on the phone with a file it cannot open, and MUST ask the user when a previously synchronised file is missing on the server.

#### Scenario: Damaged file
- **WHEN** the file on the server cannot be opened
- **THEN** the vault on the phone stays unchanged and the app reports the problem

#### Scenario: Missing file
- **WHEN** the file was deleted on the server
- **THEN** the app keeps the vault on the phone and asks whether to upload it again

### Requirement: Old version on the server
When an older version of the file is put back on the server, the app MUST NOT lose entries or return to an earlier passphrase it knows.

#### Scenario: Old version put back
- **WHEN** the phone has nothing unsent and an older version of the file appears on the server
- **THEN** the entries added since stay on the phone and are uploaded again

#### Scenario: Old version with the old passphrase
- **WHEN** the passphrase was changed and uploaded, and a version with the old passphrase appears on the server
- **THEN** the app merges without asking, and both sides open only with the new passphrase

#### Scenario: Earlier passphrase chosen again
- **WHEN** the user changes the passphrase to one that the vault had before
- **THEN** the app asks for another one

### Requirement: Passphrase changed on another device
When the file on the server no longer opens with the known passphrase, the app SHALL ask for the new one and keep working with the vault on the phone until then.

#### Scenario: New passphrase
- **WHEN** the passphrase was changed on another device and the user enters the new one
- **THEN** synchronisation continues, and the vault on this phone uses the new passphrase too

### Requirement: Passphrase changed on this phone
After the passphrase was changed on this phone, the app SHALL still be able to read and merge the server's file with the previous passphrase until the vault was uploaded with the new one. It MUST NOT ask for the previous passphrase or return to it.

#### Scenario: Server file changed meanwhile
- **GIVEN** the passphrase was changed on phone A while it was offline
- **WHEN** phone B has uploaded a new entry with the previous passphrase, and phone A synchronises
- **THEN** phone A merges without asking for a passphrase, and the file on the server contains the new entry and opens only with the new passphrase

#### Scenario: App restarted before synchronising
- **GIVEN** the passphrase was changed while offline, and no quick unlock is active
- **WHEN** the app is restarted, unlocked with the new passphrase and synchronises with a changed file on the server
- **THEN** it merges without asking for the previous passphrase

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

#### Scenario: Server that does not answer
- **WHEN** the user disconnects while the server accepts the connection but does not answer
- **THEN** the app gives up after a limited time, as if the server were not reachable
