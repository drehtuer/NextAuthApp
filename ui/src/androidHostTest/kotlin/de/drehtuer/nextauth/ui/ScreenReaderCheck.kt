package de.drehtuer.nextauth.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isRoot
import kotlin.test.assertEquals

/** Checks what a screen reader needs in each window that is shown: a name for each control, and a heading. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.assertUsableWithScreenReader() {
    val windows = onAllNodes(isRoot()).fetchSemanticsNodes().map { root -> root.withChildren().toList() }
    assertEquals(emptyList(), windows.flatMap { withoutName(it) + withoutHeading(it) })
}

private fun withoutName(window: List<SemanticsNode>) =
    window.filter { it.isControl() && it.spokenName().isBlank() }.map { "without a name: ${it.config}" }

/** The search has its field in place of a title, and a menu has none. */
private fun withoutHeading(window: List<SemanticsNode>): List<String> {
    val names = window.map { it.spokenName() }.filter { it.isNotBlank() }
    val needsNone = names.isEmpty() ||
        window.any {
            SemanticsProperties.IsPopup in it.config || it.spokenName().startsWith("Search all folders")
        }
    val hasHeading = window.any { SemanticsProperties.Heading in it.config }
    return if (needsNone || hasHeading) emptyList() else listOf("without a heading: $names")
}

private fun SemanticsNode.withChildren(): Sequence<SemanticsNode> =
    sequenceOf(this) + children.asSequence().flatMap { it.withChildren() }

private fun SemanticsNode.isControl() =
    SemanticsActions.OnClick in config || SemanticsProperties.ToggleableState in config

private fun SemanticsNode.spokenName(): String {
    val texts = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
    return (config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + texts).joinToString(" ")
}
