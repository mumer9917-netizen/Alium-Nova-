package com.alium.launcher.ui.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alium.launcher.data.apps.IconCache
import com.alium.launcher.data.apps.InstalledApp
import com.alium.launcher.data.db.AppOverrideEntity
import com.alium.launcher.data.notifications.NotificationSummary
import com.alium.launcher.data.settings.AliumSettings
import com.alium.launcher.data.settings.DrawerMode
import com.alium.launcher.ui.components.LiquidGlassOutlinedButton
import com.alium.launcher.ui.components.LiquidGlassSurface
import com.alium.launcher.ui.home.AppActionTarget
import com.alium.launcher.ui.home.AppIconTile
import com.alium.launcher.ui.theme.AliumColors
import com.alium.launcher.ui.theme.LocalAliumGlass
import kotlinx.coroutines.launch

private enum class DrawerTab(val id: String, val label: String) {
    ALL("ALL", "All"),
    FREQUENT("FREQUENT", "Frequent"),
    RECENT("RECENT", "Recent"),
    HIDDEN("HIDDEN", "Hidden")
}

@Composable
fun AppDrawerScreen(
    installedApps: List<InstalledApp>,
    overridesMap: Map<String, AppOverrideEntity>,
    badges: Map<String, NotificationSummary>,
    settings: AliumSettings,
    isLoadingApps: Boolean,
    iconCache: IconCache,
    loadIcon: suspend (String, String) -> ImageBitmap?,
    buildCacheKey: (String) -> String,
    onLaunchApp: (componentName: String, packageName: String) -> Unit,
    onAppLongPress: (AppActionTarget) -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit
) {
    val glass = LocalAliumGlass.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }

    val customCategories = remember(overridesMap) {
        overridesMap.values
            .mapNotNull { it.categoryTag?.trim()?.takeIf { tag -> tag.isNotBlank() } }
            .distinct()
            .sortedBy { it.lowercase() }
    }

    val effectiveApps = remember(installedApps, overridesMap) {
        installedApps.map { app ->
            val ov = overridesMap[app.componentName]
            val effectiveLabel = ov?.customLabel?.takeIf { it.isNotBlank() } ?: app.label
            Triple(app, effectiveLabel, ov)
        }.sortedBy { it.second.lowercase() }
    }

    val hiddenCount = remember(effectiveApps) {
        effectiveApps.count { it.third?.isHidden == true }
    }

    val visibleApps = remember(effectiveApps, searchQuery, selectedCategory) {
        val clean = searchQuery.trim().lowercase()
        val base = when (selectedCategory) {
            DrawerTab.HIDDEN.id -> effectiveApps.filter { it.third?.isHidden == true }
            DrawerTab.FREQUENT.id -> effectiveApps
                .filter { it.third?.isHidden != true && (it.third?.usageCount ?: 0) > 0 }
                .sortedByDescending { it.third?.usageCount ?: 0 }
            DrawerTab.RECENT.id -> effectiveApps
                .filter { it.third?.isHidden != true }
                .sortedByDescending { it.first.firstInstallTime }
            DrawerTab.ALL.id -> effectiveApps.filter { it.third?.isHidden != true }
            else -> effectiveApps.filter {
                it.third?.isHidden != true &&
                    it.third?.categoryTag.equals(selectedCategory, ignoreCase = true)
            }
        }
        if (clean.isBlank()) base
        else base.filter {
            it.second.lowercase().contains(clean) || it.first.packageName.lowercase().contains(clean)
        }
    }

    val frequentStrip = remember(effectiveApps) {
        effectiveApps
            .filter { it.third?.isHidden != true && (it.third?.usageCount ?: 0) > 0 }
            .sortedByDescending { it.third?.usageCount ?: 0 }
            .take(8)
    }

    val recentStrip = remember(effectiveApps) {
        effectiveApps
            .filter { it.third?.isHidden != true && it.first.firstInstallTime > 0L }
            .sortedByDescending { it.first.firstInstallTime }
            .take(8)
    }

    val gridState = rememberLazyGridState()
    val alphabetLetters = remember { ('A'..'Z').map { it.toString() } + "#" }
    val letterFirstIndex = remember(visibleApps) {
        val map = mutableMapOf<String, Int>()
        visibleApps.forEachIndexed { index, (_, label, _) ->
            val first = label.firstOrNull()?.uppercaseChar()
            val key = if (first != null && first in 'A'..'Z') first.toString() else "#"
            if (!map.containsKey(key)) {
                map[key] = index
            }
        }
        map
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AliumColors.Obsidian.copy(alpha = (settings.drawerBackgroundOpacity * 0.65f).coerceIn(0.25f, 0.72f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(10.dp)
    ) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(28.dp),
            enableBackdropBlurLayer = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(glass.panelBase.copy(alpha = settings.drawerBackgroundOpacity * 0.45f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "All Apps (${visibleApps.size})",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = glass.textPrimary)
                        }
                        LiquidGlassOutlinedButton(onClick = onClose) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = null,
                                tint = glass.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Close",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textPrimary
                            )
                        }
                    }
                }

                if (settings.showDrawerSearchBar) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = null, tint = glass.textPrimary)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = glass.textSecondary)
                                }
                            }
                        },
                        placeholder = { Text("Filter apps…") }
                    )
                }

                // Category & Smart Filter Strip
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val baseTabs = buildList {
                        add(DrawerTab.ALL.id to DrawerTab.ALL.label)
                        add(DrawerTab.FREQUENT.id to DrawerTab.FREQUENT.label)
                        add(DrawerTab.RECENT.id to DrawerTab.RECENT.label)
                        customCategories.forEach { add(it to it) }
                        if (hiddenCount > 0 || selectedCategory == DrawerTab.HIDDEN.id) {
                            add(DrawerTab.HIDDEN.id to "Hidden ($hiddenCount)")
                        }
                    }
                    items(baseTabs, key = { it.first }) { (tabId, tabLabel) ->
                        val active = selectedCategory == tabId
                        LiquidGlassOutlinedButton(
                            onClick = { selectedCategory = tabId },
                            borderColor = if (active) glass.accent else null
                        ) {
                            if (tabId == DrawerTab.HIDDEN.id) {
                                Icon(
                                    Icons.Outlined.Visibility,
                                    contentDescription = null,
                                    tint = glass.textPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = tabLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textPrimary
                            )
                        }
                    }
                }

                when {
                    isLoadingApps && installedApps.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = glass.accent)
                        }
                    }

                    visibleApps.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (searchQuery.isNotBlank()) "No apps match \"$searchQuery\"." else "No apps in this tab.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textSecondary
                            )
                        }
                    }

                    settings.drawerMode == DrawerMode.HORIZONTAL -> {
                        val perPage = (settings.drawerColumns * 5).coerceAtLeast(12)
                        val pages = remember(visibleApps, perPage) { visibleApps.chunked(perPage) }
                        val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
                        Column(modifier = Modifier.fillMaxSize()) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) { pageIdx ->
                                val pageApps = pages.getOrElse(pageIdx) { emptyList() }
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(settings.drawerColumns),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(pageApps, key = { it.first.componentName }) { (app, label, ov) ->
                                        val count = if (settings.badgesEnabled && (ov?.badgesEnabled != false)) {
                                            badges[app.packageName]?.count ?: 0
                                        } else {
                                            0
                                        }
                                        AppIconTile(
                                            label = label,
                                            componentName = app.componentName,
                                            packageName = app.packageName,
                                            iconSize = settings.iconSizeDp.dp,
                                            showLabel = settings.drawerLabels,
                                            hapticEnabled = settings.hapticFeedback,
                                            iconCache = iconCache,
                                            loadIcon = loadIcon,
                                            onGlassSurface = true,
                                            iconShape = settings.iconShape,
                                            iconCacheKey = buildCacheKey(app.componentName),
                                            badgeCount = count,
                                            badgeStyle = settings.badgeStyle,
                                            badgeColor = Color(settings.badgeColorArgb),
                                            badgeScale = settings.badgeScale,
                                            labelSizeSp = settings.labelSizeSp,
                                            onClick = { onLaunchApp(app.componentName, app.packageName) },
                                            onLongClick = {
                                                onAppLongPress(
                                                    AppActionTarget(
                                                        componentName = app.componentName,
                                                        packageName = app.packageName,
                                                        label = label,
                                                        isFromDrawer = true
                                                    )
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "Page ${pagerState.currentPage + 1} / ${pages.size.coerceAtLeast(1)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textSecondary
                                )
                            }
                        }
                    }

                    else -> {
                        Row(modifier = Modifier.fillMaxSize()) {
                            LazyVerticalGrid(
                                state = gridState,
                                columns = GridCells.Fixed(settings.drawerColumns),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentPadding = PaddingValues(vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val showSmartStrips = selectedCategory == DrawerTab.ALL.id && searchQuery.isBlank()
                                if (showSmartStrips && settings.showFrequentApps && frequentStrip.isNotEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        SmartStripRow(
                                            title = "Frequently Used",
                                            apps = frequentStrip,
                                            badges = badges,
                                            settings = settings,
                                            iconCache = iconCache,
                                            loadIcon = loadIcon,
                                            buildCacheKey = buildCacheKey,
                                            onLaunchApp = onLaunchApp,
                                            onAppLongPress = onAppLongPress
                                        )
                                    }
                                }
                                if (showSmartStrips && settings.showRecentApps && recentStrip.isNotEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        SmartStripRow(
                                            title = "Recently Installed",
                                            apps = recentStrip,
                                            badges = badges,
                                            settings = settings,
                                            iconCache = iconCache,
                                            loadIcon = loadIcon,
                                            buildCacheKey = buildCacheKey,
                                            onLaunchApp = onLaunchApp,
                                            onAppLongPress = onAppLongPress
                                        )
                                    }
                                }

                                items(visibleApps, key = { it.first.componentName }) { (app, label, ov) ->
                                    val count = if (settings.badgesEnabled && (ov?.badgesEnabled != false)) {
                                        badges[app.packageName]?.count ?: 0
                                    } else {
                                        0
                                    }
                                    AppIconTile(
                                        label = label,
                                        componentName = app.componentName,
                                        packageName = app.packageName,
                                        iconSize = settings.iconSizeDp.dp,
                                        showLabel = settings.drawerLabels,
                                        hapticEnabled = settings.hapticFeedback,
                                        iconCache = iconCache,
                                        loadIcon = loadIcon,
                                        onGlassSurface = true,
                                        iconShape = settings.iconShape,
                                        iconCacheKey = buildCacheKey(app.componentName),
                                        badgeCount = count,
                                        badgeStyle = settings.badgeStyle,
                                        badgeColor = Color(settings.badgeColorArgb),
                                        badgeScale = settings.badgeScale,
                                        labelSizeSp = settings.labelSizeSp,
                                        onClick = { onLaunchApp(app.componentName, app.packageName) },
                                        onLongClick = {
                                            onAppLongPress(
                                                AppActionTarget(
                                                    componentName = app.componentName,
                                                    packageName = app.packageName,
                                                    label = label,
                                                    isFromDrawer = true
                                                )
                                            )
                                        }
                                    )
                                }
                            }

                            if (settings.showAZSidebar && selectedCategory == DrawerTab.ALL.id && visibleApps.size > 12) {
                                val headerCount =
                                    (if (searchQuery.isBlank() && settings.showFrequentApps && frequentStrip.isNotEmpty()) 1 else 0) +
                                        (if (searchQuery.isBlank() && settings.showRecentApps && recentStrip.isNotEmpty()) 1 else 0)

                                Column(
                                    modifier = Modifier
                                        .width(22.dp)
                                        .fillMaxHeight()
                                        .padding(vertical = 8.dp)
                                        .pointerInput(letterFirstIndex, headerCount) {
                                            detectDragGestures { change, _ ->
                                                change.consume()
                                                val fraction = (change.position.y / size.height.coerceAtLeast(1))
                                                    .coerceIn(0f, 0.999f)
                                                val idx = (fraction * alphabetLetters.size).toInt()
                                                    .coerceIn(0, alphabetLetters.lastIndex)
                                                val targetLetter = alphabetLetters[idx]
                                                val targetItem = letterFirstIndex[targetLetter]
                                                if (targetItem != null) {
                                                    scope.launch {
                                                        gridState.scrollToItem(targetItem + headerCount)
                                                    }
                                                }
                                            }
                                        },
                                    verticalArrangement = Arrangement.SpaceEvenly,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    alphabetLetters.forEach { letter ->
                                        val available = letterFirstIndex.containsKey(letter)
                                        Text(
                                            text = letter,
                                            fontSize = 9.sp,
                                            fontWeight = if (available) FontWeight.Bold else FontWeight.Normal,
                                            color = if (available) glass.textPrimary else glass.textSecondary.copy(alpha = 0.4f),
                                            modifier = Modifier.clickable(enabled = available) {
                                                val targetItem = letterFirstIndex[letter] ?: return@clickable
                                                scope.launch {
                                                    gridState.scrollToItem(targetItem + headerCount)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartStripRow(
    title: String,
    apps: List<Triple<InstalledApp, String, AppOverrideEntity?>>,
    badges: Map<String, NotificationSummary>,
    settings: AliumSettings,
    iconCache: IconCache,
    loadIcon: suspend (String, String) -> ImageBitmap?,
    buildCacheKey: (String) -> String,
    onLaunchApp: (componentName: String, packageName: String) -> Unit,
    onAppLongPress: (AppActionTarget) -> Unit
) {
    val glass = LocalAliumGlass.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(glass.panelBase.copy(alpha = 0.35f))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = glass.textSecondary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(apps, key = { "${title}_${it.first.componentName}" }) { (app, label, ov) ->
                val count = if (settings.badgesEnabled && (ov?.badgesEnabled != false)) {
                    badges[app.packageName]?.count ?: 0
                } else {
                    0
                }
                AppIconTile(
                    label = label,
                    componentName = app.componentName,
                    packageName = app.packageName,
                    iconSize = 48.dp,
                    showLabel = settings.drawerLabels,
                    hapticEnabled = settings.hapticFeedback,
                    iconCache = iconCache,
                    loadIcon = loadIcon,
                    onGlassSurface = true,
                    iconShape = settings.iconShape,
                    iconCacheKey = buildCacheKey(app.componentName),
                    badgeCount = count,
                    badgeStyle = settings.badgeStyle,
                    badgeColor = Color(settings.badgeColorArgb),
                    badgeScale = settings.badgeScale,
                    labelSizeSp = settings.labelSizeSp,
                    onClick = { onLaunchApp(app.componentName, app.packageName) },
                    onLongClick = {
                        onAppLongPress(
                            AppActionTarget(
                                componentName = app.componentName,
                                packageName = app.packageName,
                                label = label,
                                isFromDrawer = true
                            )
                        )
                    }
                )
            }
        }
    }
}
