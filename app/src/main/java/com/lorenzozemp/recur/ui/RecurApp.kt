package com.lorenzozemp.recur.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.CancellationException
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.content.pm.PackageManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.billing.TipEvent
import com.lorenzozemp.recur.data.ToolbarSide
import com.lorenzozemp.recur.ui.calendar.CalendarActions
import com.lorenzozemp.recur.ui.calendar.CalendarScreen
import com.lorenzozemp.recur.ui.detail.DetailSheetContent
import com.lorenzozemp.recur.ui.editor.DiscardChangesDialog
import com.lorenzozemp.recur.ui.editor.EditorActions
import com.lorenzozemp.recur.ui.editor.EditorSheetContent
import com.lorenzozemp.recur.ui.editor.EmojiPickerContent
import com.lorenzozemp.recur.ui.home.HomeScreen
import com.lorenzozemp.recur.ui.paper.LabelMinWidth
import com.lorenzozemp.recur.ui.paper.NavigationToolbar
import com.lorenzozemp.recur.ui.paper.PaperScreen
import com.lorenzozemp.recur.ui.paper.RecurTab
import com.lorenzozemp.recur.ui.settings.PrivacyScreen
import com.lorenzozemp.recur.ui.settings.SettingsActions
import com.lorenzozemp.recur.ui.settings.SettingsScreen
import com.lorenzozemp.recur.ui.spending.SpendingScreen
import com.lorenzozemp.recur.ui.paper.BackdropDefaults
import com.lorenzozemp.recur.ui.paper.BlurBehindWindow
import com.lorenzozemp.recur.ui.paper.GlassDefaults
import com.lorenzozemp.recur.ui.paper.GlassRim
import com.lorenzozemp.recur.ui.paper.GlassSnackbar
import com.lorenzozemp.recur.ui.paper.glassHairline
import com.lorenzozemp.recur.ui.paper.LocalGlassState
import com.lorenzozemp.recur.ui.paper.TopEdge
import com.lorenzozemp.recur.ui.paper.TopEdgeState
import com.lorenzozemp.recur.ui.paper.glassContent
import com.lorenzozemp.recur.ui.paper.paper
import com.lorenzozemp.recur.ui.paper.rememberGlassState
import com.lorenzozemp.recur.ui.theme.RecurDimens
import kotlinx.coroutines.launch

/**
 * The root of the UI: the four destinations on paper, the floating toolbar
 * over them, and the one sheet that can be open at a time.
 *
 * Sheets and the snackbar are owned here rather than by individual screens,
 * so every tab opens the same detail and editor the same way.
 */
