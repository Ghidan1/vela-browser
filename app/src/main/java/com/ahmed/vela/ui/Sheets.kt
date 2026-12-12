package com.ahmed.vela.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ahmed.vela.R
import com.ahmed.vela.browser.BrowserViewModel
import com.ahmed.vela.browser.UrlUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VelaBottomSheet(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                SheetHandle()
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            content()
        }
    }
}

@Composable
fun SheetRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.size(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun VelaSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            uncheckedBorderColor = MaterialTheme.colorScheme.outline
        )
    )
}

/** Menu sheet: page switches + bookmark/share/find/history/settings. */
@Composable
fun MenuSheet(
    viewModel: BrowserViewModel,
    onDismiss: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onShare: () -> Unit,
    onCopyLink: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val tab = viewModel.activeTab
    val isHome = tab?.isHome ?: true

    VelaBottomSheet(onDismiss = onDismiss) {
        if (!isHome && tab != null) {
            SheetRow(
                icon = if (viewModel.activeBookmarked) Icons.Filled.Bookmark
                else Icons.Filled.BookmarkBorder,
                title = stringResource(
                    if (viewModel.activeBookmarked) R.string.remove_bookmark
                    else R.string.add_bookmark
                ),
                onClick = {
                    viewModel.toggleBookmark()
                    onDismiss()
                }
            )
            SheetRow(
                icon = Icons.Filled.Share,
                title = stringResource(R.string.share),
                onClick = {
                    onDismiss()
                    onShare()
                }
            )
            SheetRow(
                icon = Icons.Filled.ContentCopy,
                title = stringResource(R.string.copy_link),
                onClick = {
                    onDismiss()
                    onCopyLink()
                }
            )
            SheetRow(
                icon = Icons.Filled.FindInPage,
                title = stringResource(R.string.find_in_page),
                onClick = {
                    onDismiss()
                    viewModel.openFind()
                }
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outline)
            )
            Spacer(Modifier.height(8.dp))
        }
        SheetRow(
            icon = Icons.Filled.DarkMode,
            title = stringResource(R.string.dark_pages),
            trailing = {
                VelaSwitch(
                    checked = settings.darkPages,
                    onCheckedChange = { enabled ->
                        viewModel.settingsStore.setDarkPages(enabled)
                        viewModel.applySettingsToAll(reloadActive = true)
                    }
                )
            }
        )
        SheetRow(
            icon = Icons.Filled.DesktopWindows,
            title = stringResource(R.string.desktop_mode),
            trailing = {
                VelaSwitch(
                    checked = settings.desktopMode,
                    onCheckedChange = { enabled ->
                        viewModel.settingsStore.setDesktopMode(enabled)
                        viewModel.applySettingsToAll(reloadActive = true)
                    }
                )
            }
        )
        SheetRow(
            icon = Icons.Filled.Shield,
            title = stringResource(R.string.adblock),
            trailing = {
                VelaSwitch(
                    checked = settings.adBlockEnabled,
                    onCheckedChange = { enabled ->
                        viewModel.settingsStore.setAdBlockEnabled(enabled)
                    }
                )
            }
        )
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outline)
        )
        Spacer(Modifier.height(8.dp))
        SheetRow(
            icon = Icons.Filled.Bookmark,
            title = stringResource(R.string.bookmarks),
            onClick = {
                onDismiss()
                onOpenBookmarks()
            }
        )
        SheetRow(
            icon = Icons.Filled.History,
            title = stringResource(R.string.history),
            onClick = {
                onDismiss()
                onOpenHistory()
            }
        )
        SheetRow(
            icon = Icons.Filled.Settings,
            title = stringResource(R.string.settings),
            onClick = {
                onDismiss()
                onOpenSettings()
            }
        )
    }
}

/** Site sheet: connection state, blocked count, per-site exception. */
@Composable
fun SiteSheet(
    viewModel: BrowserViewModel,
    onDismiss: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val tab = viewModel.activeTab ?: return
    val host = tab.host
    val secure = UrlUtils.isSecure(tab.url)
    val extra = LocalVelaExtraColors.current
    val allowed = settings.allowedSites.contains(host)

    VelaBottomSheet(onDismiss = onDismiss) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FaviconAvatar(host = host, bitmap = tab.favicon, size = 40.dp)
            Spacer(Modifier.size(14.dp))
            Column {
                Text(
                    text = host,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (secure) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = null,
                        tint = if (secure) extra.success else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = stringResource(
                            if (secure) R.string.connection_secure
                            else R.string.connection_not_secure
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.size(12.dp))
            Text(
                text = stringResource(R.string.blocked_on_page, tab.blockedCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(8.dp))
        SheetRow(
            icon = Icons.Filled.Shield,
            title = stringResource(R.string.allow_ads_site),
            trailing = {
                VelaSwitch(
                    checked = allowed,
                    onCheckedChange = { allow ->
                        viewModel.settingsStore.setSiteAllowed(host, allow)
                        viewModel.applySettingsToAll(reloadActive = true)
                    }
                )
            }
        )
    }
}

/** Long-pressed link sheet. */
@Composable
fun LinkSheet(
    url: String,
    isPrivate: Boolean,
    viewModel: BrowserViewModel,
    onDismiss: () -> Unit,
    onCopyLink: (String) -> Unit,
    onShare: (String) -> Unit
) {
    VelaBottomSheet(onDismiss = onDismiss) {
        Text(
            text = url,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            maxLines = 2
        )
        SheetRow(
            icon = Icons.Filled.OpenInNew,
            title = stringResource(R.string.open_new_tab),
            onClick = {
                onDismiss()
                viewModel.openUrl(url, isPrivate = isPrivate)
            }
        )
        SheetRow(
            icon = Icons.Filled.ContentCopy,
            title = stringResource(R.string.copy_link),
            onClick = {
                onDismiss()
                onCopyLink(url)
            }
        )
        SheetRow(
            icon = Icons.Filled.Share,
            title = stringResource(R.string.share),
            onClick = {
                onDismiss()
                onShare(url)
            }
        )
    }
}
