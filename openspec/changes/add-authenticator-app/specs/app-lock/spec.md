# Spec Delta

## Purpose

Keeps the codes from anyone who holds the unlocked phone, while letting the user open the app quickly without typing the long passphrase each time.

## ADDED Requirements

### Requirement: Locked by default
The app SHALL show no entry, code, folder or provider until it is unlocked.

#### Scenario: App started
- **WHEN** the app is started after its process had ended
- **THEN** it is locked

### Requirement: Quick unlock choice
After the vault was opened with the passphrase for the first time on a phone, the app SHALL offer fingerprint, PIN or no quick unlock. Exactly one of these is active, and the user can change it in the settings while the app is unlocked. For every change after the first choice, the app SHALL ask for the active method or the passphrase again, so that nobody who holds the unlocked phone can give themselves another way in.

#### Scenario: PIN instead of fingerprint
- **WHEN** the user switches from fingerprint to PIN
- **THEN** the app opens with the PIN and no longer with the fingerprint

#### Scenario: Someone else holds the unlocked phone
- **WHEN** somebody opens the setting in the unlocked app and enters neither the active PIN, the fingerprint nor the passphrase
- **THEN** the active method stays as it was, and wrong PINs count as for unlocking

#### Scenario: No quick unlock
- **WHEN** the user chooses no quick unlock
- **THEN** the app asks for the passphrase each time it is unlocked

#### Scenario: Phone without a usable biometric
- **WHEN** the phone has no strong biometric sensor or none is enrolled
- **THEN** the app offers the PIN and explains why the fingerprint is not available

### Requirement: Passphrase always works
The unlock screen SHALL always offer the passphrase as an alternative to quick unlock.

#### Scenario: Fingerprint not recognised
- **WHEN** the fingerprint is not recognised and the user chooses the passphrase
- **THEN** the correct passphrase unlocks the app

### Requirement: Fingerprint unlock
With fingerprint active, the app SHALL open the vault only after the phone confirmed a strong biometric for this unlock.

#### Scenario: Recognised
- **WHEN** the fingerprint is recognised
- **THEN** the app is unlocked

#### Scenario: Cancelled
- **WHEN** the user cancels the fingerprint prompt
- **THEN** the app stays locked and offers to try again or use the passphrase

### Requirement: New fingerprint requires the passphrase
When a new biometric was enrolled on the phone, the app SHALL ask for the passphrase before the fingerprint can be used again.

#### Scenario: Fingerprint added by someone else
- **GIVEN** fingerprint unlock is active
- **WHEN** another fingerprint is added in the phone's settings and the app is opened
- **THEN** no fingerprint unlocks the app until the passphrase was entered, and the app explains why

### Requirement: PIN rules
A PIN SHALL have at least 6 digits, be entered twice when it is set, and apply only to the phone on which it was set. It MUST NOT be part of the vault file.

#### Scenario: PIN too short
- **WHEN** the user sets a PIN of 5 digits
- **THEN** the app rejects it and names the minimum length

#### Scenario: Second phone
- **WHEN** the same vault is opened on a second phone
- **THEN** that phone asks for the passphrase and does not know the PIN

### Requirement: Limited PIN attempts
After 5 wrong PINs in a row the app SHALL disable the PIN until the passphrase was entered. Restarting the app or the phone MUST NOT reset the count.

#### Scenario: Fifth wrong PIN
- **WHEN** the user enters the fifth wrong PIN in a row
- **THEN** the app accepts no further PIN and asks for the passphrase

#### Scenario: Restart between attempts
- **WHEN** the user enters 4 wrong PINs, restarts the phone and enters another wrong PIN
- **THEN** the app asks for the passphrase

#### Scenario: Correct PIN resets the count
- **WHEN** the user enters the correct PIN after 3 wrong ones
- **THEN** the app is unlocked and 5 attempts are available again

### Requirement: Automatic lock
The app SHALL lock itself when it was in the background for the chosen time: immediately, 1 minute or 5 minutes, with 1 minute as the default.

#### Scenario: Short switch to another app
- **WHEN** the user returns after 30 seconds with the default setting
- **THEN** the app is still unlocked

#### Scenario: Time exceeded
- **WHEN** the user returns after 2 minutes with the default setting
- **THEN** the app is locked

#### Scenario: Left while the vault opens
- **WHEN** the user leaves the app while the vault is being opened, and the chosen time passes before that has finished
- **THEN** the app is locked, and the vault does not stay open in the background

#### Scenario: Passphrase typed but not used
- **WHEN** the user types the passphrase on the unlock screen, leaves the app and somebody opens it again
- **THEN** the field is empty

### Requirement: Lock now
The app SHALL let the user lock it at any time.

#### Scenario: Manual lock
- **WHEN** the user chooses to lock the app
- **THEN** the unlock screen is shown immediately

### Requirement: Hidden from screenshots
The app SHALL block screenshots and screen recording of its content and hide its content in the app switcher.

#### Scenario: App switcher
- **WHEN** the user opens the app switcher while codes are shown
- **THEN** the app's preview shows no codes or accounts

#### Scenario: Screenshot
- **WHEN** the user takes a screenshot while the app is open
- **THEN** the picture contains no content of the app

### Requirement: Excluded from device backups
The app SHALL exclude its data from Android's cloud backup and device transfer.

#### Scenario: Transfer to a new phone
- **WHEN** the user moves to a new phone with Android's transfer
- **THEN** the app starts there without a vault and offers to open one