@Composable
fun RecurApp(viewModel: RecurViewModel) {
    val state by viewModel.contentState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(RecurTab.Home) }
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    // Starts closed, so finished payments stay out of the way until asked for.
    var showEndedPayments by rememberSaveable { mutableStateOf(false) }
    val snackbars = remember { SnackbarHostState() }

    // Coming back to the app may mean a new day or a revoked permission.
    LifecycleResumeEffect(viewModel) {
        viewModel.onForeground()
        onPauseOrDispose { }
    }

    // Spending and Calendar have nothing to show, so deleting the last one returns to Home.
    SideEffect(state.isEmpty) {
        if (state.isEmpty && tab.needsSubscriptions) tab = RecurTab.Home
    }

    AppEvents(snackbars, viewModel)
    UndoSnackbar(snackbars, viewModel)

    val selectTab: (RecurTab) -> Unit = {
        // Tapping Settings again, or leaving it, returns it to its first screen.
        showPrivacy = false
        tab = it
    }
    val navigationLabel = stringResource(R.string.main_navigation)
    val navigationBarHeight = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val glass = rememberGlassState()
    val topEdge = remember { TopEdgeState() }
    val windowSize = LocalWindowInfo.current.containerDpSize

    CompositionLocalProvider(
        LocalContentColor provides MaterialTheme.colorScheme.onSurface,
        LocalGlassState provides glass,
    ) {
        Box(Modifier.fillMaxSize()) {
            // Phones keep the pill centred. Tablets, unfolded phones and landscape
            // move it into a bottom corner, and stand it on end when on their side.
            val layout = NavigationLayout.forWindow(windowSize.width, windowSize.height)
            val side = state.preferences.toolbarSide
            val upright = layout == NavigationLayout.VerticalCorner
            val onLeft = side == ToolbarSide.Left

            // Cutouts and a three-button navigation bar can sit down either side in landscape.
            val sideInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
            val density = LocalDensity.current
            val direction = LocalLayoutDirection.current
            val availableWidth = windowSize.width - with(density) {
                (sideInsets.getLeft(this, direction) + sideInsets.getRight(this, direction)).toDp()
            }
            val lane = if (upright) toolbarLaneInset(availableWidth) else 0.dp

            val toolbarBottom = navigationBarHeight + if (layout.isWide) ToolbarCornerMargin else RecurDimens.space5
            // The upright pill stands beside the content. Lying down, lists scroll
            // under it, so their last row needs room to clear it.
            val bottomClearance = if (upright) navigationBarHeight else toolbarBottom + RecurDimens.toolbar
            // Content sits in a centred column no wider than is comfortable to read.
            // The screens themselves span the whole width and take the margins as
            // padding, so their scrolling, and anything sliding sideways like a
            // swiped row, reaches the edge of the screen rather than the column.
            val margin = ((availableWidth - lane - RecurDimens.contentMaxWidth) / 2).coerceAtLeast(0.dp)

            // The paper is what the glass blurs, so the floating controls sit outside it.
            // Content runs up under the status bar, where the top edge frosts it.
            Box(
                Modifier
                    .fillMaxSize()
                    // The source must hold the paper itself, or the blur turns see-through.
                    .glassContent(glass)
                    .paper(showTexture = !state.preferences.useWallpaperColors)
                    .windowInsetsPadding(sideInsets)
                    .absolutePadding(left = if (onLeft) lane else 0.dp, right = if (onLeft) 0.dp else lane),
            ) {
                TabContent(
                    tab = tab,
                    state = state,
                    viewModel = viewModel,
                    topEdge = topEdge,
                    listPadding = PaddingValues(
                        start = margin,
                        top = statusBarHeight,
                        end = margin,
                        bottom = bottomClearance + RecurDimens.space8,
                    ),
                    showPrivacy = showPrivacy,
                    onShowPrivacy = { showPrivacy = it },
                    showEndedPayments = showEndedPayments,
                    onShowEndedPayments = { showEndedPayments = it },
                )
            }

            TopEdge(edge = topEdge, modifier = Modifier.align(Alignment.TopCenter))

            Box(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(sideInsets)
                    .absolutePadding(left = if (onLeft) lane else 0.dp, right = if (onLeft) 0.dp else lane),
            ) {
                SnackbarHost(
                    hostState = snackbars,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = RecurDimens.contentMaxWidth)
                        .padding(horizontal = RecurDimens.space3)
                        .padding(bottom = bottomClearance + if (upright) RecurDimens.space5 else RecurDimens.space3),
                ) { data ->
                    GlassSnackbar(data)
                }
            }

            NavigationToolbar(
                selected = tab,
                onSelect = selectTab,
                onAdd = viewModel::presentAdd,
                hasSubscriptions = !state.isEmpty,
                layout = layout,
                side = side,
                showLabel = availableWidth >= LabelMinWidth,
                modifier = Modifier
                    .align(
                        when {
                            !layout.isWide -> Alignment.BottomCenter
                            // Left and right are sides of the screen, whatever the language.
                            onLeft -> AbsoluteAlignment.BottomLeft
                            else -> AbsoluteAlignment.BottomRight
                        }
                    )
                    .windowInsetsPadding(sideInsets)
                    .padding(horizontal = if (layout.isWide) ToolbarCornerMargin else 0.dp)
                    .padding(bottom = toolbarBottom)
                    .semantics { contentDescription = navigationLabel },
            )
        }
    }

    SheetHost(viewModel, onSaved = { tab = RecurTab.Home })
    IssueDialog(viewModel)
}

