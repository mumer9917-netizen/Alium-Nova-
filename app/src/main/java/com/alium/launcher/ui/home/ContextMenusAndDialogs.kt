package com.alium.launcher.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.alium.launcher.data.apps.AppShortcutItem
import com.alium.launcher.data.db.AppOverrideEntity
import com.alium.launcher.data.db.HomeItemEntity
import com.alium.launcher.data.icons.IconPackDrawableEntry
import com.alium.launcher.data.icons.IconPackInfo
import com.alium.launcher.data.icons.IconPackManager
import com.alium.launcher.data.settings.GestureAction
import com.alium.launcher.data.widgets.AliumWidgetHostManager
import com.alium.launcher.data.widgets.WidgetProviderItem
import com.alium.launcher.ui.components.LiquidGlassOutlinedButton
import com.alium.launcher.ui.components.LiquidGlassSurface
import com.alium.launcher.ui.theme.AliumColors
import com.alium.launcher.ui.theme.LocalAliumGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppActionTarget(
    val componentName: String,
    val packageName: String,
    val label: String,
    val homeItem: HomeItemEntity? = null,
    val isFromDrawer: Boolean = false
)

@Composable
fun AppContextMenuOverlay(
    target: AppActionTarget,
    shortcuts: List<AppShortcutItem>,
    isHidden: Boolean,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
    onPinShortcut: (AppShortcutItem) -> Unit,
    onPinAppToHome: () -> Unit,
    onStartMoveMode: (() -> Unit)?,
    onRemoveFromHome: (() -> Unit)?,
    onEditApp: () -> Unit,
    onToggleHideApp: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onUninstallApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalAliumGlass.current
    val scrimInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AliumColors.Obsidian.copy(alpha = 0.56f))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = onDismiss
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(28.dp),
            enableBackdropBlurLayer = true
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = target.label,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = target.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close", tint = glass.textPrimary)
                        }
                    }
                }

                if (shortcuts.isNotEmpty()) {
                    item {
                        HorizontalDivider(color = glass.panelEdge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "App Shortcuts",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textSecondary
                        )
                    }
                    items(shortcuts, key = { it.id }) { shortcut ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(glass.panelBase.copy(alpha = 0.45f))
                                .clickable {
                                    onLaunchShortcut(shortcut)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = shortcut.shortLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    onPinShortcut(shortcut)
                                    onDismiss()
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PushPin,
                                    contentDescription = "Pin shortcut to home",
                                    tint = glass.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                item { HorizontalDivider(color = glass.panelEdge) }

                if (target.isFromDrawer) {
                    item {
                        ActionMenuRow(
                            icon = Icons.AutoMirrored.Outlined.AddToHomeScreen,
                            label = "Add to Home Screen",
                            onClick = {
                                onPinAppToHome()
                                onDismiss()
                            }
                        )
                    }
                }

                if (onStartMoveMode != null) {
                    item {
                        ActionMenuRow(
                            icon = Icons.Outlined.OpenWith,
                            label = "Move / Drag on Home Screen",
                            onClick = {
                                onStartMoveMode()
                                onDismiss()
                            }
                        )
                    }
                }

                item {
                    ActionMenuRow(
                        icon = Icons.Outlined.Edit,
                        label = "Customize Icon, Label & Swipe",
                        onClick = {
                            onEditApp()
                        }
                    )
                }

                item {
                    ActionMenuRow(
                        icon = Icons.Outlined.VisibilityOff,
                        label = if (isHidden) "Unhide in App Drawer" else "Hide from App Drawer",
                        onClick = {
                            onToggleHideApp()
                            onDismiss()
                        }
                    )
                }

                if (onRemoveFromHome != null) {
                    item {
                        ActionMenuRow(
                            icon = Icons.Outlined.DeleteOutline,
                            label = "Remove from Home",
                            onClick = {
                                onRemoveFromHome()
                                onDismiss()
                            }
                        )
                    }
                }

                item {
                    ActionMenuRow(
                        icon = Icons.Outlined.Info,
                        label = "App Info",
                        onClick = {
                            onOpenAppInfo()
                            onDismiss()
                        }
                    )
                }

                item {
                    ActionMenuRow(
                        icon = Icons.Outlined.DeleteOutline,
                        label = "Uninstall App",
                        onClick = {
                            onUninstallApp()
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val glass = LocalAliumGlass.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(glass.panelBase.copy(alpha = 0.35f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = glass.textPrimary, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = glass.textPrimary
        )
    }
}

@Composable
fun EditAppCustomizationDialog(
    target: AppActionTarget,
    existingOverride: AppOverrideEntity?,
    installedPacks: List<IconPackInfo>,
    iconPackManager: IconPackManager,
    onPickCustomImage: () -> Unit,
    onSave: (
        customLabel: String?,
        categoryTag: String?,
        badgesEnabled: Boolean,
        packPkg: String?,
        packDrawable: String?,
        swipeAction: GestureAction
    ) -> Unit,
    onResetIcon: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalAliumGlass.current
    var labelText by remember(target.componentName) {
        mutableStateOf(existingOverride?.customLabel ?: target.label)
    }
    var categoryText by remember(target.componentName) {
        mutableStateOf(existingOverride?.categoryTag.orEmpty())
    }
    var badgesEnabled by remember(target.componentName) {
        mutableStateOf(existingOverride?.badgesEnabled ?: true)
    }
    var selectedPackPkg by remember(target.componentName) {
        mutableStateOf(existingOverride?.customIconPackPkg)
    }
    var selectedDrawable by remember(target.componentName) {
        mutableStateOf(existingOverride?.customIconDrawable)
    }
    var selectedSwipe by remember(target.componentName) {
        val currentName = target.homeItem?.swipeAction
        mutableStateOf(
            GestureAction.entries.firstOrNull { it.name == currentName } ?: GestureAction.NONE
        )
    }
    var showPackBrowser by remember { mutableStateOf(false) }

    val packEntries by produceState<List<IconPackDrawableEntry>>(
        initialValue = emptyList(),
        key1 = selectedPackPkg,
        key2 = showPackBrowser
    ) {
        val pkg = selectedPackPkg
        value = if (showPackBrowser && !pkg.isNullOrBlank()) {
            withContext(Dispatchers.IO) { iconPackManager.getPackDrawableEntries(pkg, limit = 90) }
        } else {
            emptyList()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AliumColors.Obsidian.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(28.dp),
            enableBackdropBlurLayer = true
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Customize ${target.label}",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textPrimary
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close", tint = glass.textPrimary)
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = labelText,
                        onValueChange = { labelText = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Custom Label") }
                    )
                }

                item {
                    OutlinedTextField(
                        value = categoryText,
                        onValueChange = { categoryText = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Drawer Category Tag (optional, e.g. Work, Social)") }
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Show Notification Badge",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textPrimary
                        )
                        Switch(checked = badgesEnabled, onCheckedChange = { badgesEnabled = it })
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassOutlinedButton(
                            onClick = onPickCustomImage,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Image, contentDescription = null, tint = glass.textPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gallery Icon", color = glass.textPrimary, maxLines = 1)
                        }
                        LiquidGlassOutlinedButton(
                            onClick = onResetIcon,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, tint = glass.textPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset Icon", color = glass.textPrimary, maxLines = 1)
                        }
                    }
                }

                if (installedPacks.isNotEmpty()) {
                    item {
                        Text(
                            text = "Choose from Icon Pack",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            installedPacks.take(3).forEach { pack ->
                                val selected = selectedPackPkg == pack.packageName
                                LiquidGlassOutlinedButton(
                                    onClick = {
                                        selectedPackPkg = pack.packageName
                                        showPackBrowser = true
                                    },
                                    borderColor = if (selected) glass.accent else null
                                ) {
                                    Text(pack.label, color = glass.textPrimary, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                if (showPackBrowser && packEntries.isNotEmpty() && selectedPackPkg != null) {
                    item {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            contentPadding = PaddingValues(4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(packEntries, key = { it.drawableName }) { entry ->
                                val previewBmp by produceState<ImageBitmap?>(initialValue = null, key1 = entry.drawableName) {
                                    value = withContext(Dispatchers.IO) {
                                        iconPackManager.loadPackNamedDrawable(selectedPackPkg!!, entry.drawableName)
                                            ?.let { iconPackManager.drawableToBoundedBitmap(it, 96).asImageBitmap() }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selectedDrawable == entry.drawableName) {
                                                glass.accent.copy(alpha = 0.35f)
                                            } else {
                                                glass.panelBase.copy(alpha = 0.4f)
                                            }
                                        )
                                        .clickable { selectedDrawable = entry.drawableName }
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (previewBmp != null) {
                                        Image(
                                            bitmap = previewBmp!!,
                                            contentDescription = entry.drawableName,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Fit
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (target.homeItem != null) {
                    item {
                        Text(
                            text = "Swipe-Up Icon Gesture",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                GestureAction.NONE,
                                GestureAction.OPEN_SEARCH,
                                GestureAction.OPEN_DRAWER,
                                GestureAction.OPEN_SETTINGS
                            ).forEach { act ->
                                LiquidGlassOutlinedButton(
                                    onClick = { selectedSwipe = act },
                                    borderColor = if (selectedSwipe == act) glass.accent else null
                                ) {
                                    Text(
                                        text = if (act == GestureAction.NONE) "Off" else act.label,
                                        color = glass.textPrimary,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel", color = glass.textSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        LiquidGlassOutlinedButton(
                            onClick = {
                                onSave(
                                    labelText.trim().takeIf { it.isNotBlank() && it != target.label },
                                    categoryText.trim().takeIf { it.isNotBlank() },
                                    badgesEnabled,
                                    selectedPackPkg,
                                    selectedDrawable,
                                    selectedSwipe
                                )
                                onDismiss()
                            }
                        ) {
                            Text("Save", color = glass.textPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeCanvasMenuOverlay(
    homeLocked: Boolean,
    canRemoveCurrentPage: Boolean,
    onAddWidget: () -> Unit,
    onAddPage: () -> Unit,
    onRemoveCurrentPage: () -> Unit,
    onToggleHomeLock: () -> Unit,
    onOpenWallpaperSettings: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalAliumGlass.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AliumColors.Obsidian.copy(alpha = 0.56f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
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
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Home Workspace",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = glass.textPrimary)
                    }
                }

                ActionMenuRow(
                    icon = Icons.Outlined.Widgets,
                    label = "Add Android Widget",
                    onClick = {
                        onAddWidget()
                    }
                )
                ActionMenuRow(
                    icon = Icons.Outlined.AddBox,
                    label = "Add New Home Page",
                    onClick = {
                        onAddPage()
                        onDismiss()
                    }
                )
                if (canRemoveCurrentPage) {
                    ActionMenuRow(
                        icon = Icons.Outlined.DeleteOutline,
                        label = "Remove Current Page",
                        onClick = {
                            onRemoveCurrentPage()
                            onDismiss()
                        }
                    )
                }
                ActionMenuRow(
                    icon = if (homeLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                    label = if (homeLocked) "Unlock Home Layout" else "Lock Home Layout",
                    onClick = {
                        onToggleHomeLock()
                        onDismiss()
                    }
                )
                ActionMenuRow(
                    icon = Icons.Outlined.Wallpaper,
                    label = "Wallpaper & Effects",
                    onClick = {
                        onOpenWallpaperSettings()
                        onDismiss()
                    }
                )
                ActionMenuRow(
                    icon = Icons.Outlined.Settings,
                    label = "ALIUM Settings",
                    onClick = {
                        onOpenSettings()
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
fun WidgetPickerSheet(
    widgetHostManager: AliumWidgetHostManager,
    onSelectWidget: (WidgetProviderItem) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalAliumGlass.current
    var providers by remember { mutableStateOf<List<WidgetProviderItem>>(emptyList()) }
    var filter by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        providers = withContext(Dispatchers.IO) {
            widgetHostManager.getInstalledWidgetProviders()
        }
    }

    val filtered = remember(providers, filter) {
        val clean = filter.trim().lowercase()
        if (clean.isBlank()) providers
        else providers.filter {
            it.appLabel.lowercase().contains(clean) || it.widgetLabel.lowercase().contains(clean)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AliumColors.Obsidian.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(14.dp)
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Android Widgets",
                        style = MaterialTheme.typography.headlineSmall,
                        color = glass.textPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = glass.textPrimary)
                    }
                }

                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Filter widgets") }
                )

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No matching system widgets found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.provider.flattenToString() }) { item ->
                            val preview by produceState<ImageBitmap?>(
                                initialValue = null,
                                key1 = item.provider.flattenToString()
                            ) {
                                value = withContext(Dispatchers.IO) {
                                    widgetHostManager.loadWidgetPreviewDrawable(item.info)?.let { drawable ->
                                        val w = drawable.intrinsicWidth.coerceIn(72, 320)
                                        val h = drawable.intrinsicHeight.coerceIn(72, 220)
                                        val bmp = android.graphics.Bitmap.createBitmap(
                                            w,
                                            h,
                                            android.graphics.Bitmap.Config.ARGB_8888
                                        )
                                        val canvas = android.graphics.Canvas(bmp)
                                        drawable.setBounds(0, 0, canvas.width, canvas.height)
                                        drawable.draw(canvas)
                                        bmp.asImageBitmap()
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(glass.panelBase.copy(alpha = 0.5f))
                                    .clickable { onSelectWidget(item) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 78.dp, height = 58.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(glass.panelHighlight.copy(alpha = 0.35f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (preview != null) {
                                        Image(
                                            bitmap = preview!!,
                                            contentDescription = item.widgetLabel,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(4.dp),
                                            contentScale = ContentScale.Fit
                                        )
                                    } else {
                                        Icon(
                                            Icons.Outlined.Widgets,
                                            contentDescription = null,
                                            tint = glass.textSecondary
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.widgetLabel,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = glass.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.appLabel} • ${item.targetCellWidth}×${item.targetCellHeight}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
