package app.clearsms.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import app.clearsms.R
import app.clearsms.ui.components.AppDropdownMenu
import app.clearsms.ui.components.TooltipIconButton

/**
 * The ONE search button and overflow menu shared by every top-level tab
 * (Inbox, Finance, Alerts), so the three screens cannot drift apart. The
 * menu holds Settings, below any [menuItems] the tab adds; each of those gets
 * a call that closes the menu.
 *
 * [TooltipIconButton] already enforces the 48dp minimum touch target and
 * reveals the label on long-press.
 */
@Composable
fun SearchSettingsActions(
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    menuItems: @Composable ColumnScope.(close: () -> Unit) -> Unit = {},
) {
    TooltipIconButton(
        label = stringResource(R.string.action_search),
        onClick = onSearch,
        icon = Icons.Outlined.Search,
    )
    Box {
        var open by remember { mutableStateOf(false) }
        TooltipIconButton(
            label = stringResource(R.string.action_more_options),
            onClick = { open = true },
            icon = Icons.Outlined.MoreVert,
        )
        AppDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            menuItems { open = false }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_settings)) },
                leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                onClick = {
                    open = false
                    onSettings()
                },
            )
        }
    }
}
