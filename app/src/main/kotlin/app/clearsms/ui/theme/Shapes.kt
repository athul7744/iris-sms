package app.clearsms.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 20dp for cards, 28dp for sheets, 16dp for inputs, 13dp for pills and buttons. */
val ClearSmsShapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(13.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

/**
 * The logo's bubble: rounded, with a tight corner at the start. Marks what
 * came as a message: a sender you cannot answer, a card that opens an SMS.
 */
fun bubbleShape(radius: Dp = 20.dp) = RoundedCornerShape(topStart = radius, topEnd = radius, bottomEnd = radius, bottomStart = 5.dp)
