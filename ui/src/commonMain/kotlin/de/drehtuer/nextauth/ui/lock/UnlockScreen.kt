package de.drehtuer.nextauth.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.lock.AccessResult
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.QuickUnlock
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.ui.common.AppLogo
import de.drehtuer.nextauth.ui.common.EdgeButton
import de.drehtuer.nextauth.ui.common.FrameWithoutBar
import de.drehtuer.nextauth.ui.common.InfoBanner
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.PlainButton
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.SecretField
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.common.Waiting
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_fingerprint

private const val TITLE = "NextAuth is locked"
private const val USE_PASSPHRASE = "Use the passphrase"
private const val TRY_AGAIN = "Try again"

/** From this font size on, the logo makes room for the text. */
private const val LARGE_FONT = 1.5f

@Composable
internal fun UnlockScreen(model: UnlockModel) {
    val state = model.state.collectAsState().value
    when {
        state !is LockState.Locked -> Waiting("Opening your vault…")
        model.removal.step == RemovalStep.Running -> Waiting("Removing the vault…")
        else -> {
            val notice = model.vaultNotice(state)
            if (notice == null) Locked(model, state) else NotOpening(model, state.isDamaged, notice)
            model.removal.step?.let { RemovalDialog(model.removal, it, state.isDamaged) }
        }
    }
}

private val LockState.Locked.isDamaged: Boolean
    get() = problem == DecodeProblem.DAMAGED || problem == DecodeProblem.UNKNOWN_FORMAT

/** The passphrase does not help, because the vault itself is the problem. */
@Composable
private fun NotOpening(model: UnlockModel, isDamaged: Boolean, notice: Notice) = FrameWithoutBar {
    val remove = "Remove it from this phone"
    Title(if (isDamaged) "The vault is damaged" else TITLE)
    ProblemBanner(notice)
    if (isDamaged) {
        MainButton(remove, onClick = model.removal::ask)
        PlainButton(TRY_AGAIN, onClick = model::tryAgain)
    } else {
        MainButton(TRY_AGAIN, onClick = model::tryAgain)
        PlainButton(remove, onClick = model.removal::ask)
    }
}

@Composable
private fun Locked(model: UnlockModel, state: LockState.Locked) {
    val method = model.method(state.quickUnlock)
    val forgotten: @Composable (Modifier) -> Unit = {
        PlainButton("Forgot your passphrase?", it, onClick = model.removal::ask)
    }
    FrameWithoutBar(
        bottom = {
            when (method) {
                QuickUnlockMethod.FINGERPRINT -> {
                    FingerprintButton(model::askForFingerprint)
                    EdgeButton(USE_PASSPHRASE) { model.preferPassphrase(true) }
                    forgotten(Modifier.fillMaxWidth())
                }
                QuickUnlockMethod.PIN -> {
                    PinPad(model.pin, model.rejection?.text, model::confirmPin)
                    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        PlainButton(USE_PASSPHRASE, Modifier) { model.preferPassphrase(true) }
                        forgotten(Modifier)
                    }
                }
                QuickUnlockMethod.NONE -> forgotten(Modifier.fillMaxWidth())
            }
        },
    ) {
        Title(TITLE)
        if (model.removal.step == RemovalStep.Failed) {
            ProblemBanner(
                Notice("The vault was not removed", "It is still on this phone, and nothing has changed."),
                TRY_AGAIN,
                model.removal::remove,
            )
        }
        when (method) {
            QuickUnlockMethod.FINGERPRINT -> model.rejection?.text?.let { Hint(it) }
            QuickUnlockMethod.PIN -> Unit
            QuickUnlockMethod.NONE -> PassphraseInput(model, state)
        }
    }
}

@Composable
private fun Title(text: String) = Column(
    Modifier.fillMaxWidth().padding(vertical = 16.dp),
    Arrangement.spacedBy(16.dp),
    Alignment.CenterHorizontally,
) {
    if (LocalDensity.current.fontScale < LARGE_FONT) AppLogo(Modifier.size(64.dp))
    Text(
        text,
        Modifier.semantics { heading() },
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.headlineMedium,
    )
}

@Composable
private fun Hint(text: String) = Text(
    text,
    Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    textAlign = TextAlign.Center,
    style = MaterialTheme.typography.bodyLarge,
)

@Composable
private fun FingerprintButton(onClick: () -> Unit) = Box(Modifier.fillMaxWidth(), Alignment.Center) {
    Column(
        Modifier.clip(MaterialTheme.shapes.extraLarge).clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterHorizontally,
    ) {
        val colors = MaterialTheme.colorScheme
        Box(Modifier.size(112.dp).background(colors.primaryContainer, CircleShape), Alignment.Center) {
            SilentIcon(Res.drawable.ic_fingerprint, Modifier.size(48.dp), colors.onPrimaryContainer)
        }
        Text(
            "Unlock with fingerprint",
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
        )
    }
}

@Composable
private fun PassphraseInput(model: UnlockModel, state: LockState.Locked) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(model) { focus.requestFocus() }
    val quickUnlock = state.quickUnlock
    val isUnavailable = model.rejection == AccessResult.NotAvailable
    (quickUnlock.passphraseReason?.notice ?: unavailableNotice(quickUnlock.method).takeIf { isUnavailable })
        ?.let { InfoBanner(it) }
    val isWrong = state.problem == DecodeProblem.WRONG_PASSPHRASE && model.triedPassphrase.current != null
    SecretField(
        "Passphrase",
        model.passphrase,
        Modifier.focusRequester(focus),
        "Wrong passphrase. You can try as often as you need.".takeIf { isWrong },
        onEnter = model::confirmPassphrase,
    )
    MainButton("Unlock", isEnabled = model.passphrase.text.isNotEmpty(), onClick = model::confirmPassphrase)
    if (quickUnlock.isUsable) OtherWay(quickUnlock, isUnavailable) { model.preferPassphrase(false) }
}

@Composable
private fun OtherWay(quickUnlock: QuickUnlock, isRetry: Boolean, onClick: () -> Unit) {
    val method = quickUnlock.method.text
    PlainButton(if (isRetry) "Try the $method again" else "Use the $method", onClick = onClick)
}
