package com.lorenzozemp.recur.ui

import androidx.compose.ui.unit.dp
import com.lorenzozemp.recur.data.ToolbarSide
import com.lorenzozemp.recur.ui.NavigationLayout.Centered
import com.lorenzozemp.recur.ui.NavigationLayout.HorizontalCorner
import com.lorenzozemp.recur.ui.NavigationLayout.VerticalCorner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which toolbar a window gets, and when the content has to step aside for it. */
class NavigationLayoutTest {
    @Test fun phonesAndFoldedPhonesKeepTheCentredPill() {
        assertEquals(Centered, NavigationLayout.forWindow(412.dp, 892.dp))
        assertEquals(Centered, NavigationLayout.forWindow(599.dp, 400.dp))
    }

    @Test fun wideUprightWindowsGetThePillInACorner() {
        assertEquals(HorizontalCorner, NavigationLayout.forWindow(600.dp, 900.dp))
        assertEquals(HorizontalCorner, NavigationLayout.forWindow(704.dp, 880.dp))
        // Exactly square still has room for the labelled pill.
        assertEquals(HorizontalCorner, NavigationLayout.forWindow(800.dp, 800.dp))
    }

    @Test fun wideWindowsOnTheirSideGetTheUprightPill() {
        assertEquals(VerticalCorner, NavigationLayout.forWindow(880.dp, 612.dp))
        assertEquals(VerticalCorner, NavigationLayout.forWindow(872.dp, 800.dp))
        // A regular phone turned sideways.
        assertEquals(VerticalCorner, NavigationLayout.forWindow(915.dp, 412.dp))
    }

    @Test fun contentStaysCentredWhenTheToolbarFitsInTheMargin() {
        // 880 wide leaves 120 beside a 640 column; the toolbar's lane is 24 + 64 + 8 = 96.
        assertEquals(0.dp, toolbarLaneInset(880.dp))
        assertEquals(0.dp, toolbarLaneInset(832.dp))
    }

    @Test fun contentStepsAsideWhenTheMarginIsTooNarrow() {
        assertEquals(96.dp, toolbarLaneInset(830.dp))
        assertEquals(96.dp, toolbarLaneInset(700.dp))
    }

    @Test fun onlyTabletsAndFoldablesGetToChooseASide() {
        // An ordinary phone, even though it is wide when turned sideways.
        assertFalse(canChooseToolbarSide(smallestScreenWidthDp = 412, hasHinge = false))
        // A folded phone reports its cover screen, so the hinge decides.
        assertTrue(canChooseToolbarSide(smallestScreenWidthDp = 412, hasHinge = true))
        assertTrue(canChooseToolbarSide(smallestScreenWidthDp = 600, hasHinge = false))
    }

    @Test fun toolbarSideIsStoredByKeyAndDefaultsToRight() {
        for (side in ToolbarSide.entries) assertEquals(side, ToolbarSide.fromStorageKey(side.storageKey))
        assertEquals(ToolbarSide.Right, ToolbarSide.fromStorageKey(null))
        assertEquals(ToolbarSide.Right, ToolbarSide.fromStorageKey("middle"))
    }
}