/** The current destination's screen. Shared by the phone and wide layouts. */
@Composable
private fun TabContent(
    tab: RecurTab,
    state: RecurUiState,
    viewModel: RecurViewModel,
    topEdge: TopEdgeState,
    listPadding: PaddingValues,
    showPrivacy: Boolean,
    onShowPrivacy: (Boolean) -> Unit,
    showEndedPayments: Boolean,
    onShowEndedPayments: (Boolean) -> Unit,
) {
    // Preserves each tab's scroll position while visiting another tab.
    val tabStates = rememberSaveableStateHolder()
    tabStates.SaveableStateProvider(tab) {
        // Each screen scrolls its own list; the top edge frosts once it moves.
        when (tab) {
            RecurTab.Home -> {
                val listState = rememberLazyListState()
                SideEffect { if (state.isEmpty) topEdge.followNothing() else topEdge.follow(listState) }
                HomeScreen(
                    listState = listState,
                    state = state,
                    contentPadding = listPadding,
                    onOpen = viewModel::presentDetail,
                    onEdit = viewModel::presentEdit,
                    onDelete = viewModel::delete,
                    showEnded = showEndedPayments,
                    onShowEndedChange = onShowEndedPayments,
                )
            }
            RecurTab.Spending -> {
                val listState = rememberLazyListState()
                SideEffect { topEdge.follow(listState) }
                SpendingScreen(
                    listState = listState,
                    state = state,
                    contentPadding = listPadding,
                    onOpen = viewModel::presentDetail,
                    onEdit = viewModel::presentEdit,
                    onDelete = viewModel::delete,
                )
            }
            RecurTab.Settings -> SettingsDestination(
                state = state,
                viewModel = viewModel,
                topEdge = topEdge,
                listPadding = listPadding,
                showPrivacy = showPrivacy,
                onShowPrivacy = onShowPrivacy,
            )
            RecurTab.Calendar -> {
                val listState = rememberLazyListState()
                SideEffect { topEdge.follow(listState) }
                val actions = remember(viewModel) {
                    CalendarActions(
                        onMoveMonth = viewModel::moveCalendarMonth,
                        onSelectDate = viewModel::selectCalendarDate,
                        onMinimizedChange = viewModel::setCalendarMinimized,
                        onToday = viewModel::showCalendarToday,
                        onOpen = viewModel::presentDetail,
                    )
                }
                CalendarScreen(
                    listState = listState,
                    state = state,
                    contentPadding = listPadding,
                    actions = actions,
                )
            }
        }
    }
}

