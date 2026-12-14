package com.alium.launcher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.alium.launcher.R
import com.alium.launcher.data.apps.IconCache
import com.alium.launcher.data.db.HomeItemEntity
import com.alium.launcher.data.settings.ThemeMode
import com.alium.launcher.ui.components.LiquidGlassOutlinedButton
import com.alium.launcher.ui.components.LiquidGlassSurface
import com.alium.launcher.ui.theme.AliumColors
import com.alium.launcher.ui.theme.LocalAliumGlass

@Composable
fun HomeScreen(
    state: HomeUiState,
    iconCache: IconCache,
    loadIcon: suspend (String, String) -> ImageBitmap?,
    onLaunchApp: (componentName: String, packageName: String) -> Unit,
    onSetDefaultHomeClick: () -> Unit,
    onToggleAllApps: (Boolean) -> Unit,
    onCycleThemeMode: () -> Unit,
    onDismissLaunchError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalAliumGlass.current
    val settings = state.settings

    val itemsByCell = remember(state.homeItems) {
        state.homeItems.associateBy { it.cellX to it.cellY }
    }
    val dockItemsBySlot = remember(state.dockItems) {
        state.dockItems.associateBy { it.cellX }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        AliumColors.Obsidian.copy(alpha = 0.36f),
                        AliumColors.DeepSlate.copy(alpha = 0.16f),
                        AliumColors.Obsidian.copy(alpha = 0.44f)
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            HomeTopHeader(
                themeMode = settings.themeMode,
                isDefaultLauncher = state.isDefaultLauncher,
                onCycleThemeMode = onCycleThemeMode,
                onSetDefaultHomeClick = onSetDefaultHomeClick,
                onOpenAllApps = { onToggleAllApps(true) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val cellHeight = maxHeight / settings.gridRows.coerceAtLeast(1)
                val adaptiveIconSize = (cellHeight * 0.54f)
                    .coerceIn(36.dp, settings.iconSizeDp.dp)
                val showGridLabels = settings.showHomeLabels && cellHeight >= 74.dp

                if (state.isLoadingApps && state.homeItems.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        LiquidGlassSurface(shape = RoundedCornerShape(20.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = glass.accent
                                )
                                Text(
                                    text = stringResource(R.string.loading_apps),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textPrimary
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (row in 0 until settings.gridRows) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                for (col in 0 until settings.gridColumns) {
                                    val item = itemsByCell[col to row]
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (item != null && item.itemType == HomeItemEntity.TYPE_APP) {
                                            AppIconTile(
                                                label = item.label,
                                                componentName = item.componentName,
                                                packageName = item.packageName,
                                                iconSize = adaptiveIconSize,
                                                showLabel = showGridLabels,
                                                hapticEnabled = settings.hapticFeedback,
                                                iconCache = iconCache,
                                                loadIcon = loadIcon,
                                                onGlassSurface = false,
                                                onClick = {
                                                    onLaunchApp(item.componentName, item.packageName)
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

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 20.dp, height = 6.dp)
                        .background(glass.accent.copy(alpha = 0.88f), CircleShape)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (slot in 0 until settings.dockColumns) {
                        val dockItem = dockItemsBySlot[slot]
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            if (dockItem != null && dockItem.itemType == HomeItemEntity.TYPE_APP) {
                                AppIconTile(
                                    label = dockItem.label,
                                    componentName = dockItem.componentName,
                                    packageName = dockItem.packageName,
                                    iconSize = (settings.iconSizeDp - 4).coerceIn(40, 56).dp,
                                    showLabel = settings.showDockLabels,
                                    hapticEnabled = settings.hapticFeedback,
                                    iconCache = iconCache,
                                    loadIcon = loadIcon,
                                    onGlassSurface = true,
                                    onClick = {
                                        onLaunchApp(dockItem.componentName, dockItem.packageName)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = state.isAllAppsOpen,
            enter = fadeIn() + slideInVertically { it / 6 },
            exit = fadeOut() + slideOutVertically { it / 6 }
        ) {
            AllAppsOverlaySheet(
                state = state,
                iconCache = iconCache,
                loadIcon = loadIcon,
                onLaunchApp = onLaunchApp,
                onClose = { onToggleAllApps(false) }
            )
        }

        if (state.launchError) {
            Snackbar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                action = {
                    TextButton(onClick = onDismissLaunchError) {
                        Text(text = stringResource(R.string.close))
                    }
                }
            ) {
                Text(text = stringResource(R.string.open_app_failed))
            }
        }
    }
}

@Composable
private fun HomeTopHeader(
    themeMode: ThemeMode,
    isDefaultLauncher: Boolean,
    onCycleThemeMode: () -> Unit,
    onSetDefaultHomeClick: () -> Unit,
    onOpenAllApps: () -> Unit
) {
    val glass = LocalAliumGlass.current
    val allAppsLabel = stringResource(R.string.all_apps)
    val setDefaultLabel = stringResource(R.string.set_default_home)
    val themeModeLabel = when (themeMode) {
        ThemeMode.SYSTEM -> "Auto"
        ThemeMode.DARK -> "Dark"
        ThemeMode.LIGHT -> "Light"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isDefaultLauncher) {
                            stringResource(R.string.default_home_active)
                        } else {
                            "Spatial Liquid Glass"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassOutlinedButton(
                        onClick = onCycleThemeMode,
                        modifier = Modifier.semantics {
                            contentDescription = "Theme: $themeModeLabel"
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Contrast,
                            contentDescription = null,
                            tint = glass.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = themeModeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textPrimary,
                            maxLines = 1
                        )
                    }

                    LiquidGlassOutlinedButton(
                        onClick = onOpenAllApps,
                        modifier = Modifier.semantics { contentDescription = allAppsLabel }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Apps,
                            contentDescription = null,
                            tint = glass.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = allAppsLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (!isDefaultLauncher) {
            LiquidGlassOutlinedButton(
                onClick = onSetDefaultHomeClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = setDefaultLabel },
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Home,
                    contentDescription = null,
                    tint = glass.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = setDefaultLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AllAppsOverlaySheet(
    state: HomeUiState,
    iconCache: IconCache,
    loadIcon: suspend (String, String) -> ImageBitmap?,
    onLaunchApp: (componentName: String, packageName: String) -> Unit,
    onClose: () -> Unit
) {
    val glass = LocalAliumGlass.current
    val closeText = stringResource(R.string.close)
    val scrimInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AliumColors.Obsidian.copy(alpha = 0.45f))
            .clickable(
                interactionSource = scrimInteraction,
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
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.all_apps),
                        style = MaterialTheme.typography.headlineSmall,
                        color = glass.textPrimary
                    )
                    LiquidGlassOutlinedButton(
                        onClick = onClose,
                        modifier = Modifier.semantics { contentDescription = closeText }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = null,
                            tint = glass.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = closeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                when {
                    state.isLoadingApps && state.installedApps.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = glass.accent)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.loading_apps),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textSecondary
                                )
                            }
                        }
                    }

                    state.installedApps.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.no_apps_found),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textSecondary
                            )
                        }
                    }

                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(state.settings.gridColumns),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = state.installedApps,
                                key = { it.componentName }
                            ) { app ->
                                AppIconTile(
                                    label = app.label,
                                    componentName = app.componentName,
                                    packageName = app.packageName,
                                    iconSize = state.settings.iconSizeDp.dp,
                                    showLabel = true,
                                    hapticEnabled = state.settings.hapticFeedback,
                                    iconCache = iconCache,
                                    loadIcon = loadIcon,
                                    onGlassSurface = true,
                                    onClick = { onLaunchApp(app.componentName, app.packageName) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
