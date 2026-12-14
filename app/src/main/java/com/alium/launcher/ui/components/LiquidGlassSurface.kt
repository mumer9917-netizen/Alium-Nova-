package com.alium.launcher.ui.components

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alium.launcher.ui.theme.LocalAliumGlass
import com.alium.launcher.ui.theme.LocalAliumVisualPolicy

/**
 * Spatial Liquid Glass surface container.
 *
 * Applies a real [Modifier.blur] backdrop layer only on Android 12+ (API 31+) when permitted by
 * [LocalAliumVisualPolicy.allowLiveBlur]. On API 26-30, Battery Saver, or Reduced Effects, it
 * seamlessly renders an intentional translucent gradient panel with specular silver edge highlights.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    blurRadius: Dp = 18.dp,
    enableBackdropBlurLayer: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalAliumGlass.current
    val policy = LocalAliumVisualPolicy.current

    val backgroundBrush = remember(glass) {
        Brush.verticalGradient(
            colors = listOf(
                glass.panelHighlight,
                glass.panelBase
            )
        )
    }

    val rimBrush = remember(glass) {
        Brush.verticalGradient(
            colors = listOf(
                glass.specularTop,
                glass.panelEdge
            )
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .border(BorderStroke(1.dp, rimBrush), shape)
    ) {
        if (enableBackdropBlurLayer && policy.allowLiveBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .blur(radius = blurRadius)
                    .background(backgroundBrush)
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(backgroundBrush)
            )
        }
        content()
    }
}

/**
 * Outlined interactive glass button with subtle press spring animation and minimum 48dp target.
 */
@Composable
fun LiquidGlassOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    borderColor: Color? = null,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val glass = LocalAliumGlass.current
    val policy = LocalAliumVisualPolicy.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !policy.reducedMotion) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glass_button_press_scale"
    )

    val strokeColor = borderColor ?: glass.panelEdge

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.5f
            }
            .clip(shape)
            .background(glass.panelBase)
            .border(BorderStroke(1.dp, strokeColor), shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}
