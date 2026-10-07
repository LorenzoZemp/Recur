package com.lorenzozemp.recur.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.ui.calendar.CalendarActions
import com.lorenzozemp.recur.ui.calendar.CalendarScreen
import com.lorenzozemp.recur.ui.detail.DetailSheetContent
import com.lorenzozemp.recur.ui.editor.DiscardChangesDialog
import com.lorenzozemp.recur.ui.editor.EditorActions
import com.lorenzozemp.recur.ui.editor.EditorSheetContent
import com.lorenzozemp.recur.ui.editor.EmojiPickerContent
import com.lorenzozemp.recur.ui.home.HomeScreen
import com.lorenzozemp.recur.ui.paper.AddFab
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.lorenzozemp.recur.ui.paper.NavigationToolbar
import com.lorenzozemp.recur.ui.paper.RecurNavigationRail
import com.lorenzozemp.recur.ui.paper.PaperScreen
import com.lorenzozemp.recur.ui.paper.RecurTab
import com.lorenzozemp.recur.ui.settings.PrivacyScreen
import com.lorenzozemp.recur.ui.settings.SettingsActions
import com.lorenzozemp.recur.ui.settings.SettingsScreen
import com.lorenzozemp.recur.ui.spending.SpendingScreen
import com.lorenzozemp.recur.ui.theme.RecurDimens

/**
 * The root of the UI: the four destinations on paper, the floating toolbar
 * over them, and the one sheet that can be open at a time.
 *
 * Sheets and the snackbar are owned here rather than by individual screens,
 * so every tab opens the same detail and editor the same way.
 */
@Composable
fun RecurApp(viewModel: RecurViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(RecurTab.Home) }
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    val snackbars = remember { SnackbarHostState() }

    // Coming back to the app may mean a new day or a revoked permission.
    LifecycleResumeEffect(viewModel) {
        viewModel.onForeground()
        onPauseOrDispose { }
    }

    FeedbackHaptics(viewModel)
    UndoSnackbar(state, snackbars, viewModel)

    val selectTab: (RecurTab) -> Unit = {
        // Tapping Settings again, or leaving it, returns it to its first screen.
        showPrivacy = false
        tab = it
    }
    val navigationLabel = stringResource(R.string.main_navigation)
    val navigationBarHeight = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    PaperScreen(showTexture = !state.preferences.useWallpaperColors) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Tablets, unfolded phones and landscape get a rail down the side
            // and a column of content no wider than is comfortable to read.
            val isWide = maxWidth >= 600.dp
            val snackbar: @Composable (Modifier) -> Unit = { modifier ->
                SnackbarHost(hostState = snackbars, modifier = modifier.padding(horizontal = RecurDimens.space3)) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(12.dp),
                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                        actionColor = MaterialTheme.colorScheme.inversePrimary,
                    )
                }
            }

            if (isWide) {
                Row(Modifier.fillMaxSize()) {
                    RecurNavigationRail(tab, selectTab, Modifier.semantics { contentDescription = navigationLabel })
                    Box(
                        Modifier.weight(1f).fillMaxHeight().statusBarsPadding().windowInsetsPadding(
                            WindowInsets.displayCutout.only(WindowInsetsSides.End)
                        ),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(Modifier.widthIn(max = RecurDimens.contentMaxWidth).fillMaxHeight()) {
                            TabContent(
                                tab = tab,
                                state = state,
                                viewModel = viewModel,
                                // Room for the add button in the corner.
                                listPadding = PaddingValues(bottom = navigationBarHeight + RecurDimens.fab + RecurDimens.space8),
                                showPrivacy = showPrivacy,
                                onShowPrivacy = { showPrivacy = it },
                            )
                            snackbar(Modifier.align(Alignment.BottomCenter).padding(bottom = navigationBarHeight + RecurDimens.space5))
                        }
                    }
                }
                AnimatedVisibility(
                    visible = tab.showsAdd,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Bottom))
                        .padding(RecurDimens.space7),
                    enter = scaleIn() + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                ) {
                    AddFab(onAdd = viewModel::presentAdd)
                }
            } else {
                val toolbarBottom = navigationBarHeight + RecurDimens.space5
                Box(Modifier.fillMaxSize().statusBarsPadding()) {
                    TabContent(
                        tab = tab,
                        state = state,
                        viewModel = viewModel,
                        // Lists scroll under the toolbar, so their last row needs room to clear it.
                        listPadding = PaddingValues(bottom = toolbarBottom + RecurDimens.toolbar + RecurDimens.space8),
                        showPrivacy = showPrivacy,
                        onShowPrivacy = { showPrivacy = it },
                    )
                }
                snackbar(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = toolbarBottom + RecurDimens.toolbar + RecurDimens.space3)
                )
                NavigationToolbar(
                    selected = tab,
                    onSelect = selectTab,
                    onAdd = viewModel::presentAdd,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = toolbarBottom)
                        .semantics { contentDescription = navigationLabel },
                )
            }
        }
    }

    SheetHost(state, viewModel, onSaved = { tab = RecurTab.Home })
    IssueDialog(state.issue, viewModel::dismissIssue)
}

