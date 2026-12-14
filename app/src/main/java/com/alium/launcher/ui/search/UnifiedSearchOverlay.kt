package com.alium.launcher.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.alium.launcher.data.apps.AppShortcutItem
import com.alium.launcher.data.apps.IconCache
import com.alium.launcher.data.apps.InstalledApp
import com.alium.launcher.data.notifications.NotificationSummary
import com.alium.launcher.data.search.ContactSearchResult
import com.alium.launcher.data.search.UnifiedSearchResults
import com.alium.launcher.data.settings.AliumSettings
import com.alium.launcher.ui.components.LiquidGlassOutlinedButton
import com.alium.launcher.ui.components.LiquidGlassSurface
import com.alium.launcher.ui.home.AppIconTile
import com.alium.launcher.ui.theme.AliumColors
import com.alium.launcher.ui.theme.LocalAliumGlass

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnifiedSearchOverlay(
    query: String,
    results: UnifiedSearchResults,
    recentSearches: List<String>,
    badges: Map<String, NotificationSummary>,
    settings: AliumSettings,
    iconCache: IconCache,
    loadIcon: suspend (String, String) -> ImageBitmap?,
    onQueryChange: (String) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
    onCallContact: (ContactSearchResult) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onWebSearch: (String) -> Unit,
    onClearHistory: () -> Unit,
    onClose: () -> Unit
) {
    val glass = LocalAliumGlass.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(Unit) {
        // Refresh query evaluation if reopened with existing text
        if (query.isNotBlank()) onQueryChange(query)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AliumColors.Obsidian.copy(alpha = 0.56f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            )
            .padding(12.dp)
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(28.dp),
            enableBackdropBlurLayer = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = null, tint = glass.textPrimary)
                        },
                        placeholder = { Text("Search apps, math (12*8), units (5 km to mi)…") }
                    )
                    IconButton(onClick = onClose) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close search", tint = glass.textPrimary)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (query.isBlank() && recentSearches.isNotEmpty() && settings.searchSaveHistory) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Recent Searches",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.textSecondary
                                )
                                TextButton(onClick = onClearHistory) {
                                    Text("Clear", color = glass.accent)
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                recentSearches.forEach { term ->
                                    LiquidGlassOutlinedButton(onClick = { onQueryChange(term) }) {
                                        Icon(
                                            Icons.Outlined.History,
                                            contentDescription = null,
                                            tint = glass.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(term, color = glass.textPrimary)
                                    }
                                }
                            }
                        }
                    }

                    results.mathResult?.let { math ->
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(glass.panelBase.copy(alpha = 0.58f))
                                    .clickable {
                                        clipboard.setText(AnnotatedString(math.formattedValue))
                                    }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Outlined.Calculate, contentDescription = null, tint = glass.accent)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "= ${math.formattedValue}",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = glass.textPrimary
                                    )
                                    Text(
                                        text = "Tap to copy result",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    results.unitResult?.let { unit ->
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(glass.panelBase.copy(alpha = 0.58f))
                                    .clickable {
                                        clipboard.setText(AnnotatedString(unit.formattedResult))
                                    }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Outlined.SwapHoriz, contentDescription = null, tint = glass.accent)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = unit.formattedResult,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = glass.textPrimary
                                    )
                                    Text(
                                        text = "Tap to copy conversion",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    if (results.apps.isNotEmpty()) {
                        item {
                            Text(
                                text = "Apps",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(results.apps, key = { it.componentName }) { app ->
                                    val count = if (settings.badgesEnabled) {
                                        badges[app.packageName]?.count ?: 0
                                    } else {
                                        0
                                    }
                                    AppIconTile(
                                        label = app.label,
                                        componentName = app.componentName,
                                        packageName = app.packageName,
                                        iconSize = 52.dp,
                                        showLabel = true,
                                        hapticEnabled = settings.hapticFeedback,
                                        iconCache = iconCache,
                                        loadIcon = loadIcon,
                                        onGlassSurface = true,
                                        iconShape = settings.iconShape,
                                        badgeCount = count,
                                        badgeStyle = settings.badgeStyle,
                                        badgeColor = Color(settings.badgeColorArgb),
                                        badgeScale = settings.badgeScale,
                                        onClick = { onLaunchApp(app) }
                                    )
                                }
                            }
                        }
                    }

                    if (results.shortcuts.isNotEmpty()) {
                        item {
                            Text(
                                text = "Shortcuts",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textSecondary
                            )
                        }
                        items(results.shortcuts, key = { "${it.packageName}:${it.id}" }) { shortcut ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(glass.panelBase.copy(alpha = 0.42f))
                                    .clickable { onLaunchShortcut(shortcut) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = shortcut.shortLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = shortcut.packageName.substringAfterLast('.'),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textSecondary
                                )
                            }
                        }
                    }

                    if (settings.searchContactsEnabled && query.isNotBlank()) {
                        if (!results.contactsPermissionGranted) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(glass.panelBase.copy(alpha = 0.45f))
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Grant Contacts permission to search people directly from ALIUM.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.textSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    LiquidGlassOutlinedButton(onClick = onRequestContactsPermission) {
                                        Text("Allow", color = glass.textPrimary)
                                    }
                                }
                            }
                        } else if (results.contacts.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Contacts",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.textSecondary
                                )
                            }
                            items(results.contacts, key = { it.id }) { contact ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(glass.panelBase.copy(alpha = 0.45f))
                                        .clickable { onCallContact(contact) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = contact.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = glass.textPrimary
                                        )
                                        Text(
                                            text = contact.phoneNumber,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.textSecondary
                                        )
                                    }
                                    Icon(Icons.Outlined.Call, contentDescription = "Call", tint = glass.accent)
                                }
                            }
                        }
                    }

                    if (query.isNotBlank()) {
                        item {
                            LiquidGlassOutlinedButton(
                                onClick = { onWebSearch(query) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Public, contentDescription = null, tint = glass.textPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Search \"${query.trim()}\" with ${settings.searchProvider.label}",
                                    color = glass.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
