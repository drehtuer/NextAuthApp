package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_back
import de.drehtuer.nextauth.ui.icons.ic_close

/**
 * A screen with a [title] whose content scrolls.
 *
 * @param onBack leads back, or is null if the screen has no way back
 * @param isClosed whether the way back closes something, such as an input, instead of leading to the screen before
 * @param gap between the parts of the content
 * @param actions the icons at the right of the title
 * @param bottom the buttons at the lower end of the screen, below the content if this needs the whole height
 */
@Composable
internal fun ScreenFrame(
    title: String,
    onBack: (() -> Unit)? = null,
    isClosed: Boolean = false,
    gap: Dp = 16.dp,
    actions: @Composable RowScope.() -> Unit = {},
    bottom: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) = Scaffold(topBar = { TopBar(title, onBack, isClosed, actions = actions) }) { padding ->
    ScrollingContent(padding, PaddingValues(16.dp, 8.dp), gap, bottom, content)
}

/** A screen without a title bar, for what comes before the user has a vault that is open. The [sides] stay free. */
@Composable
internal fun FrameWithoutBar(
    sides: Dp = 24.dp,
    bottom: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) = Scaffold { padding -> ScrollingContent(padding, PaddingValues(sides, 24.dp), 16.dp, bottom, content) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    isClosed: Boolean = false,
    backLabel: String = if (isClosed) "Close" else "Back",
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    actions: @Composable RowScope.() -> Unit = {},
) = TopAppBar(
    title = {
        Text(
            title,
            Modifier.semantics { heading() },
            // The bar has only one line. A large title gets a little smaller before it is cut off.
            autoSize = TextAutoSize.StepBased(MIN_TITLE_SIZE, MaterialTheme.typography.titleLarge.fontSize)
                .takeIf { isFontLarge() },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    },
    navigationIcon = {
        if (onBack != null) {
            IconAction(if (isClosed) Res.drawable.ic_close else Res.drawable.ic_back, backLabel, onClick = onBack)
        }
    },
    actions = actions,
    colors = colors,
)

private val MIN_TITLE_SIZE = 16.sp

/** The [content] at the upper and the [bottom] at the lower end. If there is no room for both, they scroll. */
@Composable
private fun ScrollingContent(
    bars: PaddingValues,
    margin: PaddingValues,
    gap: Dp,
    bottom: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize().padding(bars).consumeWindowInsets(bars).imePadding()) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(margin),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap), content = content)
        Column(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.spacedBy(8.dp), content = bottom)
    }
}
