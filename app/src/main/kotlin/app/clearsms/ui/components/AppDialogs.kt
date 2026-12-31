package app.clearsms.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** A short question in the middle of the screen. Anything longer goes in an [AppSheet]. */
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        title = title,
        text = text,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = colors.surfaceContainer,
        textContentColor = colors.onSurface,
    )
}

/** The bare sheet, for a form or a list with a layout of its own. Most use [AppSheet]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBottomSheet(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        content = content,
    )
}

/**
 * A choice or a form, sliding up from the bottom. The title and buttons stay
 * put; [text] scrolls itself when it can be long.
 */
@Composable
fun AppSheet(
    onDismissRequest: () -> Unit,
    title: String,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    text: @Composable () -> Unit,
) {
    AppBottomSheet(onDismissRequest) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(bottom = 12.dp).semantics { heading() },
            )
            Box(Modifier.weight(1f, fill = false)) { text() }
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Passes its width on, so each button fills the row.
                val row = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                Box(row, propagateMinConstraints = true) { confirmButton() }
                dismissButton?.let { Box(row, propagateMinConstraints = true) { it() } }
            }
        }
    }
}

/**
 * The button that does what a dialog asks about; Cancel and Close stay plain
 * text buttons. [destructive] marks one that deletes something.
 */
@Composable
fun DialogButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = Modifier.pressScale(source, WIDE_PRESS),
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors =
            if (destructive) {
                ButtonDefaults.buttonColors(containerColor = colors.error.copy(alpha = 0.14f), contentColor = colors.error)
            } else {
                ButtonDefaults.buttonColors()
            },
        interactionSource = source,
        content = content,
    )
}

/** How far a wide button gives: less than a small one, whose edges move less. */
internal const val WIDE_PRESS = 0.97f

/** A second choice beside the main button: filled like a tile, never outlined. */
@Composable
fun QuietButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = modifier.pressScale(source, WIDE_PRESS),
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        interactionSource = source,
        content = content,
    )
}

/** The calendar step of every date and time picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDatePickerDialog(
    state: DatePickerState,
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
) {
    val colors =
        DatePickerDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            dividerColor = Color.Transparent,
        )
    DatePickerDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        shape = MaterialTheme.shapes.extraLarge,
        colors = colors,
    ) {
        DatePicker(state = state, colors = colors)
    }
}

/** The clock step, shown inside an [AppAlertDialog]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTimePicker(state: TimePickerState) {
    val colors = MaterialTheme.colorScheme
    TimePicker(
        state = state,
        colors =
            TimePickerDefaults.colors(
                clockDialColor = colors.surfaceVariant,
                periodSelectorBorderColor = Color.Transparent,
                periodSelectorSelectedContainerColor = colors.primary,
                periodSelectorSelectedContentColor = colors.onPrimary,
                periodSelectorUnselectedContainerColor = colors.surfaceVariant,
                periodSelectorUnselectedContentColor = colors.onSurfaceVariant,
                timeSelectorSelectedContainerColor = colors.primaryContainer,
                timeSelectorSelectedContentColor = colors.onPrimaryContainer,
                timeSelectorUnselectedContainerColor = colors.surfaceVariant,
                timeSelectorUnselectedContentColor = colors.onSurface,
            ),
    )
}

/** Every drop-down menu in the app, on the same surface as [AppAlertDialog]. */
@Composable
fun AppDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        // Wide enough to read as a menu and to tap, however short its names.
        modifier = Modifier.widthIn(min = 200.dp),
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 8.dp,
        content = content,
    )
}
