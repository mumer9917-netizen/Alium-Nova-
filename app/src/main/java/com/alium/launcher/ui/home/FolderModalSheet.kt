package com.alium.launcher.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import com.alium.launcher.data.apps.IconCache
import com.alium.launcher.data.apps.InstalledApp
import com.alium.launcher.data.db.FolderEntity
import com.alium.launcher.data.db.HomeItemEntity
import com.alium.launcher.data.notifications.NotificationSummary
import com.alium.launcher.data.settings.AliumSettings
import com.alium.launcher.ui.components.LiquidGlassOutlinedButton
import com.alium.launcher.ui.components.LiquidGlassSurface
import com.alium.launcher.ui.theme.AliumColors
import com.alium.launcher.ui.theme.LocalAliumGlass

@Composable
fun FolderModalSheet(
    folder: FolderEntity,
    items: List<HomeItemEntity>,
    allInstalledApps: List<InstalledApp>,
    badges: Map<String, NotificationSummary>,
    settings: AliumSettings,
    iconCache: IconCache,
    loadIcon: suspend (String, String) -> ImageBitmap?,
    onLaunchItem: (HomeItemEntity) -> Unit,
    onRenameFolder: (String) -> Unit,
    onUpdateFolderAppearance: (layoutStyle: String, bgArgb: Long) -> Unit,
    onAddAppToFolder: (InstalledApp) -> Unit,
    onRemoveFromFolderToHome: (HomeItemEntity) -> Unit,
    onDeleteFolder: () -> Unit,
    onClose: () -> Unit
) {
    val glass = LocalAliumGlass.current
    var isEditingTitle by remember(folder.id) { mutableStateOf(false) }
    var draftTitle by remember(folder.id, folder.title) { mutableStateOf(folder.title) }
    var showAddAppsPicker by remember(folder.id) { mutableStateOf(false) }
    val scrimInteraction = remember { MutableInteractionSource() }

    val tintOptions = remember {
        listOf(
            0xCC171C24L to "Obsidian",
            0xCC242C38L to "Steel",
            0xCC3B4252L to "Silver Slate",
            0xCCF1F5F9L to "Frost Light"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AliumColors.Obsidian.copy(alpha = 0.52f))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = onClose
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp)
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
                    .background(Color(folder.backgroundArgb).copy(alpha = 0.34f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (isEditingTitle) {
                        OutlinedTextField(
                            value = draftTitle,
                            onValueChange = { draftTitle = it },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            label = { Text("Folder name") }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                onRenameFolder(draftTitle)
                                isEditingTitle = false
                            }
                        ) {
                            Icon(Icons.Outlined.Check, contentDescription = "Save name", tint = glass.textPrimary)
                        }
                    } else {
                        Text(
                            text = folder.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = glass.textPrimary,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { isEditingTitle = true }
                                .padding(vertical = 4.dp)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val nextStyle = if (folder.layoutStyle == FolderEntity.LAYOUT_GRID) {
                                    FolderEntity.LAYOUT_LIST
                                } else {
                                    FolderEntity.LAYOUT_GRID
                                }
                                onUpdateFolderAppearance(nextStyle, folder.backgroundArgb)
                            }
                        ) {
                            Icon(
                                imageVector = if (folder.layoutStyle == FolderEntity.LAYOUT_GRID) {
                                    Icons.AutoMirrored.Outlined.ViewList
                                } else {
                                    Icons.Outlined.GridView
                                },
                                contentDescription = "Switch folder layout",
                                tint = glass.textPrimary
                            )
                        }
                        IconButton(onClick = { showAddAppsPicker = !showAddAppsPicker }) {
                            Icon(Icons.Outlined.Add, contentDescription = "Add app to folder", tint = glass.textPrimary)
                        }
                        IconButton(onClick = onDeleteFolder) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete folder", tint = glass.textPrimary)
                        }
                        IconButton(onClick = onClose) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close folder", tint = glass.textPrimary)
                        }
                    }
                }

                // Folder glass tint selector
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tint:",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                    tintOptions.forEach { (argb, label) ->
                        val selected = folder.backgroundArgb == argb
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    BorderStroke(if (selected) 2.dp else 1.dp, if (selected) glass.accent else glass.panelEdge),
                                    CircleShape
                                )
                                .clickable {
                                    onUpdateFolderAppearance(folder.layoutStyle, argb)
                                }
                        )
                    }
                }

                if (showAddAppsPicker) {
                    val existingComponents = remember(items) { items.mapTo(mutableSetOf()) { it.componentName } }
                    val addable = remember(allInstalledApps, existingComponents) {
                        allInstalledApps.filterNot { it.componentName in existingComponents }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(addable, key = { it.componentName }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(glass.panelBase.copy(alpha = 0.4f))
                                    .clickable {
                                        onAddAppToFolder(app)
                                        showAddAppsPicker = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textPrimary
                                )
                                Icon(Icons.Outlined.Add, contentDescription = null, tint = glass.accent)
                            }
                        }
                    }
                } else if (items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        LiquidGlassOutlinedButton(onClick = { showAddAppsPicker = true }) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = glass.textPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add apps to folder", color = glass.textPrimary)
                        }
                    }
                } else if (folder.layoutStyle == FolderEntity.LAYOUT_LIST) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items, key = { it.id }) { item ->
                            val count = badges[item.packageName]?.count ?: 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(glass.panelBase.copy(alpha = 0.45f))
                                    .clickable {
                                        onLaunchItem(item)
                                        if (settings.folderAutoClose) onClose()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (count > 0 && settings.badgesEnabled) "${item.label} ($count)" else item.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onRemoveFromFolderToHome(item) }) {
                                    Text("Move out", color = glass.accent)
                                }
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items, key = { it.id }) { item ->
                            val badgeCount = if (settings.badgesEnabled) {
                                badges[item.packageName]?.count ?: 0
                            } else {
                                0
                            }
                            AppIconTile(
                                label = item.label,
                                componentName = item.componentName,
                                packageName = item.packageName,
                                iconSize = settings.iconSizeDp.dp,
                                showLabel = true,
                                hapticEnabled = settings.hapticFeedback,
                                iconCache = iconCache,
                                loadIcon = loadIcon,
                                onGlassSurface = true,
                                iconShape = settings.iconShape,
                                badgeCount = badgeCount,
                                badgeStyle = settings.badgeStyle,
                                badgeColor = Color(settings.badgeColorArgb),
                                badgeScale = settings.badgeScale,
                                labelSizeSp = settings.labelSizeSp,
                                onClick = {
                                    onLaunchItem(item)
                                    if (settings.folderAutoClose) onClose()
                                },
                                onLongClick = { onRemoveFromFolderToHome(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}
