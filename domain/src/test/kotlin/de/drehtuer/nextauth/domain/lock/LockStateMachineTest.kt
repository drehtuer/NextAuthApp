package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.vault.DecodeProblem
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory

class LockStateMachineTest {
    private val pin = QuickUnlock(QuickUnlockMethod.PIN)
    private val usedPin = pin.copy(remainingAttempts = 2)
    private val blockedPin = QuickUnlock(QuickUnlockMethod.PIN, 0, PassphraseReason.TOO_MANY_ATTEMPTS)
    private val fingerprint = QuickUnlock(QuickUnlockMethod.FINGERPRINT)
    private val oldFingerprint = fingerprint.copy(passphraseReason = PassphraseReason.NEW_BIOMETRIC)
    private val none = QuickUnlock(QuickUnlockMethod.NONE)

    private val states = listOf(
        LockState.NoVault,
        LockState.Locked(usedPin),
        LockState.Locked(blockedPin),
        LockState.Locked(fingerprint, DecodeProblem.DAMAGED),
        LockState.Locked(oldFingerprint),
        LockState.Locked(none),
        LockState.Opening(usedPin),
        LockState.Opening(blockedPin),
        LockState.Opening(oldFingerprint),
        LockState.Unlocked(pin),
        LockState.Unlocked(usedPin),
        LockState.Unlocked(blockedPin),
        LockState.Unlocked(fingerprint),
        LockState.Unlocked(oldFingerprint),
        LockState.Unlocked(none),
    )

    private val events = listOf(
        LockEvent.VaultStored,
        LockEvent.PassphraseEntered,
        LockEvent.QuickUnlockAccepted,
        LockEvent.PinRejected(remainingAttempts = 1),
        LockEvent.PinRejected(remainingAttempts = 0),
        LockEvent.BiometricChanged,
        LockEvent.PassphraseConfirmed,
        LockEvent.VaultOpened,
        LockEvent.OpeningFailed(DecodeProblem.WRONG_PASSPHRASE),
        LockEvent.QuickUnlockChosen(QuickUnlockMethod.FINGERPRINT),
        LockEvent.LockRequested,
        LockEvent.BackgroundTimeExceeded,
        LockEvent.VaultRemoved,
    )

    /** All transitions. Every other pair of [states] and [events] is ignored. */
    private val transitions: Map<Pair<LockState, LockEvent>, LockState> = buildMap {
        put(LockState.NoVault to LockEvent.VaultStored, LockState.Unlocked(none))

        for (locked in states.filterIsInstance<LockState.Locked>()) {
            put(locked to LockEvent.PassphraseEntered, LockState.Opening(locked.quickUnlock))
            put(locked to LockEvent.VaultRemoved, LockState.NoVault)
        }
        val withPin = LockState.Locked(usedPin)
        put(withPin to LockEvent.QuickUnlockAccepted, LockState.Opening(usedPin))
        put(withPin to LockEvent.PinRejected(1), LockState.Locked(pin.copy(remainingAttempts = 1)))
        put(withPin to LockEvent.PinRejected(0), LockState.Locked(blockedPin))
        val withFingerprint = LockState.Locked(fingerprint, DecodeProblem.DAMAGED)
        put(withFingerprint to LockEvent.QuickUnlockAccepted, LockState.Opening(fingerprint))
        put(withFingerprint to LockEvent.BiometricChanged, LockState.Locked(oldFingerprint))

        for (opening in states.filterIsInstance<LockState.Opening>()) {
            val failed = LockEvent.OpeningFailed(DecodeProblem.WRONG_PASSPHRASE)
            put(opening to failed, LockState.Locked(opening.quickUnlock, DecodeProblem.WRONG_PASSPHRASE))
        }
        put(LockState.Opening(usedPin) to LockEvent.VaultOpened, LockState.Unlocked(pin))
        put(LockState.Opening(blockedPin) to LockEvent.VaultOpened, LockState.Unlocked(pin))
        put(LockState.Opening(oldFingerprint) to LockEvent.VaultOpened, LockState.Unlocked(oldFingerprint))

        for (unlocked in states.filterIsInstance<LockState.Unlocked>()) {
            put(unlocked to LockEvent.LockRequested, LockState.Locked(unlocked.quickUnlock))
            put(unlocked to LockEvent.BackgroundTimeExceeded, LockState.Locked(unlocked.quickUnlock))
            val chosen = LockEvent.QuickUnlockChosen(QuickUnlockMethod.FINGERPRINT)
            put(unlocked to chosen, LockState.Unlocked(fingerprint))
        }
        // Unlocking again for a single action counts the same attempts.
        for (withPin in listOf(pin, usedPin).map(LockState::Unlocked)) {
            put(withPin to LockEvent.PinRejected(1), LockState.Unlocked(pin.copy(remainingAttempts = 1)))
            put(withPin to LockEvent.PinRejected(0), LockState.Unlocked(blockedPin))
            put(withPin to LockEvent.QuickUnlockAccepted, LockState.Unlocked(pin))
            put(withPin to LockEvent.PassphraseConfirmed, LockState.Unlocked(pin))
        }
        put(LockState.Unlocked(blockedPin) to LockEvent.PassphraseConfirmed, LockState.Unlocked(pin))
        put(LockState.Unlocked(fingerprint) to LockEvent.BiometricChanged, LockState.Unlocked(oldFingerprint))
    }

    @TestFactory
    fun `every pair of state and event`(): List<DynamicTest> = states.flatMap { state ->
        events.map { event ->
            val expected = transitions[state to event] ?: state
            dynamicTest("$state, $event -> $expected") { assertEquals(expected, state.after(event)) }
        }
    }

    @Test
    fun `the app starts locked if there is a vault`() {
        assertEquals(LockState.Locked(usedPin), LockState.start(hasVault = true, usedPin))
        assertEquals(LockState.NoVault, LockState.start(hasVault = false, usedPin))
    }

    @Test
    fun `quick unlock is offered only while it can be used`() {
        assertTrue(usedPin.isUsable)
        assertTrue(fingerprint.isUsable)
        for (quickUnlock in listOf(none, blockedPin, oldFingerprint)) assertFalse(quickUnlock.isUsable)
    }
}
