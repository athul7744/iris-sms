package app.clearsms.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import app.clearsms.R

/**
 * Something with a menu of its own, opened by holding it. The menu comes up
 * where the finger is, so no action needs a reach to the top of the screen.
 * [content] handles the press itself and decides when [menuOpen] turns true.
 */
@Composable
fun PressMenuBox(
    menuOpen: Boolean,
    onDismiss: () -> Unit,
    menu: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var pressedAt by remember { mutableStateOf(IntOffset.Zero) }
    // A list row pays for a menu only once it has shown one.
    var used by remember { mutableStateOf(false) }
    if (menuOpen && !used) used = true
    Box(
        modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    // Only watches: the press still reaches the row.
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Press) {
                        pressedAt =
                            event.changes
                                .first()
                                .position
                                .round()
                    }
                }
            }
        },
    ) {
        content()
        if (used) {
            Box(Modifier.offset { pressedAt }) {
                AppDropdownMenu(expanded = menuOpen, onDismissRequest = onDismiss, content = menu)
            }
        }
    }
}

/**
 * The entries of a menu, in groups that each serve one purpose, with a thin
 * line between two groups. An empty group leaves no line.
 */
@Composable
fun <T> MenuGroups(
    groups: List<List<T>>,
    entry: @Composable (T) -> Unit,
) {
    groups.filter { it.isNotEmpty() }.forEachIndexed { index, group ->
        if (index > 0) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
        group.forEach { entry(it) }
    }
}

/** One action of a menu: a picture and its name. [danger] draws it red: what it does cannot be taken for another action. */
@Composable
fun MenuAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val red = MaterialTheme.colorScheme.error
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        enabled = enabled,
        colors = if (danger) MenuDefaults.itemColors(textColor = red, leadingIconColor = red) else MenuDefaults.itemColors(),
        onClick = onClick,
    )
}

/** The way from one item's menu to picking several. */
@Composable
fun SelectMoreAction(onClick: () -> Unit) = MenuAction(stringResource(R.string.action_select_more), Icons.Outlined.Checklist, onClick)
