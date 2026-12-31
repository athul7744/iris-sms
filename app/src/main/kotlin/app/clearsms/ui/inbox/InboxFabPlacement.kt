package app.clearsms.ui.inbox

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Where the inbox's compose action lives for the current window. */
enum class FabPlacement {
    /** The main button, floating over the list's bottom-end corner. */
    FLOATING,

    /**
     * An icon action in the app bar (first, before Search and Settings):
     * the compose affordance stays one tap away but no longer floats over
     * list content it would obscure.
     */
    APP_BAR,
}

/**
 * Pure rule: a floating button must not cover a list control at rest.
 *
 * The button floats over the list's bottom-end corner and covers a
 * [FabFootprint]-high strip there: 48dp plus the Scaffold's 16dp margin.
 * The inbox's top banners (see [InboxBannerSlot]) keep their controls at
 * their trailing edge, so a window too short to hold the chrome, the
 * tallest banner and the button one above the other would hide them.
 *
 * The condition is the WINDOW HEIGHT, not the orientation: a tablet in
 * landscape is not short, a phone in portrait split-screen is. Multi-window
 * is handled for free: the height is the app's own window.
 *
 * In the floating case the list also carries [listBottomPadding], so every
 * row can be scrolled fully clear of the button.
 *
 * Why relocate rather than hide: the FAB already yields while a snackbar
 * is up, because composing is never urgent while an undo is on offer. But
 * a short window is the device's steady state, and composing is the
 * inbox's primary action - it must stay one tap away, so it moves instead
 * of vanishing.
 */
object InboxFabPlacement {
    /** The button (48dp) plus the Scaffold's 16dp margin. */
    val FabFootprint: Dp = 64.dp

    /** Status bar (24) + top bar (53) + pills (66) + floating bar and its margin (68) + gesture inset (24). */
    val RestChrome: Dp = 235.dp

    /**
     * The OTP banner at font scale 2.0 with linear sp scaling, list gutter
     * included: 8 + 12 + 32 + 88 + 12 = 152dp - the tallest single banner
     * the inbox stacks at the top of the list.
     */
    val TallestBannerAtRest: Dp = 152.dp

    /**
     * Material's compact-height boundary. The chrome, tallest banner and
     * button need 451dp, so any window at or above this holds all three;
     * every phone in landscape (360-448dp) is below it.
     */
    val ShortWindowLimit: Dp = 480.dp

    /**
     * Bottom contentPadding of the list while the FAB floats: the footprint
     * plus a gutter, so a row that ends
     * under the FAB can always be scrolled above it.
     */
    val ListClearance: Dp = 88.dp

    /** The compose action's home for a window of [windowHeight]. */
    fun placement(windowHeight: Dp): FabPlacement = if (windowHeight < ShortWindowLimit) FabPlacement.APP_BAR else FabPlacement.FLOATING

    /** The list's bottom clearance: [ListClearance] under a floating FAB, nothing when nothing floats. */
    fun listBottomPadding(placement: FabPlacement): Dp =
        when (placement) {
            FabPlacement.FLOATING -> ListClearance
            FabPlacement.APP_BAR -> 0.dp
        }

    /**
     * Whether a control that ends [controlBottom] below the top of a
     * content area [contentHeight] tall lies in the FAB's footprint - the
     * geometric fact the rule above is built on, kept pure so the measured
     * cases can be asserted.
     */
    fun inFootprint(
        contentHeight: Dp,
        controlTop: Dp,
        controlBottom: Dp,
    ): Boolean = controlBottom > contentHeight - FabFootprint && controlTop < contentHeight
}
