package app.clearsms.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.clearsms.R
import app.clearsms.ui.components.TooltipIconButton

/** The app bar of a screen opened from another one: Back, a name and a hairline. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailTopBar(
    title: @Composable () -> Unit,
    onBack: () -> Unit,
    backLabel: String = stringResource(R.string.action_back),
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column {
        TopAppBar(
            title = title,
            expandedHeight = TopBarHeight,
            navigationIcon = {
                TooltipIconButton(label = backLabel, onClick = onBack, icon = Icons.AutoMirrored.Outlined.ArrowBack)
            },
            actions = actions,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** The title row of every screen that is not a conversation. */
val TopBarHeight = 52.dp

/** The name in a [DetailTopBar], in the style of the tabs' titles. */
@Composable
fun DetailTitle(text: String) {
    val style = MaterialTheme.typography.headlineSmall
    Text(
        text = titleWithDot(text),
        style = style,
        autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = style.fontSize),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.semantics { heading() },
    )
}
