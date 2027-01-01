package app.clearsms.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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

/** One action of a menu: a picture and its name. */
@Composable
fun MenuAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        enabled = enabled,
        onClick = onClick,
    )
}

/** The way from one item's menu to picking several. */
@Composable
fun SelectMoreAction(onClick: () -> Unit) = MenuAction(stringResource(R.string.action_select_more), Icons.Outlined.Checklist, onClick)
