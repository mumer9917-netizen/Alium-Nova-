package com.alium.launcher.ui.home

import android.appwidget.AppWidgetHostView
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.alium.launcher.data.db.HomeItemEntity
import com.alium.launcher.data.settings.AliumSettings
import com.alium.launcher.data.widgets.AliumWidgetHostManager
import com.alium.launcher.ui.components.LiquidGlassSurface
import com.alium.launcher.ui.theme.LocalAliumGlass
import kotlin.math.roundToInt

@Composable
fun WidgetHostTile(
    item: HomeItemEntity,
    settings: AliumSettings,
    widgetHostManager: AliumWidgetHostManager,
    isEditing: Boolean,
    onToggleEdit: () -> Unit,
    onResizeBy: (dx: Int, dy: Int) -> Unit,
    onConfigureWidget: (Int) -> Unit,
    onRemoveWidget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glass = LocalAliumGlass.current
    val cornerShape = RoundedCornerShape(settings.widgetCornerRadiusDp.dp)
    val providerInfo = remember(item.appWidgetId) {
        widgetHostManager.getAppWidgetInfo(item.appWidgetId)
    }

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxSize()
            .padding(settings.widgetPaddingDp.dp),
        shape = cornerShape,
        enableBackdropBlurLayer = false
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(glass.panelBase.copy(alpha = settings.widgetBackgroundOpacity))
                .clip(cornerShape)
        ) {
            val widthDp = maxWidth.value.roundToInt().coerceAtLeast(48)
            val heightDp = maxHeight.value.roundToInt().coerceAtLeast(48)

            if (providerInfo != null && item.appWidgetId != HomeItemEntity.NO_WIDGET_ID) {
                val hostView: AppWidgetHostView? = remember(item.appWidgetId) {
                    widgetHostManager.createHostView(context, item.appWidgetId)
                }

                if (hostView != null) {
                    LaunchedEffect(hostView, widthDp, heightDp) {
                        widgetHostManager.updateWidgetSize(hostView, widthDp, heightDp)
                    }

                    AndroidView(
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                val parent = hostView.parent as? android.view.ViewGroup
                                parent?.removeView(hostView)
                                addView(
                                    hostView,
                                    FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        },
                        update = { container ->
                            if (hostView.parent !== container) {
                                (hostView.parent as? android.view.ViewGroup)?.removeView(hostView)
                                container.removeAllViews()
                                container.addView(
                                    hostView,
                                    FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    WidgetUnavailableFallback(label = item.label)
                }
            } else {
                WidgetUnavailableFallback(label = item.label)
            }

            if (isEditing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(glass.panelBase.copy(alpha = 0.78f))
                        .border(BorderStroke(1.5.dp, glass.accent), cornerShape)
                        .padding(6.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WidgetMiniIconButton(
                                icon = Icons.Outlined.Remove,
                                description = "Narrower",
                                onClick = { onResizeBy(-1, 0) }
                            )
                            Text(
                                text = "${item.spanX}×${item.spanY}",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textPrimary
                            )
                            WidgetMiniIconButton(
                                icon = Icons.Outlined.Add,
                                description = "Wider",
                                onClick = { onResizeBy(1, 0) }
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WidgetMiniIconButton(
                                icon = Icons.Outlined.Remove,
                                description = "Shorter",
                                onClick = { onResizeBy(0, -1) }
                            )
                            if (providerInfo?.configure != null) {
                                WidgetMiniIconButton(
                                    icon = Icons.Outlined.Tune,
                                    description = "Configure widget",
                                    onClick = { onConfigureWidget(item.appWidgetId) }
                                )
                            }
                            WidgetMiniIconButton(
                                icon = Icons.Outlined.DeleteOutline,
                                description = "Remove widget",
                                onClick = onRemoveWidget
                            )
                            WidgetMiniIconButton(
                                icon = Icons.Outlined.Close,
                                description = "Done resizing",
                                onClick = onToggleEdit
                            )
                            WidgetMiniIconButton(
                                icon = Icons.Outlined.Add,
                                description = "Taller",
                                onClick = { onResizeBy(0, 1) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetMiniIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    val glass = LocalAliumGlass.current
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(glass.panelHighlight.copy(alpha = 0.85f))
            .border(1.dp, glass.panelEdge, CircleShape)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = glass.textPrimary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun WidgetUnavailableFallback(label: String) {
    val glass = LocalAliumGlass.current
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "$label (Restore permission or re-add widget)",
            style = MaterialTheme.typography.labelSmall,
            color = glass.textSecondary,
            modifier = Modifier.padding(8.dp)
        )
    }
}
