package com.lu4p.fokuslauncher.ui.util

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/** Shared motion tokens for fast, crisp, modern launcher transitions. */
object FokusMotion {
    val EmphasizedEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val LawnchairDecelerate: Easing = CubicBezierEasing(0.05f, 0.85f, 0.1f, 1f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    const val SETTINGS_SLIDE_DURATION_MS = 150
    const val DRAWER_ENTER_DURATION_MS = 155
    const val DRAWER_EXIT_DURATION_MS = 120
    const val OVERLAY_ENTER_DURATION_MS = 125
    const val OVERLAY_EXIT_DURATION_MS = 95

    fun <T> snappySpring() =
            spring<T>(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
            )

    fun <T> quickSpring() =
            spring<T>(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessHigh,
            )

    fun <T> emphasizedTween(durationMillis: Int = SETTINGS_SLIDE_DURATION_MS) =
            tween<T>(durationMillis = durationMillis, easing = EmphasizedEasing)
}

/**
 * Tactile press-scale modifier (`1f -> pressedScale`) with system click sound and optional
 * indication, automatically disabled when system animations are turned off.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.pressScaleCombinedClickable(
        enabled: Boolean = true,
        pressedScale: Float = 0.96f,
        showRipple: Boolean = false,
        onLongClick: (() -> Unit)? = null,
        onClick: () -> Unit,
): Modifier = composed {
    val animationsEnabled = LocalSystemAnimationsEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val play = LocalSystemClickSound.current
    val scale by
            animateFloatAsState(
                    targetValue = if (isPressed && enabled) pressedScale else 1f,
                    animationSpec = if (animationsEnabled) FokusMotion.quickSpring() else snap(),
                    label = "pressScale",
            )
    this.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .combinedClickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = if (showRipple) LocalIndication.current else null,
                    onClick = {
                        play()
                        onClick()
                    },
                    onLongClick = onLongClick,
            )
}
