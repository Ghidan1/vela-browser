package com.ahmed.vela.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ahmed.vela.R
import com.ahmed.vela.browser.BrowserTab
import com.ahmed.vela.browser.BrowserViewModel
import com.ahmed.vela.browser.TabError
import com.ahmed.vela.browser.UiEvent
import com.ahmed.vela.browser.UrlUtils
import kotlinx.coroutines.flow.collectLatest

private enum class Overlay { NONE, TABS, SETTINGS, BOOKMARKS, HISTORY }

@Composable
fun BrowserScreen(viewModel: BrowserViewModel) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    val tab = viewModel.activeTab

    var overlay by remember { mutableStateOf(Overlay.NONE) }
    var showMenu by remember { mutableStateOf(false) }
    var showSite by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var editValue by remember { mutableStateOf(TextFieldValue("")) }
    var dockCollapsed by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    val downloadMsg = stringResource(R.string.download_started)
    val dataClearedMsg = stringResource(R.string.clear_data_done)
    val updateDoneMsg = stringResource(R.string.update_done)
    val updateFailedMsg = stringResource(R.string.update_failed)
    val copiedMsg = stringResource(R.string.link_copied)

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            val message = when (event) {
                UiEvent.DOWNLOAD_STARTED -> downloadMsg
                UiEvent.DATA_CLEARED -> dataClearedMsg
                UiEvent.UPDATE_DONE -> updateDoneMsg
                UiEvent.UPDATE_FAILED -> updateFailedMsg
                UiEvent.HISTORY_CLEARED -> dataClearedMsg
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    fun startEditing() {
        val current = tab
        val initial = if (current == null || current.isHome) "" else current.url
        editValue = TextFieldValue(initial, selection = TextRange(0, initial.length))
        editing = true
        dockCollapsed = false
    }

    LaunchedEffect(editing) {
        if (editing) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    BackHandler(enabled = overlay != Overlay.NONE || editing || viewModel.findActive) {
        when {
            overlay != Overlay.NONE -> overlay = Overlay.NONE
            editing -> {
                editing = false
                keyboard?.hide()
            }
            viewModel.findActive -> viewModel.closeFind()
        }
    }
    BackHandler(enabled = overlay == Overlay.NONE && !editing && !viewModel.findActive) {
        if (!viewModel.handleBack()) {
            (context as? android.app.Activity)?.moveTaskToBack(true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Status bar space + progress
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                val progressAlpha by animateFloatAsState(
                    targetValue = if (tab?.isLoading == true) 1f else 0f,
                    animationSpec = tween(200),
                    label = "progressAlpha"
                )
                val animatedProgress by animateFloatAsState(
                    targetValue = tab?.progress ?: 0f,
                    animationSpec = tween(150),
                    label = "progress"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .alpha(progressAlpha)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                            .height(2.dp)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }

            // Page content
            Box(modifier = Modifier.weight(1f)) {
                if (tab != null) {
                    if (tab.isHome) {
                        HomeScreen(
                            viewModel = viewModel,
                            onSearchClick = { startEditing() }
                        )
                    } else {
                        key(tab.id) {
                            AndroidView(
                                factory = { viewModel.obtainWebView(tab) },
                                update = { webView ->
                                    var lastY = webView.scrollY
                                    webView.setOnScrollChangeListener { _, _, scrollY, _, _ ->
                                        val dy = scrollY - lastY
                                        lastY = scrollY
                                        when {
                                            scrollY <= 0 -> dockCollapsed = false
                                            dy > 28 && !editing -> dockCollapsed = true
                                            dy < -14 -> dockCollapsed = false
                                        }
                                    }
                                },
                                onRelease = { webView ->
                                    (webView.parent as? ViewGroup)?.removeView(webView)
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (tab.error != TabError.NONE) {
                            ErrorOverlay(
                                error = tab.error,
                                onRetry = { viewModel.retryAfterError() },
                                onGoBack = { viewModel.goBack() }
                            )
                        }
                    }
                }
            }

            // Find in page bar
            AnimatedVisibility(
                visible = viewModel.findActive,
                enter = slideInVertically(tween(200)) { it } + fadeIn(tween(200)),
                exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(200))
            ) {
                FindBar(viewModel = viewModel)
            }

            // Bottom dock
            if (tab != null) {
                BottomDock(
                    viewModel = viewModel,
                    tab = tab,
                    editing = editing,
                    editValue = editValue,
                    collapsed = dockCollapsed && !editing,
                    focusRequester = focusRequester,
                    onStartEditing = { startEditing() },
                    onEditValueChange = { editValue = it },
                    onSubmit = {
                        val input = editValue.text
                        editing = false
                        keyboard?.hide()
                        if (input.isNotBlank()) viewModel.navigateActive(input)
                    },
                    onClearEdit = { editValue = TextFieldValue("") },
                    onBlockedClick = { showSite = true },
                    onTabsClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.captureThumbnail(tab)
                        overlay = Overlay.TABS
                    },
                    onNewTab = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.newTab(isPrivate = tab.isPrivate)
                    },
                    onMenu = { showMenu = true }
                )
            }
        }

        // Overlays
        AnimatedVisibility(
            visible = overlay == Overlay.TABS,
            enter = slideInVertically(tween(250)) { it },
            exit = slideOutVertically(tween(250)) { it }
        ) {
            TabsScreen(
                viewModel = viewModel,
                initialPrivate = tab?.isPrivate ?: false,
                onTabSelected = { overlay = Overlay.NONE },
                onClose = { overlay = Overlay.NONE }
            )
        }
        AnimatedVisibility(
            visible = overlay == Overlay.SETTINGS,
            enter = slideInVertically(tween(250)) { it } + fadeIn(tween(250)),
            exit = slideOutVertically(tween(250)) { it } + fadeOut(tween(250))
        ) {
            SettingsScreen(viewModel = viewModel, onBack = { overlay = Overlay.NONE })
        }
        AnimatedVisibility(
            visible = overlay == Overlay.BOOKMARKS,
            enter = slideInVertically(tween(250)) { it } + fadeIn(tween(250)),
            exit = slideOutVertically(tween(250)) { it } + fadeOut(tween(250))
        ) {
            BookmarksScreen(
                viewModel = viewModel,
                onBack = { overlay = Overlay.NONE },
                onOpen = { url ->
                    overlay = Overlay.NONE
                    viewModel.activeTab?.let { viewModel.loadInTab(it, url) }
                }
            )
        }
        AnimatedVisibility(
            visible = overlay == Overlay.HISTORY,
            enter = slideInVertically(tween(250)) { it } + fadeIn(tween(250)),
            exit = slideOutVertically(tween(250)) { it } + fadeOut(tween(250))
        ) {
            HistoryScreen(
                viewModel = viewModel,
                onBack = { overlay = Overlay.NONE },
                onOpen = { url ->
                    overlay = Overlay.NONE
                    viewModel.activeTab?.let { viewModel.loadInTab(it, url) }
                }
            )
        }
    }

    if (showMenu) {
        MenuSheet(
            viewModel = viewModel,
            onDismiss = { showMenu = false },
            onOpenBookmarks = { overlay = Overlay.BOOKMARKS },
            onOpenHistory = { overlay = Overlay.HISTORY },
            onOpenSettings = { overlay = Overlay.SETTINGS },
            onShare = { tab?.url?.let { shareUrl(context, it) } },
            onCopyLink = {
                tab?.url?.let {
                    copyToClipboard(context, it)
                    Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
    if (showSite && tab != null && !tab.isHome) {
        SiteSheet(viewModel = viewModel, onDismiss = { showSite = false })
    }
    viewModel.longPressedLink?.let { link ->
        LinkSheet(
            url = link,
            isPrivate = tab?.isPrivate ?: false,
            viewModel = viewModel,
            onDismiss = { viewModel.longPressedLink = null },
            onCopyLink = {
                copyToClipboard(context, it)
                Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
            },
            onShare = { shareUrl(context, it) }
        )
    }
}

@Composable
private fun BottomDock(
    viewModel: BrowserViewModel,
    tab: BrowserTab,
    editing: Boolean,
    editValue: TextFieldValue,
    collapsed: Boolean,
    focusRequester: FocusRequester,
    onStartEditing: () -> Unit,
    onEditValueChange: (TextFieldValue) -> Unit,
    onSubmit: () -> Unit,
    onClearEdit: () -> Unit,
    onBlockedClick: () -> Unit,
    onTabsClick: () -> Unit,
    onNewTab: () -> Unit,
    onMenu: () -> Unit
) {
    val extra = LocalVelaExtraColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .animateContentSize(tween(200))
            .navigationBarsPadding()
            .imePadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outline)
        )
        // Address pill row (48dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(
                    width = 1.dp,
                    color = if (editing) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(28.dp)
                )
                .then(if (!editing) Modifier.clickable { onStartEditing() } else Modifier)
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (editing) {
                BasicTextField(
                    value = editValue,
                    onValueChange = onEditValueChange,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                    decorationBox = { inner ->
                        if (editValue.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        inner()
                    }
                )
                if (editValue.text.isNotEmpty()) {
                    VelaIconButton(
                        icon = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.clear_text),
                        onClick = onClearEdit,
                        iconSize = 20.dp,
                        buttonSize = 40.dp
                    )
                }
            } else {
                val secure = UrlUtils.isSecure(tab.url)
                Icon(
                    imageVector = when {
                        tab.isHome -> Icons.Filled.Search
                        secure -> Icons.Filled.Lock
                        else -> Icons.Filled.LockOpen
                    },
                    contentDescription = stringResource(
                        if (secure) R.string.connection_secure
                        else R.string.connection_not_secure
                    ),
                    tint = when {
                        tab.isHome -> MaterialTheme.colorScheme.onSurfaceVariant
                        secure -> extra.success
                        else -> MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.size(10.dp))
                Text(
                    text = if (tab.isHome) stringResource(R.string.search_hint)
                    else UrlUtils.displayText(tab.url),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (tab.isHome) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!tab.isHome) {
                    VelaIconButton(
                        icon = if (tab.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                        contentDescription = stringResource(
                            if (tab.isLoading) R.string.stop_loading else R.string.reload
                        ),
                        onClick = { viewModel.reloadOrStop() },
                        iconSize = 20.dp,
                        buttonSize = 40.dp
                    )
                }
                if (tab.blockedCount > 0) {
                    Row(
                        modifier = Modifier
                            .height(24.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                            .clickable { onBlockedClick() }
                            .padding(horizontal = 8.dp)
                            .semantics {
                                contentDescription = "blocked ${tab.blockedCount}"
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            text = tab.blockedCount.toString(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Toolbar row (56dp), exactly 6 buttons START -> END
        AnimatedVisibility(
            visible = !collapsed,
            enter = slideInVertically(tween(200)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(200))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VelaIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    onClick = { viewModel.goBack() },
                    enabled = tab.canGoBack || tab.cameFromHome || tab.urlBeforeHome != null
                )
                VelaIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = stringResource(R.string.forward),
                    onClick = { viewModel.goForward() },
                    enabled = tab.canGoForward
                )
                // Tabs button: rounded square with count (purple + mask when private)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onTabsClick() }
                        .semantics { contentDescription = "tabs" },
                    contentAlignment = Alignment.Center
                ) {
                    if (tab.isPrivate) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(extra.privateContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.TheaterComedy,
                                contentDescription = null,
                                tint = extra.privateContent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .border(
                                    width = 2.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = RoundedCornerShape(8.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = viewModel.tabs.count { !it.isPrivate }.toString(),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                VelaIconButton(
                    icon = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.new_tab),
                    onClick = onNewTab
                )
                VelaIconButton(
                    icon = Icons.Filled.Home,
                    contentDescription = stringResource(R.string.home),
                    onClick = { viewModel.goHome() }
                )
                VelaIconButton(
                    icon = Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.menu),
                    onClick = onMenu
                )
            }
        }
    }
}

@Composable
private fun FindBar(viewModel: BrowserViewModel) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = viewModel.findQuery,
            onValueChange = { viewModel.setFindQuery(it) },
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            decorationBox = { inner ->
                if (viewModel.findQuery.isEmpty()) {
                    Text(
                        text = stringResource(R.string.find_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                inner()
            }
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = "${viewModel.findActiveMatch}/${viewModel.findTotalMatches}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        VelaIconButton(
            icon = Icons.Filled.KeyboardArrowUp,
            contentDescription = stringResource(R.string.find_prev),
            onClick = { viewModel.findNext(false) },
            buttonSize = 40.dp
        )
        VelaIconButton(
            icon = Icons.Filled.KeyboardArrowDown,
            contentDescription = stringResource(R.string.find_next),
            onClick = { viewModel.findNext(true) },
            buttonSize = 40.dp
        )
        VelaIconButton(
            icon = Icons.Filled.Close,
            contentDescription = stringResource(R.string.close),
            onClick = { viewModel.closeFind() },
            buttonSize = 40.dp
        )
    }
}

@Composable
private fun ErrorOverlay(error: TabError, onRetry: () -> Unit, onGoBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(
                if (error == TabError.SSL) R.string.ssl_error_title
                else R.string.page_error_title
            ),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(
                if (error == TabError.SSL) R.string.ssl_error_desc
                else R.string.page_error_desc
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onGoBack() }
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            ) {
                Text(
                    text = stringResource(R.string.go_back),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (error != TabError.SSL) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable { onRetry() }
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.retry),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

private fun shareUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, null))
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Vela", text))
}
