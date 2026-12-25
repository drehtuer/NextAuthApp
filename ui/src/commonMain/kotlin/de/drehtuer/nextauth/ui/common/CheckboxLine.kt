package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_check

private val SHAPE = RoundedCornerShape(4.dp)

/** A checkbox that can be switched on its whole line, with its [problem] below. */
@Composable
internal fun CheckboxLine(text: String, isChecked: Boolean, problem: String? = null, onChange: (Boolean) -> Unit) =
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(isChecked, role = Role.Checkbox, onValueChange = onChange),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tick(isChecked, isWrong = problem != null)
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
        problem?.let { ProblemText(it) }
    }

/** Only the box. What it belongs to handles the taps. */
@Composable
internal fun Tick(isChecked: Boolean, isWrong: Boolean = false) = MaterialTheme.colorScheme.run {
    val look = if (isChecked) {
        Modifier.background(primary, SHAPE)
    } else {
        Modifier.border(2.dp, if (isWrong) error else onSurfaceVariant, SHAPE)
    }
    Box(Modifier.size(20.dp).then(look), Alignment.Center) {
        if (isChecked) SilentIcon(Res.drawable.ic_check, Modifier.size(16.dp), onPrimary)
    }
}
