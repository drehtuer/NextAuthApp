# Spec Delta

## Purpose

Lets the user add accounts to the vault from a QR code, an image, a typed key, or an export from Google Authenticator.

## ADDED Requirements

### Requirement: Scan a QR code
The app SHALL add an entry from a scanned QR code that contains an `otpauth://totp/` URI, taking over provider, account, key, algorithm, digits and period. The app SHALL highlight each QR code that the camera sees, and use one only when the user taps it.

#### Scenario: Code in front of the camera
- **WHEN** the camera sees one or more QR codes
- **THEN** the app highlights the area of each, and adds nothing until the user taps one of them

#### Scenario: Provider's QR code
- **WHEN** the user taps the highlighted code `otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP&issuer=Example`
- **THEN** the app adds an entry with the provider `Example` and the account `alice`, and reveals its current code

#### Scenario: Not a usable code
- **WHEN** the user taps a highlighted QR code that contains a web address
- **THEN** the app says that it is not an authenticator code, and scanning continues

### Requirement: Camera permission
The app SHALL ask for the camera permission only when the user starts scanning. Without it all other ways to add entries keep working.

#### Scenario: Permission denied
- **WHEN** the user denies the camera permission
- **THEN** the app explains how to grant it and offers the image and manual input

### Requirement: QR code from an image
The app SHALL read QR codes from an image that the user chooses, without permission to access all images.

#### Scenario: Screenshot with a QR code
- **WHEN** the user chooses a screenshot that contains an authenticator QR code
- **THEN** the app handles it like a scanned code

#### Scenario: No QR code found
- **WHEN** the chosen image contains no QR code
- **THEN** the app says so and adds nothing

### Requirement: Manual input
The app SHALL let the user add an entry by typing provider, account and key, with algorithm, digits and period as advanced settings that have the default values.

#### Scenario: Key with spaces and lower case
- **WHEN** the user types the key `jbsw y3dp ehpk 3pxp`
- **THEN** the app accepts it as `JBSWY3DPEHPK3PXP`

#### Scenario: Invalid key
- **WHEN** the user types a key that is empty or not valid Base32
- **THEN** the app marks the key as invalid and adds nothing

#### Scenario: Neither provider nor account
- **WHEN** the user leaves both provider and account empty
- **THEN** the app asks for at least one of them

### Requirement: Import from Google Authenticator
The app SHALL import the entries of a Google Authenticator export (`otpauth-migration://`), which can be spread over several QR codes. The codes can be read in any order and from the camera or images.

#### Scenario: Export with one code
- **WHEN** the user scans an export that consists of one QR code with four time-based entries
- **THEN** the app offers these four entries for import

#### Scenario: Export with several codes
- **WHEN** the user has scanned two of the three QR codes of an export
- **THEN** the app shows that two of three are read, and waits for the missing one

#### Scenario: Same code twice
- **WHEN** the user scans a QR code of the export again
- **THEN** its entries are not added a second time

#### Scenario: Code of another export
- **WHEN** the user scans a QR code that belongs to a different export
- **THEN** the app says so and does not mix the two

#### Scenario: Incomplete export
- **WHEN** the user finishes although a QR code of the export is missing
- **THEN** the app warns that entries are missing and lets the user continue with those it has read

### Requirement: Review before import
The app SHALL list the entries of an export before importing them, let the user leave out single entries and choose a folder, and report how many were imported.

#### Scenario: Entry left out
- **WHEN** the user deselects one of four entries and confirms
- **THEN** three entries are added and the app reports three imported entries

### Requirement: Unsupported entries are reported
The app SHALL NOT add entries it cannot generate codes for, such as counter-based ones, and MUST name them with the reason.

#### Scenario: Counter-based entry in an export
- **WHEN** an export contains three time-based entries and one counter-based entry
- **THEN** the three can be imported, and the fourth is listed as not supported

#### Scenario: Counter-based QR code
- **WHEN** the user scans an `otpauth://hotp/` code
- **THEN** the app says that counter-based codes are not supported and adds nothing

### Requirement: Duplicates
When a new entry has the same key as an existing one, the app SHALL point this out and let the user add it anyway or skip it. It MUST NOT replace the existing entry.

#### Scenario: Same QR code scanned again
- **WHEN** the user scans a QR code whose key is already in the vault
- **THEN** the app names the existing entry and asks whether to add another one

### Requirement: Saved before confirmation
The app SHALL confirm an added or imported entry only after it was saved in the vault on the phone.

#### Scenario: Saving fails
- **WHEN** the vault cannot be saved after a scan
- **THEN** the app reports the failure and does not show the entry as added
