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
 * never end up underneath it. [edgeInset] is any cutout or system bar on the
 * toolbar's side of the screen.
 */
fun toolbarLaneInset(windowWidth: Dp, edgeInset: Dp): Dp {
    val lane = edgeInset + ToolbarCornerMargin + RecurDimens.toolbar + RecurDimens.space5
    val margin = (windowWidth - RecurDimens.contentMaxWidth) / 2
    return if (margin >= lane) 0.dp else lane
}

/** Gap between a corner toolbar and the edges of the screen. */
val ToolbarCornerMargin = RecurDimens.space7
