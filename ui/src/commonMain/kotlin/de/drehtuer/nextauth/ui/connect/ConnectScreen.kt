package de.drehtuer.nextauth.ui.connect

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.nextcloud.LoginEvent
import de.drehtuer.nextauth.domain.nextcloud.LoginState
import de.drehtuer.nextauth.domain.nextcloud.PreviousConnection
import de.drehtuer.nextauth.ui.common.DetailRow
import de.drehtuer.nextauth.ui.common.EdgeButton
import de.drehtuer.nextauth.ui.common.InfoBanner
import de.drehtuer.nextauth.ui.common.InputField
import de.drehtuer.nextauth.ui.common.LargeCard
import de.drehtuer.nextauth.ui.common.MainButton
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.PlainButton
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.RowGroup
import de.drehtuer.nextauth.ui.common.ScreenFrame
import de.drehtuer.nextauth.ui.common.SuccessCard
import de.drehtuer.nextauth.ui.common.Waiting
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_login
import de.drehtuer.nextauth.ui.icons.ic_open_link
import de.drehtuer.nextauth.ui.icons.ic_sync_ok
import de.drehtuer.nextauth.ui.sync.CONNECT_NEXTCLOUD
import de.drehtuer.nextauth.ui.sync.serverText

/** @param onBack leaves the screen, which cancels a login that is not done */
@Composable
internal fun ConnectScreen(model: ConnectModel, onBack: () -> Unit, onOpenLink: (String) -> Unit) {
    val pages = model.pages
    LaunchedEffect(model, pages) { pages.collect(onOpenLink) }
    when (val state = model.state.collectAsState().value) {
        is LoginState.ChoosingPath -> PlaceScreen(model, state, onBack)
        is LoginState.CheckingPath ->
            if (model.hasVault) Saving("Uploading…") else Checking(state.account.serverUrl, onBack = null)
        is LoginState.ExistingVault -> ExistingVaultScreen(model, state, onBack)
        // The first vault of the phone leads to the next screen by itself.
        is LoginState.Done -> if (model.hasVault) Connected(model, onBack)
        else -> LoggingIn(model, state, onBack)
    }
}

/** The steps until the user has allowed the access. */
@Composable
private fun LoggingIn(model: ConnectModel, state: LoginState, onBack: () -> Unit) = when (state) {
    is LoginState.EnteringUrl -> {
        val previous = model.previous
        if (previous != null && state == LoginState.EnteringUrl(previous.serverUrl)) {
            SignInAgain(model, previous, onBack)
        } else {
            Address(model, state, onBack)
        }
    }
    is LoginState.Initiating -> Checking(state.serverUrl, onBack)
    is LoginState.WaitingForBrowser -> Browser(model, state, onBack)
    is LoginState.Polling -> Checking(state.serverUrl, onBack.takeIf { state.renewed == null })
    is LoginState.Expired -> Expired(model, onBack)
    else -> Unit
}

@Composable
private fun Checking(server: String, onBack: (() -> Unit)?) =
    Waiting("Checking ${serverText(server)}…", title = CONNECT_NEXTCLOUD, onBack = onBack)

/** While the vault of the phone is uploaded or merged. */
@Composable
internal fun Saving(text: String) =
    Waiting(text, "Your codes on this phone are safe if the connection breaks.", CONNECT_NEXTCLOUD)

@Composable
private fun Address(model: ConnectModel, state: LoginState.EnteringUrl, onBack: () -> Unit) {
    val problem = state.problem.takeIf { model.triedAddress.current != null }
    ScreenFrame(
        CONNECT_NEXTCLOUD,
        onBack,
        bottom = {
            MainButton(
                if (problem == null) "Go on" else "Try again",
                isEnabled = model.address.text.isNotBlank(),
                onClick = model::confirmAddress,
            )
        },
    ) {
        val focus = remember { FocusRequester() }
        LaunchedEffect(model) { focus.requestFocus() }
        if (problem == null) {
            Text(
                "Keep a copy on your Nextcloud",
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                "The encrypted file goes to your own server, and from there to your other devices. Your passphrase " +
                    "stays with you.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        InputField(
            "Address of your Nextcloud",
            model.address,
            KeyboardType.Uri,
            problem?.text,
            "For example cloud.example.org",
            modifier = Modifier.focusRequester(focus),
            onEnter = model::confirmAddress,
        )
    }
}

@Composable
private fun SignInAgain(model: ConnectModel, previous: PreviousConnection, onBack: () -> Unit) =
    ScreenFrame(CONNECT_NEXTCLOUD, onBack) {
        LargeCard(Res.drawable.ic_login, signInNotice(previous.serverUrl)) {
            MainButton("Log in with the browser", Modifier, onClick = { model.dispatch(LoginEvent.UrlConfirmed) })
        }
        RowGroup {
            DetailRow("Server", serverText(previous.serverUrl))
            DetailRow("File", previous.path.toString())
        }
    }

@Composable
private fun Browser(model: ConnectModel, state: LoginState.WaitingForBrowser, onCancel: () -> Unit) = ScreenFrame(
    CONNECT_NEXTCLOUD,
    onCancel,
    bottom = {
        EdgeButton("Open the login page again", onClick = { model.dispatch(LoginEvent.PageRequested) })
        PlainButton("Cancel", onClick = onCancel)
    },
) {
    val problem = state.problem
    when {
        problem != null -> ProblemBanner(Notice(problem.text, ""))
        state.notGranted -> InfoBanner(Notice("Access is not allowed yet. Confirm it in the browser.", ""))
    }
    LargeCard(
        Res.drawable.ic_open_link,
        Notice(
            "Log in with your browser",
            "Allow access for NextAuth there, then come back. You never type your Nextcloud password into this app.",
        ),
    ) { MainButton("Check now", Modifier, onClick = { model.dispatch(LoginEvent.CheckRequested) }) }
    Text(
        "The connection is waiting, even if the app locks meanwhile.",
        Modifier.padding(horizontal = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun Expired(model: ConnectModel, onBack: () -> Unit) = ScreenFrame(CONNECT_NEXTCLOUD, onBack) {
    LargeCard(
        Res.drawable.ic_login,
        Notice("The login has expired", "A login is valid for 20 minutes. Nothing has changed."),
    ) { MainButton("Start again", Modifier, onClick = { model.dispatch(LoginEvent.StartOver) }) }
}

@Composable
private fun Connected(model: ConnectModel, onDone: () -> Unit) =
    ScreenFrame(CONNECT_NEXTCLOUD, bottom = { MainButton("Done", onClick = onDone) }) {
        val status = model.status.collectAsState().value
        SuccessCard(
            Notice("Connected", "Every change goes to your Nextcloud from now on."),
            Res.drawable.ic_sync_ok,
        )
        RowGroup {
            DetailRow("Server", serverText(status.account?.serverUrl.orEmpty()))
            DetailRow("Account", status.account?.loginName.orEmpty())
            DetailRow("File", status.path?.toString().orEmpty())
        }
    }
