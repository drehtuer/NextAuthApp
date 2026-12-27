package de.drehtuer.nextauth.ui.lock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.lock.FingerprintSupport
import de.drehtuer.nextauth.domain.lock.MIN_PIN_LENGTH
import de.drehtuer.nextauth.domain.lock.PinProblem
import de.drehtuer.nextauth.domain.lock.QuickUnlock
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.ui.common.FrameWithoutBar
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SecretField
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_fingerprint
import de.drehtuer.nextauth.ui.icons.ic_key
import de.drehtuer.nextauth.ui.icons.ic_pin
import org.jetbrains.compose.resources.DrawableResource

/** @param onBack leads back from the choice, or is null at the first start */
@Composable
internal fun QuickUnlockSetupScreen(model: QuickUnlockSetupModel, onBack: (() -> Unit)?) {
    Steps(model, onBack)
    model.asking?.let {
        UnlockAgainDialog(
            it,
            "Unlock to change this",
            "Whoever changes how the app is unlocked can open all your codes.",
            model::cancelAsking,
        )
    }
}

@Composable
private fun Steps(model: QuickUnlockSetupModel, onBack: (() -> Unit)?) = when {
    model.isEnteringPin -> PinStep(model)
    onBack == null -> FrameWithoutBar(sides = 16.dp, bottom = { Confirm(model) }) {
        Text(
            "How do you want to unlock?",
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineLarge,
        )
        Text(
            "For this phone only. Your passphrase always works too.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
        Methods(model)
    }
    else -> ScreenFrame("Quick unlock", onBack, bottom = { Confirm(model) }) {
        Explanation("Choose how to open the app on this phone.")
        Methods(model)
    }
}

@Composable
private fun Explanation(text: String) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun Confirm(model: QuickUnlockSetupModel) = MainButton(
    when (model.selected) {
        QuickUnlockMethod.FINGERPRINT -> "Use the fingerprint"
        QuickUnlockMethod.PIN -> "Choose a PIN"
        QuickUnlockMethod.NONE -> "Use only the passphrase"
    },
    isBusy = model.isBusy,
    onClick = model::confirm,
)

@Composable
private fun Methods(model: QuickUnlockSetupModel) {
    model.failed?.let { ProblemBanner(notSetUpNotice(it)) }
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) {
        Method(
            model,
            QuickUnlockMethod.FINGERPRINT,
            Res.drawable.ic_fingerprint,
            model.fingerprint.problemText ?: "Fast and safe.",
            isPossible = model.fingerprint == FingerprintSupport.AVAILABLE,
        )
        Method(
            model,
            QuickUnlockMethod.PIN,
            Res.drawable.ic_pin,
            "At least $MIN_PIN_LENGTH digits. Weaker than the fingerprint: someone could watch you type it.",
        )
        Method(
            model,
            QuickUnlockMethod.NONE,
            Res.drawable.ic_key,
            "Type the whole passphrase each time.",
        )
    }
}

@Composable
private fun Method(
    model: QuickUnlockSetupModel,
    method: QuickUnlockMethod,
    icon: DrawableResource,
    text: String,
    isPossible: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val isSelected = model.selected == method
    Surface(
        selected = isSelected,
        onClick = { model.select(method) },
        modifier = Modifier.fillMaxWidth().semantics { role = Role.RadioButton },
        enabled = isPossible,
        shape = MaterialTheme.shapes.large,
        color = if (isSelected) colors.primaryContainer else colors.surfaceContainer,
        contentColor = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        border = BorderStroke(2.dp, colors.primary).takeIf { isSelected },
    ) {
        Row(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            SilentIcon(icon, tint = if (isSelected) colors.onPrimaryContainer else colors.onSurface)
            Column(Modifier.weight(1f)) {
                Text(
                    method.title,
                    color = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                )
                Text(
                    if (model.active == method) "$text Active now." else text,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (isPossible) RadioButton(isSelected, onClick = null)
        }
    }
}

@Composable
private fun PinStep(model: QuickUnlockSetupModel) = ScreenFrame(
    "Choose a PIN",
    model::stepBack,
    bottom = {
        MainButton(
            "Use this PIN",
            isEnabled = model.pin.text.isNotEmpty() && model.repetition.text.isNotEmpty(),
            isBusy = model.isBusy,
            onClick = model::confirmPin,
        )
    },
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(model) { focus.requestFocus() }
    val problem = model.pinProblem.current
    model.failed?.let { ProblemBanner(notSetUpNotice(it)) }
    Explanation(
        "At least $MIN_PIN_LENGTH digits. The PIN works only on this phone. After ${QuickUnlock.MAX_ATTEMPTS} wrong " +
            "tries, it is off until you enter your passphrase.",
    )
    SecretField(
        "PIN",
        model.pin,
        Modifier.focusRequester(focus),
        problem?.takeIf { it != PinProblem.DIFFERENT }?.text,
        isPassphrase = false,
    )
    SecretField(
        "Repeat the PIN",
        model.repetition,
        problem = problem?.takeIf { it == PinProblem.DIFFERENT }?.text,
        isPassphrase = false,
        onEnter = model::confirmPin,
    )
}