/**
 * Settings, with Privacy pushed over it.
 *
 * Privacy is its own sheet of paper lying on top. The back gesture shrinks
 * it under the finger so Settings shows around it before the swipe is
 * committed, and letting go either drops it back or carries it away.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsDestination(
    state: RecurUiState,
    viewModel: RecurViewModel,
    topEdge: TopEdgeState,
    listPadding: PaddingValues,
    showPrivacy: Boolean,
    onShowPrivacy: (Boolean) -> Unit,
) {
    // 0 is Settings alone, 1 is Privacy alone.
    val reveal = remember { Animatable(if (showPrivacy) 1f else 0f) }
    // Privacy leaves towards the side the swipe is heading: +1 right, -1 left.
    var exitDirection by remember { mutableFloatStateOf(1f) }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val outline = MaterialTheme.colorScheme.outlineVariant

    LaunchedEffect(showPrivacy) { reveal.animateTo(if (showPrivacy) 1f else 0f, spec) }

    PredictiveBackHandler(enabled = showPrivacy) { swipe ->
        try {
            swipe.collect { event ->
                exitDirection = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                // The finger only takes Privacy part of the way; committing does the rest.
                reveal.snapTo(1f - event.progress * PrivacyHeldShare)
            }
            onShowPrivacy(false)
        } catch (cancelled: CancellationException) {
            // The swipe was let go early, so Privacy settles back into place.
            scope.launch { reveal.animateTo(1f, spec) }
            throw cancelled
        }
    }

    // Each screen leaves the tree once fully hidden, so TalkBack never finds it.
    val settingsVisible by remember { derivedStateOf { reveal.value < 1f } }
    val privacyVisible by remember { derivedStateOf { reveal.value > 0f } }
    // Keeps Settings scrolled where it was while Privacy covers it.
    val saved = rememberSaveableStateHolder()

    // How far Privacy has shrunk under the finger, then how far it has left: each 0 to 1.
    fun leaving() = (1f - reveal.value / (1f - PrivacyHeldShare)).coerceIn(0f, 1f)

    Box(Modifier.fillMaxSize()) {
        if (settingsVisible) {
            saved.SaveableStateProvider("settings") {
                val context = LocalContext.current
                val hasHinge = remember(context) {
                    context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)
                }
                val showToolbarSide = canChooseToolbarSide(
                    smallestScreenWidthDp = LocalConfiguration.current.smallestScreenWidthDp,
                    hasHinge = hasHinge,
                )
                val scroll = rememberScrollState()
                SideEffect { if (!showPrivacy) topEdge.follow(scroll) }
                val currentOnShowPrivacy by rememberUpdatedState(onShowPrivacy)
                val actions = remember(viewModel, isRtl) {
                    SettingsActions(
                        onSortOrder = viewModel::setSortOrder,
                        onAppearance = viewModel::setAppearance,
                        onWallpaperColors = viewModel::setUseWallpaperColors,
                        onToolbarSide = viewModel::setToolbarSide,
                        onCurrency = viewModel::setCurrencyCode,
                        onReminders = viewModel::setRemindersEnabled,
                        onDismissSystemSettingsOffer = viewModel::dismissSystemSettingsOffer,
                        onBuyBeer = viewModel::buyBeer,
                        onOpenPrivacy = {
                            exitDirection = if (isRtl) -1f else 1f
                            currentOnShowPrivacy(true)
                        },
                    )
                }
                SettingsScreen(
                    scrollState = scroll,
                    state = state,
                    contentPadding = listPadding,
                    showToolbarSide = showToolbarSide,
                    // Dimmed while Privacy is over it, so the sheet on top stands out.
                    modifier = Modifier.graphicsLayer { alpha = 0.5f + 0.5f * leaving() },
                    actions = actions,
                )
            }
        }
        if (privacyVisible) {
            PaperScreen(
                showTexture = !state.preferences.useWallpaperColors,
                modifier = Modifier
                    .graphicsLayer {
                        val r = reveal.value
                        val h = ((1f - r) / PrivacyHeldShare).coerceIn(0f, 1f)
                        val l = (1f - r / (1f - PrivacyHeldShare)).coerceIn(0f, 1f)
                        if (h > 0f || l > 0f) {
                            val scale = 1f - 0.1f * h
                            scaleX = scale
                            scaleY = scale
                            translationX = exitDirection * (h * 48.dp.toPx() + l * 72.dp.toPx())
                            alpha = 1f - l
                        }
                        if (h > 0f) {
                            shape = RoundedCornerShape(RecurDimens.radiusSheet * h)
                            clip = true
                        } else {
                            clip = false
                        }
                    }
                    .drawWithCache {
                        val stroke = Stroke(2.dp.toPx())
                        onDrawWithContent {
                            drawContent()
                            val h = ((1f - reveal.value) / PrivacyHeldShare).coerceIn(0f, 1f)
                            if (h > 0f) {
                                // Paper on paper has no edge of its own, so the lifted sheet gets a hairline.
                                val corner = (RecurDimens.radiusSheet * h).toPx()
                                drawRoundRect(
                                    color = outline,
                                    alpha = h,
                                    cornerRadius = CornerRadius(corner),
                                    style = stroke,
                                )
                            }
                        }
                    },
            ) {
                val scroll = rememberScrollState()
                SideEffect { if (showPrivacy) topEdge.follow(scroll) }
                PrivacyScreen(
                    scrollState = scroll,
                    contentPadding = listPadding,
                    onBack = {
                        exitDirection = if (isRtl) -1f else 1f
                        onShowPrivacy(false)
                    },
                )
            }
        }
    }
}

/** The share of the Privacy transition the back swipe drives; the rest plays on release. */
private const val PrivacyHeldShare = 0.6f

/** Plays haptics and shows tip snackbars from the view model in a single effect. */
@Composable
private fun AppEvents(snackbars: SnackbarHostState, viewModel: RecurViewModel) {
    val haptics by rememberUpdatedState(LocalHapticFeedback.current)
    val currentSnackbars by rememberUpdatedState(snackbars)
    val thanks by rememberUpdatedState(stringResource(R.string.tip_thanks))
    val pending by rememberUpdatedState(stringResource(R.string.tip_pending))
    LaunchedEffect(viewModel) {
        launch {
            viewModel.feedback.collect { feedback ->
                haptics.performHapticFeedback(
                    when (feedback) {
                        RecurFeedback.Confirm -> HapticFeedbackType.Confirm
                        RecurFeedback.Reject -> HapticFeedbackType.Reject
                    }
                )
            }
        }
        launch {
            viewModel.tipMessages.collect { tip ->
                currentSnackbars.showSnackbar(
                    when (tip) {
                        TipEvent.Thanks -> thanks
                        TipEvent.Pending -> pending
                    }
                )
            }
        }
    }
}

