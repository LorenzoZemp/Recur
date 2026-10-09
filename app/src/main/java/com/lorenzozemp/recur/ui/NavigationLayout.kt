package com.lorenzozemp.recur.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lorenzozemp.recur.ui.theme.RecurDimens

/** Where the toolbar and add button sit, chosen from the size of the window. */
enum class NavigationLayout {
    /** Phones and folded phones: the pill centred along the bottom. */
    Centered,

    /** Wide and upright (an unfolded phone or tablet in portrait): the pill along the bottom, pushed into a corner. */
    HorizontalCorner,

    /** Wide and on its side: the pill stood on end in a bottom corner, icons only. */
    VerticalCorner;

    val isWide: Boolean get() = this != Centered

    companion object {
        /** Windows at least this wide count as wide. Material's medium width class starts here. */
        val WideMinWidth = 600.dp

        fun forWindow(width: Dp, height: Dp): NavigationLayout = when {
            width < WideMinWidth -> Centered
            // A square window keeps the labelled pill, since it has the room for it.
            width > height -> VerticalCorner
            else -> HorizontalCorner
        }
    }
}

/**
 * How far the content column moves away from the upright toolbar.
 *
 * The column is centred and at most [RecurDimens.contentMaxWidth] wide. When
 * the margin beside it is wide enough for the toolbar, nothing moves and this
 * is zero. Otherwise it is the width of the lane the toolbar needs, so rows
 * never end up underneath it. [availableWidth] is the window's width inside
 * any cutout or system bars.
 */
fun toolbarLaneInset(availableWidth: Dp): Dp {
    val lane = ToolbarCornerMargin + RecurDimens.toolbar + RecurDimens.space3
    val margin = (availableWidth - RecurDimens.contentMaxWidth) / 2
    return if (margin >= lane) 0.dp else lane
}

/**
 * Whether this device can ever show the toolbar in a corner the person would
 * want to choose: a tablet, or a phone that unfolds. A folded phone reports a
 * phone-sized screen, so the hinge is what gives it away. Ordinary phones are
 * left out even though landscape is wide, to keep their settings short.
 */
fun canChooseToolbarSide(smallestScreenWidthDp: Int, hasHinge: Boolean): Boolean =
    hasHinge || smallestScreenWidthDp >= NavigationLayout.WideMinWidth.value

/** Gap between a corner toolbar and the edges of the screen. */
val ToolbarCornerMargin = RecurDimens.space7
