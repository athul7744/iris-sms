package app.clearsms.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/** Opens and closes in place: a card's details, a list's older rows. Closed, it takes no room. */
@Composable
fun Unfold(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = expandVertically(Motion.move()) + fadeIn(Motion.change()),
        exit = shrinkVertically(Motion.move()) + fadeOut(Motion.change()),
    ) {
        Column(content = content)
    }
}

/** Points down when closed and turns to point up. The row it is on says what a tap does. */
@Composable
fun TurningArrow(expanded: Boolean) {
    val turn = animateFloatAsState(if (expanded) 180f else 0f, Motion.move(), label = "arrow")
    Icon(
        imageVector = Icons.Outlined.ExpandMore,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.graphicsLayer { rotationZ = turn.value },
    )
}

/**
 * Fades in each time [key] changes, never when first shown. The old content
 * goes at once, so a hidden balance is never left to fade out on screen.
 */
@Composable
fun Modifier.fadeInOn(key: Any?): Modifier {
    val first = remember { booleanArrayOf(true) }
    val shown = remember(key) { Animatable(if (first[0]) 1f else 0f).also { first[0] = false } }
    LaunchedEffect(shown) {
        if (shown.value < 1f) shown.animateTo(1f, Motion.change())
    }
    return graphicsLayer { alpha = shown.value }
}

/**
 * For a lazy list's row that can come, go or move. Not for rows that open in
 * place, or rows below them: those would trail behind the opening one.
 */
fun LazyItemScope.movingItem(): Modifier =
    Modifier.animateItem(fadeInSpec = Motion.change(), placementSpec = Motion.move(), fadeOutSpec = Motion.change())