/** The current destination's screen. Shared by the phone and wide layouts. */
@Composable
private fun TabContent(
    tab: RecurTab,
    state: RecurUiState,
    viewModel: RecurViewModel,
    listPadding: PaddingValues,
    showPrivacy: Boolean,
    onShowPrivacy: (Boolean) -> Unit,
) {
    when (tab) {
        RecurTab.Home -> HomeScreen(
            state = state,
            contentPadding = listPadding,
            onOpen = viewModel::presentDetail,
            onEdit = viewModel::presentEdit,
            onDelete = viewModel::delete,
            onAdd = viewModel::presentAdd,
        )
        RecurTab.Spending -> SpendingScreen(
            state = state,
            contentPadding = listPadding,
            onOpen = viewModel::presentDetail,
        )
        RecurTab.Settings -> {
            // Privacy is the one screen pushed on top of a destination.
            BackHandler(enabled = showPrivacy) { onShowPrivacy(false) }
            if (showPrivacy) {
                PrivacyScreen(contentPadding = listPadding, onBack = { onShowPrivacy(false) })
            } else {
                SettingsScreen(
                    state = state,
                    contentPadding = listPadding,
                    actions = SettingsActions(
                        onSortOrder = viewModel::setSortOrder,
                        onAppearance = viewModel::setAppearance,
                        onWallpaperColors = viewModel::setUseWallpaperColors,
                        onReminders = viewModel::setRemindersEnabled,
                        onDismissSystemSettingsOffer = viewModel::dismissSystemSettingsOffer,
                        onOpenPrivacy = { onShowPrivacy(true) },
                    ),
                )
            }
        }
        RecurTab.Calendar -> CalendarScreen(
            state = state,
            contentPadding = listPadding,
            actions = CalendarActions(
                onMoveMonth = viewModel::moveCalendarMonth,
                onSelectDate = viewModel::selectCalendarDate,
                onMinimizedChange = viewModel::setCalendarMinimized,
                onToday = viewModel::showCalendarToday,
                onOpen = viewModel::presentDetail,
            ),
        )
    }
}

/** Plays the haptic for each confirm or reject the view model reports. */
@Composable
private fun FeedbackHaptics(viewModel: RecurViewModel) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(viewModel) {
        viewModel.feedback.collect { feedback ->
            haptics.performHapticFeedback(
                when (feedback) {
                    RecurFeedback.Confirm -> HapticFeedbackType.Confirm
                    RecurFeedback.Reject -> HapticFeedbackType.Reject
                }
            )
        }
    }
}

