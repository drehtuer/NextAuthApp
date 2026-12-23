# Spec Delta

## Purpose

Generates the time-based one-time codes for the user's accounts and shows them so that they can be read, judged for remaining validity, and copied.

## ADDED Requirements

### Requirement: Standard codes
The app SHALL generate time-based codes according to RFC 6238 with the algorithms SHA-1, SHA-256 and SHA-512, 6 to 8 digits, and a period of 1 to 300 seconds, using the phone's clock.

#### Scenario: RFC test vector
- **WHEN** a code is generated for the SHA-1 test key of RFC 6238 at Unix time 59 with 8 digits and a period of 30 seconds
- **THEN** the code is `94287082`

#### Scenario: Leading zero
- **WHEN** the computed number has fewer digits than the entry requires
- **THEN** the code is padded with leading zeros to the full number of digits

### Requirement: Default parameters
The app SHALL use SHA-1, 6 digits and a period of 30 seconds for every parameter an entry does not specify.

#### Scenario: Entry with a key only
- **WHEN** an entry specifies only its key
- **THEN** its codes have 6 digits, change every 30 seconds and use SHA-1

### Requirement: Works offline
The app SHALL generate codes without a network connection.

#### Scenario: Airplane mode
- **GIVEN** the vault was opened on this phone before
- **WHEN** the phone is in airplane mode and the user opens the app
- **THEN** the code of every entry can be revealed

### Requirement: Codes hidden until revealed
The app SHALL list each entry with its provider and account only. It shows an entry's code and remaining time after the user taps the entry, with the digits grouped for reading.

#### Scenario: List after unlocking
- **WHEN** the user unlocks the app
- **THEN** the entries are listed, and no code or countdown is visible

#### Scenario: Reveal a code
- **WHEN** the user taps an entry whose current code is `123456`
- **THEN** the entry shows `123 456` and its remaining time

### Requirement: One revealed code at a time
The app SHALL show at most one code. A revealed code is hidden again when the user reveals another one, hides it, or leaves the app.

#### Scenario: Another entry
- **GIVEN** the code of entry A is revealed
- **WHEN** the user taps entry B
- **THEN** the code of B is shown and the code of A is hidden

#### Scenario: App left
- **GIVEN** a code is revealed
- **WHEN** the user switches to another app and returns before the automatic lock
- **THEN** the code is hidden

### Requirement: Remaining time
The app SHALL show how long a revealed code remains valid, as a circle that empties over the entry's own period.

#### Scenario: Different periods
- **WHEN** the user reveals an entry with a period of 30 seconds and then one with 60 seconds
- **THEN** each circle follows the period of its own entry

#### Scenario: New period
- **WHEN** the period of a revealed code ends
- **THEN** the next code is shown and its circle is full again, without any action by the user

### Requirement: Expiry warning
The app SHALL mark a code that remains valid for 5 seconds or less, and MUST NOT rely on colour alone for this.

#### Scenario: Last seconds
- **WHEN** a revealed code has 5 seconds left
- **THEN** it is marked as about to expire in a way that is visible without colour vision

### Requirement: Copy a code
The app SHALL let the user copy a revealed code to the clipboard with one tap. It is copied without spaces and marked as sensitive, so that the system does not show it in the clipboard preview.

#### Scenario: Copy
- **WHEN** the user copies a code that is shown as `123 456`
- **THEN** the clipboard contains `123456` and the app confirms the copy

### Requirement: Accessible entries
The app SHALL offer each entry to screen readers with its provider and account, and a revealed one also with its code and remaining time. It MUST NOT announce the countdown continuously.

#### Scenario: Screen reader focus
- **WHEN** a screen reader user moves to an entry whose code is revealed
- **THEN** the provider, the account, the digits of the code and the remaining seconds are read once
