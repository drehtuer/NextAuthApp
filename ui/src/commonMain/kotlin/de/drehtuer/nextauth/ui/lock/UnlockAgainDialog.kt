package de.drehtuer.nextauth.ui.lock

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import de.drehtuer.nextauth.domain.lock.AccessResult
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.ui.common.InfoBanner
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.PlainButton
import de.drehtuer.nextauth.ui.common.Question
import de.drehtuer.nextauth.ui.common.SecretField

/** Asks the user to unlock again for what the [title] and the [reason] say. */
@Composable
internal fun UnlockAgainDialog(model: UnlockAgainModel, title: String, reason: String, onCancel: () -> Unit) {
    // The fingerprint has its own prompt of the system.
    LaunchedEffect(model) { model.askForFingerprint() }
    Question(
        title,
        "Cancel",
        onCancel,
        confirm = {
            when (model.method) {
                QuickUnlockMethod.FINGERPRINT ->
                    MainButton("Use the fingerprint", Modifier, onClick = model::askForFingerprint)
                // The keys have their own button.
                QuickUnlockMethod.PIN -> Unit
                QuickUnlockMethod.NONE -> MainButton(
                    "Unlock",
                    Modifier,
                    isEnabled = model.passphrase.text.isNotEmpty(),
                    onClick = model::confirmPassphrase,
                )
            }
        },
        other = {
            if (model.method != QuickUnlockMethod.NONE) {
                PlainButton("Use the passphrase", Modifier, onClick = model::usePassphrase)
            }
        },
    ) {
        Text(reason)
        when (model.method) {
            QuickUnlockMethod.FINGERPRINT -> model.rejection?.text?.let { Text(it) }
            QuickUnlockMethod.PIN -> PinPad(model.pin, model.rejection?.text, model::confirmPin)
            QuickUnlockMethod.NONE -> PassphraseInput(model)
        }
    }
}

@Composable
private fun PassphraseInput(model: UnlockAgainModel) {
    val quickUnlock = model.quickUnlock
    val unavailable = unavailableNotice(quickUnlock.method).takeIf { model.rejection == AccessResult.NotAvailable }
    (quickUnlock.passphraseReason?.notice ?: unavailable)?.let { InfoBanner(it) }
    SecretField(
        "Passphrase",
        model.passphrase,
        problem = model.passphraseProblem.current,
        onEnter = model::confirmPassphrase,
    )
}
