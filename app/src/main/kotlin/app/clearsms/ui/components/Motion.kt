package app.clearsms.ui.components

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * The app's small movements, in one place so they feel alike. All of them
 * follow the phone's own animation setting, "Remove animations" included.
 */
object Motion {
    /** A colour or an icon changing where it is. */
    fun <T> change(): FiniteAnimationSpec<T> = tween(180)

    /** Something moving to a new place: a row closing a gap, a card unfolding. */
    fun <T> move(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)

    /** Something answering a tap, with a little bounce. */
    fun <T> tap(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
}

/**
 * Gives under the finger and springs back. For buttons, pills and tiles, not
 * for full-width rows, which show a ripple. [source] is the one passed to the
 * clickable itself. Only draws, so nothing around it is laid out again.
 */
@Composable
fun Modifier.pressScale(
    source: InteractionSource,
    pressed: Float = 0.95f,
): Modifier {
    val held by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if (held) pressed else 1f, Motion.tap(), label = "press")
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
