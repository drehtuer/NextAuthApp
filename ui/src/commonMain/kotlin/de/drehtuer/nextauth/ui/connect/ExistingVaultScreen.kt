package de.drehtuer.nextauth.ui.connect

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.nextcloud.ConnectProblem
import de.drehtuer.nextauth.domain.nextcloud.FoundVault
import de.drehtuer.nextauth.domain.nextcloud.LoginEvent
import de.drehtuer.nextauth.domain.nextcloud.LoginState
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.ui.common.CheckboxLine
import de.drehtuer.nextauth.ui.common.DetailRow
import de.drehtuer.nextauth.ui.common.InputField
import de.drehtuer.nextauth.ui.common.LargeCard
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.PlainButton
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.RowGroup
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SecretField
import de.drehtuer.nextauth.ui.common.SilentIcon
import de.drehtuer.nextauth.ui.common.Waiting
import de.drehtuer.nextauth.ui.common.WarningBanner
import de.drehtuer.nextauth.ui.common.dateTimeText
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_check
import de.drehtuer.nextauth.ui.icons.ic_close
import de.drehtuer.nextauth.ui.icons.ic_sync_ok
import de.drehtuer.nextauth.ui.sync.CONNECT_NEXTCLOUD
import de.drehtuer.nextauth.ui.theme.LocalSyncColors
import de.drehtuer.nextauth.ui.vault.notice
import org.jetbrains.compose.resources.DrawableResource

/** Lets the user choose the place of the file on the server. */
@Composable
internal fun PlaceScreen(model: ConnectModel, state: LoginState.ChoosingPath, onBack: () -> Unit) = ScreenFrame(
    "Where to keep the file",
    onBack,
    bottom = {
        MainButton("Use this place", isEnabled = model.path.text.isNotBlank(), onClick = model::confirmPath)
    },
) {
    val server = state.account.serverUrl
    state.enteredServer?.let { WarningBanner(otherAddressNotice(it, server)) }
    val problem = state.problem.takeIf { model.triedPath.current != null || it == ConnectProblem.AccessRejected }
    problem?.notice(path = null, server, isPhoneEmpty = !model.hasVault)?.let { notice ->
        val action = "Log in with the browser".takeIf { problem == ConnectProblem.AccessRejected }
        ProblemBanner(notice, action) { model.logInAgain(server) }
    }
    Text(
        if (model.hasVault) {
            "NextAuth creates this file. Missing folders are created too."
        } else {
            "NextAuth opens this file on your phone."
        },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyLarge,
    )
    InputField(
        "File on your Nextcloud",
        model.path,
        KeyboardType.Uri,
        "Enter a file name that ends with .kdbx, such as NextAuth/auth.kdbx"
            .takeIf { problem == ConnectProblem.InvalidPath },
        "Change it only if you want another place",
        onEnter = model::confirmPath,
    )
}

/** The place already has a vault, which is opened on an empty phone, or merged with the one that is there. */
@Composable
internal fun ExistingVaultScreen(model: ConnectModel, state: LoginState.ExistingVault, onBack: () -> Unit) = when {
    state.isBusy ->
        if (state.found.isPhoneEmpty) {
            Waiting(
                "Opening the vault…",
                title = CONNECT_NEXTCLOUD,
            )
        } else {
            Saving("Merging the vaults…")
        }
    model.isEnteringPassphrase -> PassphraseOfVault(model, state, onBack)
    else -> Found(model, state, onBack)
}

@Composable
private fun Found(model: ConnectModel, state: LoginState.ExistingVault, onBack: () -> Unit) {
    val isPhoneEmpty = state.found.isPhoneEmpty
    ScreenFrame(
        CONNECT_NEXTCLOUD,
        onBack,
        bottom = {
            MainButton(if (isPhoneEmpty) "Open this vault" else "Merge the two", onClick = model::useExisting)
            PlainButton("Choose another place", onClick = { model.dispatch(LoginEvent.OtherPath) })
        },
    ) {
        val notice = if (isPhoneEmpty) {
            Notice("Your vault is already there", "Open it on this phone with its passphrase.")
        } else {
            Notice(
                "There is a vault already",
                "You can merge it with the one on this phone. All entries of both are kept, and nothing is replaced.",
            )
        }
        LargeCard(Res.drawable.ic_sync_ok, notice)
        RowGroup {
            DetailRow("File", state.path.toString())
            DetailRow("Last changed", state.found.lastChanged?.let(::dateTimeText).orEmpty())
        }
    }
}

@Composable
private fun PassphraseOfVault(model: ConnectModel, state: LoginState.ExistingVault, onBack: () -> Unit) {
    val changesPassphrase = state.found.changesPassphrase
    ScreenFrame(
        if (state.found.isPhoneEmpty) "Open the vault" else "Merge the vaults",
        onBack,
        bottom = {
            MainButton(
                if (state.found.isPhoneEmpty) "Open" else "Merge",
                isEnabled = model.passphrase.text.isNotEmpty() && (model.isUnderstood || !changesPassphrase),
                onClick = model::confirmPassphrase,
            )
            if (!state.found.isPhoneEmpty) PlainButton("Cancel", onClick = onBack)
        },
    ) {
        val focus = remember { FocusRequester() }
        LaunchedEffect(model) { focus.requestFocus() }
        val problem = state.problem
        problem?.notice(state.path, state.account.serverUrl, state.found.isPhoneEmpty)?.let { ProblemBanner(it) }
        val isWrong = problem == ConnectProblem.WrongPassphrase && model.triedPassphrase.current != null
        SecretField(
            "Passphrase of the vault on Nextcloud",
            model.passphrase,
            Modifier.focusRequester(focus),
            DecodeProblem.WRONG_PASSPHRASE.notice.title.takeIf { isWrong },
            // With a checkbox, the user has to see it first.
            onEnter = if (changesPassphrase) null else model::confirmPassphrase,
        )
        if (changesPassphrase) PassphraseChanges(model)
    }
}

private val FoundVault.changesPassphrase: Boolean get() = !isPhoneEmpty && !hasSamePassphrase

/** Says which passphrase is left after merging. */
@Composable
private fun PassphraseChanges(model: ConnectModel) {
    val colors = MaterialTheme.colorScheme
    val syncColors = LocalSyncColors.current
    Text(
        "It is different from the one you use on this phone. After merging:",
        Modifier.padding(horizontal = 8.dp),
        style = MaterialTheme.typography.bodyLarge,
    )
    RowGroup {
        PassphraseRow(
            Res.drawable.ic_check,
            syncColors.okContainer,
            syncColors.onOkContainer,
            "The Nextcloud passphrase",
            "opens the vault everywhere, also here",
        )
        HorizontalDivider(Modifier.padding(start = 72.dp))
        PassphraseRow(
            Res.drawable.ic_close,
            colors.surfaceVariant,
            colors.onSurface,
            "The passphrase of this phone",
            "no longer works",
        )
    }
    Text(
        "Fingerprint or PIN stay as they are.",
        Modifier.padding(horizontal = 8.dp),
        color = colors.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
    CheckboxLine("I know the Nextcloud passphrase", model.isUnderstood) { model.isUnderstood = it }
}

@Composable
private fun PassphraseRow(icon: DrawableResource, background: Color, foreground: Color, title: String, text: String) =
    Row(
        Modifier.fillMaxWidth().padding(16.dp, 12.dp).semantics(mergeDescendants = true) {},
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).background(background, CircleShape), Alignment.Center) {
            SilentIcon(icon, tint = foreground)
        }
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