/** Shows "Netflix deleted" with Undo while the view model holds a deleted subscription. */
@Composable
private fun UndoSnackbar(state: RecurUiState, snackbars: SnackbarHostState, viewModel: RecurViewModel) {
    val deleted = state.pendingUndo ?: return
    val message = stringResource(R.string.subscription_deleted, deleted.name)
    val undo = stringResource(R.string.action_undo)
    LaunchedEffect(deleted.id) {
        val result = snackbars.showSnackbar(message, actionLabel = undo, duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete() else viewModel.undoExpired()
    }
}

/** A bottom sheet with the app's corners and drag handle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaperSheet(
    onDismissRequest: () -> Unit,
    sheetState: androidx.compose.material3.SheetState,
    containerColor: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    val indication = LocalIndication.current
    // Material makes the drag handle tappable but does not clip its ripple, so
    // a press showed as a grey square. The ripple is turned off around the
    // sheet and back on for what is inside it.
    CompositionLocalProvider(LocalIndication provides NoIndication) {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = RecurDimens.radiusSheet, topEnd = RecurDimens.radiusSheet),
            containerColor = containerColor,
            dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline) },
        ) {
            CompositionLocalProvider(LocalIndication provides indication) { content() }
        }
    }
}

/** Draws nothing when pressed. */
private object NoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = object : Modifier.Node() {}
    override fun equals(other: Any?) = other === this
    override fun hashCode() = -1
}

/**
 * Presents the detail sheet or the editor from the view model's sheet state.
 *
 * The sheet keeps drawing its last content while it slides away, so closing
 * never flashes an empty sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetHost(state: RecurUiState, viewModel: RecurViewModel, onSaved: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    when (val sheet = state.sheet) {
        is SheetState.Detail -> {
            PaperSheet(
                onDismissRequest = viewModel::dismissSheet,
                sheetState = rememberFullHeightSheetState(),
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
            val requestClose = { if (editor.hasUnsavedChanges) askToDiscard = true else viewModel.dismissSheet() }
            val unsaved by androidx.compose.runtime.rememberUpdatedState(editor.hasUnsavedChanges)

            PaperSheet(
                onDismissRequest = requestClose,
                sheetState = rememberFullHeightSheetState { target ->
                    val closing = target == SheetValue.Hidden
                    if (closing && unsaved) askToDiscard = true
                    !(closing && unsaved)
                },
                // The editor is a full screen of paper, so it uses the paper colour, not the card colour.
                containerColor = colors.surface,
            ) {
                EditorSheetContent(
                    editor = editor,
                    state = state,
                    actions = EditorActions(
                        onClose = requestClose,
                        onSave = {
                            // A new subscription lands on Home, where it will appear.
                            if (editor.isNew && editor.draft.validated(state.environment.locale) != null) onSaved()
                            viewModel.saveEditor()
                        },
                        onDelete = { editor.editingId?.let(viewModel::delete) },
                        onChangeEmoji = { isPickingEmoji = true },
                        onName = viewModel::setDraftName,
                        onPrice = viewModel::setDraftPrice,
                        onStartDate = viewModel::setDraftStartDate,
                        onFrequency = viewModel::setDraftFrequency,
                        onReminderTiming = viewModel::setDraftReminderTiming,
                        onReminderTime = viewModel::setDraftReminderTime,
                    ),
                )
            }

            if (isPickingEmoji) {
                PaperSheet(
                    onDismissRequest = { isPickingEmoji = false },
                    sheetState = rememberFullHeightSheetState(),
                    containerColor = colors.surfaceContainerLow,
                ) {
                    EmojiPickerContent(
                        initialSelection = editor.draft.emoji,
                        onCancel = { isPickingEmoji = false },
                        onDone = { emoji ->
                            viewModel.setDraftEmoji(emoji)
                            isPickingEmoji = false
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

        null -> Unit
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
private fun IssueDialog(issue: RecurIssue?, onDismiss: () -> Unit) {
    if (issue == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.issue_title)) },
        text = {
            Text(
                stringResource(
                    when (issue) {
                        RecurIssue.SaveFailed -> R.string.issue_save_failed
                        RecurIssue.DeleteFailed -> R.string.issue_delete_failed
                        RecurIssue.ReminderFailed -> R.string.issue_reminder_failed
                    }
                )
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
    )
}
