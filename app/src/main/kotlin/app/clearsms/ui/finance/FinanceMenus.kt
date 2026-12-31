package app.clearsms.ui.finance

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.clearsms.R
import app.clearsms.ui.components.AppDropdownMenu
import app.clearsms.ui.components.TooltipIconButton

/** The title bar's money in or out filter. The icon takes the accent while it narrows the list. */
@Composable
internal fun FilterMenu(
    /** Names in order; the first shows everything. */
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        TooltipIconButton(
            label = stringResource(R.string.finance_filter_action),
            onClick = { open = true },
            icon = Icons.Outlined.Tune,
            tint = if (selectedIndex > 0) MaterialTheme.colorScheme.primary else null,
        )
        AppDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEachIndexed { index, name ->
                val isSelected = index == selectedIndex
                DropdownMenuItem(
                    text = { Text(name) },
                    leadingIcon = { if (isSelected) Icon(Icons.Outlined.Check, contentDescription = null) },
                    onClick = {
                        open = false
                        onSelect(index)
                    },
                    modifier = Modifier.semantics { selected = isSelected },
                )
            }
        }
    }
}

/** A title bar menu with one entry. [description] replaces its name for a screen reader. */
@Composable
internal fun MoreMenu(
    text: String,
    onClick: () -> Unit,
    description: String = text,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        TooltipIconButton(
            label = stringResource(R.string.action_more_options),
            onClick = { open = true },
            icon = Icons.Outlined.MoreVert,
        )
        AppDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(text) },
                onClick = {
                    open = false
                    onClick()
                },
                modifier = Modifier.semantics { contentDescription = description },
            )
        }
    }
}