/** Shows "Netflix deleted" with Undo while the view model holds a deleted subscription. */
@Composable
private fun UndoSnackbar(snackbars: SnackbarHostState, viewModel: RecurViewModel) {
    val deleted by viewModel.pendingUndoState.collectAsStateWithLifecycle()
    val deletedItem = deleted ?: return
    val message = stringResource(R.string.subscription_deleted, deletedItem.name)
    val undo = stringResource(R.string.action_undo)
    LaunchedEffect(deletedItem.id) {
        val result = snackbars.showSnackbar(message, actionLabel = undo, duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete() else viewModel.undoExpired()
    }
}

private val PaperSheetShape = RoundedCornerShape(topStart = RecurDimens.radiusSheet, topEnd = RecurDimens.radiusSheet)

/**
 * A bottom sheet with the app's corners and drag handle.
 *
 * A [fullHeight] sheet is solid paper over a blurred, dimmed backdrop. A part-height sheet is
 * glass: it can't blur the app from its own window, so its tint is solid, but it keeps glass's
 * lit top edge and sits over the dim without the blur.
 *
 * Content runs down behind the gesture bar instead of stopping above it, so a
 * scrolling list isn't cut off short of the screen's edge. The content then
 * adds that inset to its own padding.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PaperSheet(
    onDismissRequest: () -> Unit,
    sheetState: androidx.compose.material3.SheetState,
    fullHeight: Boolean,
    containerColor: Color = GlassDefaults.defaultTint(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val insets = BottomSheetDefaults.modalWindowInsets
    val sheetModifier = if (fullHeight) {
        Modifier
    } else {
        val hairline = GlassDefaults.style(opaque = true)
        Modifier.clip(PaperSheetShape).glassHairline(PaperSheetShape, hairline.hairlineColor, GlassRim.Top)
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = sheetModifier,
        sheetState = sheetState,
        shape = PaperSheetShape,
        containerColor = containerColor,
        scrimColor = BackdropDefaults.dim(),
        // Material's own handle slot adds a square press ripple and a "Drag
        // handle" tooltip, so the bar is drawn as plain content instead. The
        // sheet still drags from anywhere and still offers "dismiss" to TalkBack.
        dragHandle = null,
        contentWindowInsets = { insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal) },
    ) {
        if (fullHeight) BlurBehindWindow()
        BottomSheetDefaults.DragHandle(
            modifier = Modifier.align(Alignment.CenterHorizontally).clearAndSetSemantics { },
            color = MaterialTheme.colorScheme.outline,
        )
        content()
    }
}

private class ClosingFlag(var value: Boolean = false)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetCloseEffect(
    isClosed: Boolean,
    latestSheetState: State<SheetState?>,
    sheetState: androidx.compose.material3.SheetState,
    onClearClosing: () -> Unit,
) {
    val wasClosing = remember { ClosingFlag() }
    LaunchedEffect(isClosed) {
        if (isClosed) {
            wasClosing.value = true
            try {
                if (sheetState.isVisible) sheetState.hide()
            } finally {
                if (latestSheetState.value == null) onClearClosing()
            }
        } else if (wasClosing.value) {
            wasClosing.value = false
            sheetState.expand()
        }
    }
}

/**
 * Presents the detail sheet or the editor from the view model's sheet state.
 *
 * The sheet keeps drawing its last content while it slides away, so closing
 * never flashes an empty sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetHost(viewModel: RecurViewModel, onSaved: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    // Keep the last sheet mounted while it slides away, so Close, Save and Delete animate cleanly.
    var closingSheet by remember { mutableStateOf<SheetState?>(null) }
    val currentSheet = state.sheet
    SideEffect(currentSheet) {
        if (currentSheet != null) {
            closingSheet = currentSheet
        }
    }
    val sheet = currentSheet ?: closingSheet ?: return
    val latestSheetState = rememberUpdatedState(currentSheet)

    when (sheet) {
        is SheetState.Detail -> {
            val sheetState = rememberFullHeightSheetState()
            SheetCloseEffect(
                isClosed = currentSheet == null,
                latestSheetState = latestSheetState,
                sheetState = sheetState,
                onClearClosing = { closingSheet = null },
            )
            PaperSheet(
                onDismissRequest = {
                    closingSheet = null
                    viewModel.dismissSheet()
                },
                sheetState = sheetState,
                fullHeight = true,
                containerColor = colors.surfaceContainerLow,
            ) {
                DetailSheetContent(
                    subscription = sheet.subscription,
                    state = state,
                    onClose = viewModel::dismissSheet,
                    onEdit = { viewModel.presentEdit(sheet.subscription.id) },
                    onDelete = { viewModel.delete(sheet.subscription.id) },
                )
            }
        }

        is SheetState.Editor -> {
            val editor = sheet.editor
            var askToDiscard by rememberSaveable { mutableStateOf(false) }
            var isPickingEmoji by rememberSaveable { mutableStateOf(false) }
            // Swiping down, the back gesture and the close button all come
            // here, so unsaved typing is never lost without being asked.
            val currentEditor by rememberUpdatedState(editor)
            val currentOnSaved by rememberUpdatedState(onSaved)
            val requestClose = remember(viewModel) {
                { if (currentEditor.hasUnsavedChanges) askToDiscard = true else viewModel.dismissSheet() }
            }
            val unsaved by rememberUpdatedState(editor.hasUnsavedChanges)
            val sheetState = rememberFullHeightSheetState { target ->
                val closing = target == SheetValue.Hidden
                val blocked = closing && unsaved && latestSheetState.value != null
                if (blocked) askToDiscard = true
                !blocked
            }
            SheetCloseEffect(
                isClosed = currentSheet == null,
                latestSheetState = latestSheetState,
                sheetState = sheetState,
                onClearClosing = { closingSheet = null },
            )
            val actions = remember(viewModel) {
                EditorActions(
                    onClose = requestClose,
                    onSave = {
                        // A new subscription lands on Home once the save succeeds.
                        viewModel.saveEditor(onSaved = { if (currentEditor.isNew) currentOnSaved() })
                    },
                    onDelete = { currentEditor.editingId?.let(viewModel::delete) },
                    onChangeEmoji = { isPickingEmoji = true },
                    onName = viewModel::setDraftName,
                    onPrice = viewModel::setDraftPrice,
                    onStartDate = viewModel::setDraftStartDate,
                    onEndDate = viewModel::setDraftEndDate,
                    onFrequency = viewModel::setDraftFrequency,
                    onReminderTiming = viewModel::setDraftReminderTiming,
                    onReminderTime = viewModel::setDraftReminderTime,
                )
            }

            PaperSheet(
                onDismissRequest = {
                    when {
                        latestSheetState.value == null -> closingSheet = null
                        editor.hasUnsavedChanges -> askToDiscard = true
                        else -> {
                            closingSheet = null
                            viewModel.dismissSheet()
                        }
                    }
                },
                sheetState = sheetState,
                fullHeight = true,
                // The editor is a full screen of paper, so it uses the paper colour, not the card colour.
                containerColor = colors.surface,
            ) {
                EditorSheetContent(
                    editor = editor,
                    state = state,
                    heroMorphing = !isPickingEmoji,
                    actions = actions,
                )
            }

            if (isPickingEmoji) {
                // Opens at half height; scrolling the list or dragging up takes it to full.
                val pickerState = rememberBottomSheetState(SheetValue.Hidden)
                val scope = rememberCoroutineScope()
                PaperSheet(
                    onDismissRequest = { isPickingEmoji = false },
                    sheetState = pickerState,
                    fullHeight = false,
                ) {
                    EmojiPickerContent(
                        selection = editor.draft.emoji,
                        onJump = { pickerState.expand() },
                        onPick = { emoji ->
                            viewModel.setDraftEmoji(emoji)
                            // Let the sheet slide away before it is removed.
                            scope.launch { pickerState.hide() }.invokeOnCompletion { isPickingEmoji = false }
                        },
                    )
                }
            }

            if (askToDiscard) {
                DiscardChangesDialog(
                    onKeepEditing = { askToDiscard = false },
                    onDiscard = {
                        askToDiscard = false
                        viewModel.dismissSheet()
                    },
                )
            }
        }
    }
}

/**
 * A sheet that is either hidden or fully open, with no half-height stop.
 * [confirmChange] can veto a move, which is how the editor refuses to be
 * swiped away with unsaved typing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberFullHeightSheetState(confirmChange: (SheetValue) -> Boolean = { true }) =
    rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded), confirmChange)

@Composable
private fun IssueDialog(viewModel: RecurViewModel) {
    val issue by viewModel.issueState.collectAsStateWithLifecycle()
    val currentIssue = issue ?: return
    AlertDialog(
        onDismissRequest = viewModel::dismissIssue,
        title = {
            BlurBehindWindow(windowDim = BackdropDefaults.windowDimAmount())
            Text(stringResource(R.string.issue_title))
        },
        text = {
            Text(
                stringResource(
                    when (currentIssue) {
                        RecurIssue.SaveFailed -> R.string.issue_save_failed
                        RecurIssue.DeleteFailed -> R.string.issue_delete_failed
                        RecurIssue.ReminderFailed -> R.string.issue_reminder_failed
                    }
                )
            )
        },
        confirmButton = { TextButton(onClick = viewModel::dismissIssue) { Text(stringResource(R.string.action_ok)) } },
    )
}
