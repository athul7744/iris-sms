package app.clearsms.ui.components

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The single source of truth for avatar geometry.
 *
 * People are round. A sender you cannot answer - a bank, a shop - has the
 * logo's bubble corner ([machineShape]).
 *
 * Every avatar in the app - contact photos, bundled logos, generated brand
 * tiles, category-glyph tiles and letter avatars - clips to one of the two shapes at one
 * of exactly two sanctioned diameters: [size] for list rows and headers,
 * and [compactSize] for dense card corners,
 * where a full-size avatar overwhelms the label text next to it. CIRCULAR
 * was chosen because contact photos are conventionally circular in Android
 * messaging UIs, and the bundled bank/brand marks are designed on circular
 * or square fields that crop cleanly into a circle.
 *
 * Call sites must not invent other shapes or diameters: [shapeFor]
 * and [sizeFor] decide.
 */
object AvatarDefaults {
    /** A person. */
    val shape: Shape = CircleShape

    /** A bank, shop or service. */
    val machineShape: Shape = RoundedCornerShape(topStart = 13.dp, topEnd = 13.dp, bottomEnd = 13.dp, bottomStart = 4.dp)

    /** The standard avatar diameter (inbox rows, conversation, search, finance). */
    val size: Dp = 44.dp

    /**
     * The compact diameter for avatars sitting inline with label-size card
     * text - same circle, smaller visual weight.
     */
    val compactSize: Dp = 28.dp

    /** Logos and brand tiles are always a [machine]; a photo is always a person; a letter can be either. */
    fun shapeFor(
        style: AvatarStyle,
        machine: Boolean = false,
    ): Shape =
        when (style) {
            AvatarStyle.PHOTO -> shape
            AvatarStyle.PLAIN -> if (machine) machineShape else shape
            AvatarStyle.BUNDLED, AvatarStyle.BRAND, AvatarStyle.BRAND_MARK -> machineShape
        }

    /** Every avatar variant renders with the same [size]. */
    fun sizeFor(
        @Suppress("UNUSED_PARAMETER") style: AvatarStyle,
    ): Dp = size
}
