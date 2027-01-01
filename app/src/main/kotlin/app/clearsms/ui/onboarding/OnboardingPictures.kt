package app.clearsms.ui.onboarding

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.clearsms.R
import app.clearsms.ui.theme.bubbleShape

/** True once the page is on screen, so its picture moves in when someone gets there. */
@Composable
internal fun rememberArrived(onScreen: Boolean): Boolean {
    var arrived by remember { mutableStateOf(false) }
    LaunchedEffect(onScreen) { if (onScreen) arrived = true }
    return arrived
}

/** Fades and rises in, later for a higher [order]. */
@Composable
private fun Modifier.arrive(
    arrived: Boolean,
    order: Int,
): Modifier {
    val shown by animateFloatAsState(
        targetValue = if (arrived) 1f else 0f,
        animationSpec = tween(durationMillis = 380, delayMillis = order * 130),
        label = "arrive",
    )
    return graphicsLayer {
        alpha = shown
        translationY = (1f - shown) * 28.dp.toPx()
    }
}

/**
 * The launcher icon's mark, drawn so its rainbow can grow: [filled] runs from
 * nothing to the whole arc. Same shapes and colours as ic_launcher_foreground.
 */
@Composable
internal fun IrisMark(
    filled: Float,
    width: Dp,
    modifier: Modifier = Modifier,
    bubble: Float = 1f,
) {
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Canvas(modifier.width(width).aspectRatio(MARK_WIDTH / MARK_HEIGHT)) {
        val unit = size.width / MARK_WIDTH
        val center = Offset(12f * unit, 11.9f * unit)
        val stroke = Stroke(1.62f * unit, cap = StrokeCap.Round)
        ARCS.forEach { (radius, color) ->
            val r = radius * unit
            val corner = Offset(center.x - r, center.y - r)
            drawArc(track, 180f, 180f, false, corner, Size(r * 2, r * 2), style = stroke)
            if (filled > 0f) drawArc(color, 180f, 180f * filled.coerceAtMost(1f), false, corner, Size(r * 2, r * 2), style = stroke)
        }
        val round = CornerRadius(4f * unit)
        val path =
            Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = Rect(center, 4f * unit),
                        topLeft = round,
                        topRight = round,
                        bottomRight = round,
                        bottomLeft = CornerRadius(1.12f * unit),
                    ),
                )
            }
        scale(bubble, center) { drawPath(path, BUBBLE) }
    }
}

/** The mark drawing itself: the bubble pops up, then the rainbow opens over it. */
@Composable
internal fun WelcomePicture(arrived: Boolean) {
    val bubble by animateFloatAsState(
        targetValue = if (arrived) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "bubble",
    )
    val rainbow by animateFloatAsState(
        targetValue = if (arrived) 1f else 0f,
        animationSpec = tween(durationMillis = 900, delayMillis = 250),
        label = "rainbow",
    )
    IrisMark(filled = rainbow, width = 232.dp, bubble = bubble)
}

@Composable
internal fun InboxPicture(arrived: Boolean) =
    Examples {
        Example(
            Icons.Outlined.Person,
            stringResource(R.string.onboarding_example_friend),
            stringResource(R.string.onboarding_example_friend_text),
            Modifier.arrive(arrived, 0),
        )
        Example(
            Icons.Outlined.Key,
            stringResource(R.string.onboarding_example_code),
            EXAMPLE_CODE,
            Modifier.arrive(arrived, 1),
            strong = true,
        )
        Example(
            Icons.Outlined.Sell,
            stringResource(R.string.onboarding_example_offer),
            stringResource(R.string.onboarding_example_offer_text),
            Modifier.arrive(arrived, 2),
        )
    }

/** Bars without amounts: the currency depends on the country. */
@Composable
internal fun MoneyPicture(arrived: Boolean) =
    Examples {
        Column(
            modifier =
                Modifier
                    .arrive(arrived, 0)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.large)
                    .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            listOf(R.string.category_shopping to 0.86f, R.string.category_food to 0.58f, R.string.category_transport to 0.34f)
                .forEachIndexed { index, (label, share) ->
                    val grown by animateFloatAsState(
                        targetValue = if (arrived) share else 0f,
                        animationSpec = tween(durationMillis = 700, delayMillis = 200 + index * 130),
                        label = "bar",
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
                        Box(Modifier.fillMaxWidth().height(12.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)) {
                            Box(Modifier.fillMaxWidth(grown).height(12.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                        }
                    }
                }
        }
    }

@Composable
internal fun DuePicture(arrived: Boolean) =
    Examples {
        Example(
            Icons.Outlined.LocalShipping,
            stringResource(R.string.onboarding_example_parcel),
            stringResource(R.string.onboarding_example_parcel_when),
            Modifier.arrive(arrived, 0),
        )
        Example(
            Icons.Outlined.Bolt,
            stringResource(R.string.onboarding_example_bill),
            stringResource(R.string.onboarding_example_bill_when),
            Modifier.arrive(arrived, 1),
            strong = true,
        )
        Example(
            Icons.Outlined.Train,
            stringResource(R.string.onboarding_example_trip),
            stringResource(R.string.onboarding_example_trip_when),
            Modifier.arrive(arrived, 2),
        )
    }

/** The title and text below say what these show, so a screen reader skips them. */
@Composable
private fun Examples(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth().clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

@Composable
private fun Example(
    icon: ImageVector,
    title: String,
    text: String,
    modifier: Modifier,
    strong: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(if (strong) colors.primaryContainer else colors.surfaceContainerLow, bubbleShape())
                .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(42.dp).background(if (strong) colors.primary else colors.surfaceContainerHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (strong) colors.onPrimary else colors.primary,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (strong) colors.onPrimaryContainer else colors.onSurface)
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (strong) colors.onPrimaryContainer else colors.onSurfaceVariant,
            )
        }
    }
}

private const val EXAMPLE_CODE = "482 913"

/** The mark's box on the icon's 24 grid: the rainbow's width, from its top to the bubble's foot. */
private const val MARK_WIDTH = 24f
private const val MARK_HEIGHT = 16.4f

private val BUBBLE = Color(0xFF5CCDBD)
private val ARCS = listOf(5.66f to Color(0xFFF0B94A), 8.13f to Color(0xFFBBA6FF), 10.6f to Color(0xFF7CC4FF))
