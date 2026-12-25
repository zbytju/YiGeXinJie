package com.yigexinjie.app.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.yigexinjie.app.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Unified nonlinear physics & editorial motion language for 「一个心结」.
 * Emphasizes critically-damped organic springs and asymmetric deceleration curves
 * (fast responsive launch, long silk-like settle; shorter crisp exits).
 */
object XinJieMotion {
    // Nonlinear cubic Bézier curves
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val EditorialSilk = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
    val OrganicBreath = CubicBezierEasing(0.37f, 0.0f, 0.63f, 1.0f)

    // Physical spring specs (retargetable mid-flight, zero cartoony oscillation)
    fun <T> spatialSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.88f,
        stiffness = 340f
    )

    fun <T> settleSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.92f,
        stiffness = 220f
    )

    fun <T> pressSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.78f,
        stiffness = 540f
    )

    fun <T> silkTween(durationMs: Int = 420): TweenSpec<T> = tween(
        durationMillis = durationMs,
        easing = EditorialSilk
    )

    fun <T> enterTween(durationMs: Int = 380): TweenSpec<T> = tween(
        durationMillis = durationMs,
        easing = EmphasizedDecelerate
    )

    fun <T> exitTween(durationMs: Int = 200): TweenSpec<T> = tween(
        durationMillis = durationMs,
        easing = EmphasizedAccelerate
    )

    /**
     * Nonlinear push/pop transition for navigating into Detail / Editor screens.
     */
    fun screenForwardTransition(): ContentTransform =
        (slideInHorizontally(tween(420, easing = EmphasizedDecelerate)) { it / 6 } +
            fadeIn(tween(340, easing = EmphasizedDecelerate)) +
            scaleIn(tween(420, easing = EmphasizedDecelerate), initialScale = 0.975f))
            .togetherWith(
                slideOutHorizontally(tween(240, easing = EmphasizedAccelerate)) { -it / 12 } +
                    fadeOut(tween(180, easing = FastOutLinearInEasing)) +
                    scaleOut(tween(240, easing = EmphasizedAccelerate), targetScale = 0.985f)
            )

    fun screenBackwardTransition(): ContentTransform =
        (slideInHorizontally(tween(380, easing = EmphasizedDecelerate)) { -it / 10 } +
            fadeIn(tween(300, easing = EmphasizedDecelerate)) +
            scaleIn(tween(380, easing = EmphasizedDecelerate), initialScale = 0.98f))
            .togetherWith(
                slideOutHorizontally(tween(220, easing = EmphasizedAccelerate)) { it / 6 } +
                    fadeOut(tween(170, easing = FastOutLinearInEasing)) +
                    scaleOut(tween(220, easing = EmphasizedAccelerate), targetScale = 0.97f)
            )

    /**
     * Gentle directional tab cross-glide.
     */
    fun tabTransition(forward: Boolean): ContentTransform {
        val sign = if (forward) 1 else -1
        return (slideInHorizontally(tween(340, easing = EditorialSilk)) { sign * (it / 18) } +
            fadeIn(tween(280, easing = EditorialSilk)))
            .togetherWith(
                slideOutHorizontally(tween(190, easing = EmphasizedAccelerate)) { -sign * (it / 24) } +
                    fadeOut(tween(160, easing = FastOutLinearInEasing))
            )
    }

    /**
     * Developing-film crossfade + gentle settle zoom for photo swaps.
     */
    fun photoDevelopTransition(): ContentTransform =
        (fadeIn(tween(480, easing = EditorialSilk)) +
            scaleIn(tween(560, easing = EditorialSilk), initialScale = 1.045f))
            .togetherWith(
                fadeOut(tween(240, easing = EmphasizedAccelerate)) +
                    scaleOut(tween(240, easing = EmphasizedAccelerate), targetScale = 0.98f)
            )
}

/**
 * Tactile spring press scale + subtle click handler so cards and buttons feel physically alive.
 */
fun Modifier.springClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = XinJieMotion.pressSpring(),
        label = "springPressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Subtle staggered vertical glide-in for calm, high-craft first-render choreography.
 */
@Composable
fun StaggeredReveal(
    index: Int,
    modifier: Modifier = Modifier,
    delayStepMs: Int = 55,
    offsetDp: Float = 16f,
    content: @Composable () -> Unit
) {
    val alphaAnim = remember { Animatable(0f) }
    val offsetAnim = remember { Animatable(offsetDp) }

    LaunchedEffect(Unit) {
        if (index > 0) delay((index.coerceAtMost(8) * delayStepMs).toLong())
        launch { alphaAnim.animateTo(1f, tween(380, easing = XinJieMotion.EditorialSilk)) }
        launch { offsetAnim.animateTo(0f, tween(460, easing = XinJieMotion.EmphasizedDecelerate)) }
    }

    Box(
        modifier = modifier.graphicsLayer {
            alpha = alphaAnim.value
            translationY = offsetAnim.value * density
        }
    ) {
        content()
    }
}

/**
 * Physics-driven sliding pill selector (Apple/editorial segmented control) with
 * critically-damped spring travel between options.
 */
@Composable
fun <T> SlidingPillSelector(
    options: List<T>,
    selectedOption: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 34.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    pillColor: Color = MaterialTheme.colorScheme.surface,
    selectedTextColor: Color = MaterialTheme.colorScheme.primary,
    unselectedTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val selectedIndex = options.indexOf(selectedOption).coerceAtLeast(0)
    Surface(
        modifier = modifier.height(height),
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp)
        ) {
            val count = options.size.coerceAtLeast(1)
            val segmentWidth = maxWidth / count
            val indicatorOffset by animateDpAsState(
                targetValue = segmentWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "pillOffset"
            )

            // Sliding physical pill
            Surface(
                modifier = Modifier
                    .offset { IntOffset(indicatorOffset.roundToPx(), 0) }
                    .width(segmentWidth)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(50),
                color = pillColor,
                shadowElevation = 1.5.dp
            ) {}

            Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                options.forEach { option ->
                    val isSelected = option == selectedOption
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) selectedTextColor else unselectedTextColor,
                        animationSpec = tween(220, easing = XinJieMotion.EditorialSilk),
                        label = "pillTextColor"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelect(option) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = labelOf(option),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Smooth nonlinear rolling score text that glides gracefully when switching spans,
 * applying daily AI fade, or releasing a knot to 0.
 */
@Composable
fun AnimatedScoreText(
    targetScore: Double,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    withPlusSign: Boolean = true,
    durationMs: Int = 620
) {
    val animatedFloat by animateFloatAsState(
        targetValue = targetScore.toFloat(),
        animationSpec = tween(durationMillis = durationMs, easing = XinJieMotion.EditorialSilk),
        label = "rollingScore"
    )
    val animatedColor by animateColorAsState(
        targetValue = color,
        animationSpec = tween(durationMillis = 360, easing = XinJieMotion.EditorialSilk),
        label = "rollingScoreColor"
    )
    // Display exact target once settled so large arbitrary numbers (> Float precision) stay exact
    val displayDouble = if (kotlin.math.abs(animatedFloat - targetScore.toFloat()) < 0.01f) {
        targetScore
    } else {
        animatedFloat.toDouble()
    }
    Text(
        text = Formatters.formatScore(displayDouble, withPlusSign = withPlusSign),
        style = style,
        color = animatedColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}
