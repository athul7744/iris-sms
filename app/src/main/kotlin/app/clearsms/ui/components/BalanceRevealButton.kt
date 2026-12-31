package app.clearsms.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.clearsms.R
import app.clearsms.ui.theme.bubbleShape

/** What a screen's reveal eye shows for a (gated, revealed) pair. */
enum class RevealButtonState {
    /** Balances are hidden: the eye offers "Show balances". */
    SHOW_REVEAL,

    /** Unlocked this session: the eye offers "Hide balances". */
    SHOW_HIDE,

    /** Setting is ON - nothing is masked, so no control at all. */
    NONE,
}

/** Pure visibility rule for the reveal eye, kept separate for JVM tests. */
object BalanceRevealButton {
    fun state(
        gated: Boolean,
        revealed: Boolean,
    ): RevealButtonState =
        when {
            !gated -> RevealButtonState.NONE
            revealed -> RevealButtonState.SHOW_HIDE
            else -> RevealButtonState.SHOW_REVEAL
        }

    internal val Size = 48.dp
}

/**
 * The one reveal control of a screen, floating at the bottom end where the
 * thumb reaches it. It stays after a reveal, as the only way to hide the
 * figures again by hand: a reveal otherwise lasts until the app leaves the
 * foreground.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BalanceRevealEye(
    state: RevealButtonState,
    onToggle: () -> Unit,
) {
    if (state == RevealButtonState.NONE) return
    val label =
        if (state == RevealButtonState.SHOW_REVEAL) {
            stringResource(R.string.balance_show_balances)
        } else {
            stringResource(R.string.balance_hide_balances)
        }
    val source = remember { MutableInteractionSource() }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        Surface(
            onClick = onToggle,
            // Named here, not on the icons: two of them are there while they change over.
            modifier =
                Modifier
                    .pressScale(source)
                    .size(BalanceRevealButton.Size)
                    .semantics {
                        role = Role.Button
                        contentDescription = label
                    },
            shape = bubbleShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.primary,
            interactionSource = source,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Crossfade(targetState = state, animationSpec = Motion.change(), label = "reveal eye") { shown ->
                    Icon(
                        if (shown == RevealButtonState.SHOW_HIDE) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = null,
                    )
                }
            }
        }
    }
}
