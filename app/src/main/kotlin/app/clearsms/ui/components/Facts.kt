package app.clearsms.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.clearsms.ui.theme.AppSection
import app.clearsms.ui.theme.LocalBuiltInPaletteDark
import app.clearsms.ui.theme.bubbleShape

/**
 * What the app read from a message, beside the message: an amount wears
 * Money's colour ([AppSection.FINANCE]), a date Due's ([AppSection.ALERTS]).
 */
@Composable
fun FactTag(
    text: String,
    home: AppSection,
    modifier: Modifier = Modifier,
) {
    val dark = LocalBuiltInPaletteDark.current
    val colors = MaterialTheme.colorScheme
    val own = if (dark == true) home.dark else home.light
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 18.sp),
        fontWeight = FontWeight.Bold,
        // Wallpaper colours replace every tab's own.
        color = if (dark == null) colors.onSecondaryContainer else own.accent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            modifier
                .background(if (dark == null) colors.secondaryContainer else own.tint, RoundedCornerShape(9.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** Today, Yesterday, a date, or a group's name; [trailing] is a count or a total. */
@Composable
fun GroupHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing?.invoke()
    }
}

/** Messages folded into one card: the bar from the logo sits above it. */
@Composable
fun StackedCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth(0.62f).height(5.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape))
        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
            shape = bubbleShape(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            content = content,
        )
    }
}

/** A row's icon in a rounded tile. */
@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: Color = MaterialTheme.colorScheme.onSurface,
) {
    Box(modifier.size(44.dp).background(container, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(21.dp))
    }
}
