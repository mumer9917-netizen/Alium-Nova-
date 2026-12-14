package com.alium.launcher.ui.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alium.launcher.data.apps.IconCache
import com.alium.launcher.data.db.HomeItemEntity
import com.alium.launcher.data.settings.BadgeStyle
import com.alium.launcher.data.settings.IconShape
import com.alium.launcher.ui.theme.AliumColors
import com.alium.launcher.ui.theme.LocalAliumGlass
import com.alium.launcher.ui.theme.LocalAliumVisualPolicy

fun iconShapeToComposeShape(shape: IconShape, iconSize: Dp): Shape {
    return when (shape) {
        IconShape.CIRCLE -> CircleShape
        IconShape.ROUNDED_SQUARE -> RoundedCornerShape(iconSize * 0.22f)
        IconShape.SQUIRCLE -> RoundedCornerShape(iconSize * 0.30f)
        IconShape.TEARDROP -> RoundedCornerShape(
            topStart = iconSize * 0.48f,
            topEnd = iconSize * 0.48f,
            bottomEnd = iconSize * 0.14f,
            bottomStart = iconSize * 0.48f
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppIconTile(
    label: String,
    componentName: String,
    packageName: String,
    iconSize: Dp,
    showLabel: Boolean,
    hapticEnabled: Boolean,
    iconCache: IconCache,
    loadIcon: suspend (String, String) -> ImageBitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onGlassSurface: Boolean = false,
    iconShape: IconShape = IconShape.SQUIRCLE,
    iconCacheKey: String = componentName,
    badgeCount: Int = 0,
    badgeStyle: BadgeStyle = BadgeStyle.COUNT,
    badgeColor: Color? = null,
    badgeScale: Float = 1.0f,
    labelSizeSp: Int = 11,
    onLongClick: (() -> Unit)? = null,
    onSwipeUp: (() -> Unit)? = null
) {
    val glass = LocalAliumGlass.current
    val policy = LocalAliumVisualPolicy.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !policy.reducedMotion) 0.91f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "app_icon_press_scale"
    )

    val iconBitmap by produceState<ImageBitmap?>(
        initialValue = iconCache.get(iconCacheKey) ?: iconCache.get(componentName),
        key1 = iconCacheKey,
        key2 = componentName
    ) {
        value = iconCache.get(iconCacheKey) ?: loadIcon(componentName, packageName)
    }

    val shape = remember(iconShape, iconSize) { iconShapeToComposeShape(iconShape, iconSize) }
    val labelColor = if (onGlassSurface) glass.textPrimary else AliumColors.PureWhite
    val baseStyle = MaterialTheme.typography.labelSmall.copy(fontSize = labelSizeSp.sp)
    val labelStyle = if (onGlassSurface) {
        baseStyle
    } else {
        baseStyle.copy(
            shadow = Shadow(
                color = Color.Black.copy(alpha = 0.78f),
                offset = Offset(0f, 1.5f),
                blurRadius = 4f
            )
        )
    }

    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }
    val swipeModifier = if (onSwipeUp != null) {
        Modifier.pointerInput(onSwipeUp) {
            detectVerticalDragGestures(
                onDragStart = { dragAccumulatedY = 0f },
                onDragEnd = {
                    if (dragAccumulatedY < -64f) {
                        if (hapticEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSwipeUp()
                    }
                    dragAccumulatedY = 0f
                },
                onDragCancel = { dragAccumulatedY = 0f },
                onVerticalDrag = { _, dragAmount ->
                    dragAccumulatedY += dragAmount
                }
            )
        }
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .semantics {
                contentDescription = if (badgeCount > 0) "$label, $badgeCount notifications" else label
            }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(18.dp))
            .then(swipeModifier)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    if (hapticEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                },
                onLongClick = onLongClick?.let { longAction ->
                    {
                        if (hapticEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        longAction()
                    }
                }
            )
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(iconSize),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(glass.panelBase.copy(alpha = 0.28f))
                    .border(
                        BorderStroke(0.75.dp, glass.panelEdge.copy(alpha = 0.48f)),
                        shape
                    ),
                contentAlignment = Alignment.Center
            ) {
                val loaded = iconBitmap
                if (loaded != null) {
                    Image(
                        bitmap = loaded,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(2.dp)
                            .clip(shape),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Text(
                        text = label.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                }
            }

            if (badgeCount > 0) {
                NotificationBadgePill(
                    count = badgeCount,
                    style = badgeStyle,
                    badgeColor = badgeColor ?: glass.accent,
                    scale = badgeScale,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-4).dp)
                )
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = label,
                style = labelStyle,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun NotificationBadgePill(
    count: Int,
    style: BadgeStyle,
    badgeColor: Color,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val safeScale = scale.coerceIn(0.75f, 1.4f)
    val luminance = (0.299f * badgeColor.red + 0.587f * badgeColor.green + 0.114f * badgeColor.blue)
    val textColor = if (luminance > 0.55f) AliumColors.Obsidian else AliumColors.PureWhite

    if (style == BadgeStyle.DOT) {
        Box(
            modifier = modifier
                .size((11f * safeScale).dp)
                .clip(CircleShape)
                .background(badgeColor)
                .border(1.dp, AliumColors.Obsidian.copy(alpha = 0.55f), CircleShape)
        )
    } else {
        val label = if (count > 99) "99+" else count.toString()
        Box(
            modifier = modifier
                .defaultMinSize(minWidth = (18f * safeScale).dp, minHeight = (18f * safeScale).dp)
                .clip(CircleShape)
                .background(badgeColor)
                .border(1.dp, AliumColors.Obsidian.copy(alpha = 0.55f), CircleShape)
                .padding(horizontal = (4.5f * safeScale).dp, vertical = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = textColor,
                fontSize = (9.5f * safeScale).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderIconTile(
    title: String,
    previewItems: List<HomeItemEntity>,
    iconSize: Dp,
    showLabel: Boolean,
    hapticEnabled: Boolean,
    iconCache: IconCache,
    loadIcon: suspend (String, String) -> ImageBitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onGlassSurface: Boolean = false,
    iconShape: IconShape = IconShape.SQUIRCLE,
    badgeCount: Int = 0,
    badgeStyle: BadgeStyle = BadgeStyle.COUNT,
    badgeColor: Color? = null,
    badgeScale: Float = 1.0f,
    labelSizeSp: Int = 11,
    folderBackgroundColor: Color? = null,
    onLongClick: (() -> Unit)? = null
) {
    val glass = LocalAliumGlass.current
    val policy = LocalAliumVisualPolicy.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !policy.reducedMotion) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "folder_icon_press_scale"
    )

    val shape = remember(iconShape, iconSize) { iconShapeToComposeShape(iconShape, iconSize) }
    val labelColor = if (onGlassSurface) glass.textPrimary else AliumColors.PureWhite
    val baseStyle = MaterialTheme.typography.labelSmall.copy(fontSize = labelSizeSp.sp)
    val labelStyle = if (onGlassSurface) {
        baseStyle
    } else {
        baseStyle.copy(
            shadow = Shadow(
                color = Color.Black.copy(alpha = 0.78f),
                offset = Offset(0f, 1.5f),
                blurRadius = 4f
            )
        )
    }

    val topFour = remember(previewItems) { previewItems.take(4) }
    val bgColor = folderBackgroundColor ?: glass.panelBase

    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .semantics { contentDescription = "Folder: $title" }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    if (hapticEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                },
                onLongClick = onLongClick?.let { longAction ->
                    {
                        if (hapticEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        longAction()
                    }
                }
            )
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(iconSize),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(bgColor.copy(alpha = 0.72f))
                    .border(BorderStroke(1.dp, glass.specularTop), shape)
                    .padding((iconSize * 0.14f).coerceAtLeast(4.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    for (rowIndex in 0 until 2) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            for (colIndex in 0 until 2) {
                                val miniItem = topFour.getOrNull(rowIndex * 2 + colIndex)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (miniItem != null) {
                                        val miniBitmap by produceState<ImageBitmap?>(
                                            initialValue = iconCache.get(miniItem.componentName),
                                            key1 = miniItem.componentName
                                        ) {
                                            value = loadIcon(miniItem.componentName, miniItem.packageName)
                                        }
                                        if (miniBitmap != null) {
                                            Image(
                                                bitmap = miniBitmap!!,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(4.dp)),
                                                contentScale = ContentScale.Fit
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (badgeCount > 0) {
                NotificationBadgePill(
                    count = badgeCount,
                    style = badgeStyle,
                    badgeColor = badgeColor ?: glass.accent,
                    scale = badgeScale,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-4).dp)
                )
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = title,
                style = labelStyle,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
