package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AssistantStatus
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDark
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonNeon
import com.example.ui.theme.VoidBlack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SharinganEyeCanvas(
    status: AssistantStatus,
    amplitude: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 276.dp
) {
    val infinite = rememberInfiniteTransition(label = "sharingan_infinite")

    val slowSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slow_spin"
    )
    val fastSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fast_spin"
    )
    val counterSpin by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "counter_spin"
    )
    val breath by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    val glitchTick by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 170, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glitch_tick"
    )

    val targetAmp = amplitude.coerceIn(0f, 1f)
    val smoothAmp by animateFloatAsState(
        targetValue = targetAmp,
        animationSpec = spring(stiffness = 400f, dampingRatio = 0.72f),
        label = "smooth_amp"
    )

    val mangekyouTarget = when (status) {
        AssistantStatus.THINKING, AssistantStatus.EXECUTING, AssistantStatus.SPEAKING -> 1f
        else -> 0f
    }
    val mangekyouMorph by animateFloatAsState(
        targetValue = mangekyouTarget,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "mangekyou_morph"
    )

    val auraScale by animateFloatAsState(
        targetValue = when (status) {
            AssistantStatus.STANDBY -> 0.85f
            AssistantStatus.LISTENING -> 1.08f + smoothAmp * 0.22f
            AssistantStatus.THINKING -> 1.12f
            AssistantStatus.EXECUTING -> 1.18f
            AssistantStatus.SPEAKING -> 1.02f + smoothAmp * 0.28f
            AssistantStatus.ERROR -> 0.94f
        },
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.68f),
        label = "aura_scale"
    )

    val eyeDescription = stringResource(R.string.cd_sharingan_eye)
    val interaction = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .semantics { contentDescription = eyeDescription }
            .testTag("sharingan_eye_button")
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = false, color = CrimsonNeon),
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = this.size.minDimension / 2f
            val irisR = maxR * 0.50f * (if (status == AssistantStatus.STANDBY) 0.96f + (breath - 1f) * 0.28f else 1f)

            val activeColor = when (status) {
                AssistantStatus.ERROR -> CrimsonDeep
                AssistantStatus.EXECUTING -> CrimsonGlow
                AssistantStatus.LISTENING -> CrimsonBright
                else -> CrimsonNeon
            }

            // 1. Multi-layer crimson aura bloom
            val bloomRadius = maxR * 0.98f * auraScale.coerceAtMost(1.06f)
            val auraAlpha = when (status) {
                AssistantStatus.STANDBY -> 0.34f * breath.coerceAtMost(1.05f)
                AssistantStatus.LISTENING -> 0.56f + smoothAmp * 0.24f
                AssistantStatus.THINKING -> 0.68f
                AssistantStatus.EXECUTING -> 0.78f
                AssistantStatus.SPEAKING -> 0.60f + smoothAmp * 0.28f
                AssistantStatus.ERROR -> 0.45f
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeColor.copy(alpha = auraAlpha.coerceIn(0f, 0.9f)),
                        CrimsonDeep.copy(alpha = (auraAlpha * 0.5f).coerceIn(0f, 0.6f)),
                        Color.Transparent
                    ),
                    center = center,
                    radius = bloomRadius
                ),
                radius = bloomRadius,
                center = center
            )

            // 2. Outer HUD tick ring & dashed arc
            rotate(degrees = if (status == AssistantStatus.THINKING || status == AssistantStatus.EXECUTING) fastSpin * 0.35f else counterSpin, pivot = center) {
                val hudR = maxR * 0.80f
                drawCircle(
                    color = activeColor.copy(alpha = 0.24f),
                    radius = hudR,
                    center = center,
                    style = Stroke(width = 1.4.dp.toPx())
                )
                for (i in 0 until 36) {
                    val deg = i * 10f
                    val rad = deg * (PI / 180.0)
                    val isMajor = i % 3 == 0
                    val inner = hudR - (if (isMajor) 9.dp.toPx() else 4.dp.toPx())
                    val outer = hudR + (if (isMajor) 3.dp.toPx() else 1.dp.toPx())
                    drawLine(
                        color = activeColor.copy(alpha = if (isMajor) 0.55f else 0.20f),
                        start = Offset(
                            center.x + (inner * cos(rad)).toFloat(),
                            center.y + (inner * sin(rad)).toFloat()
                        ),
                        end = Offset(
                            center.x + (outer * cos(rad)).toFloat(),
                            center.y + (outer * sin(rad)).toFloat()
                        ),
                        strokeWidth = if (isMajor) 1.8.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // 3. Live circular audio waveform ring (Listening / Speaking)
            val showWave = status == AssistantStatus.LISTENING ||
                status == AssistantStatus.SPEAKING ||
                smoothAmp > 0.05f
            if (showWave) {
                val barCount = 48
                val baseR = maxR * 0.63f
                val maxBar = maxR * 0.22f
                val energy = when (status) {
                    AssistantStatus.LISTENING -> 0.25f + smoothAmp * 0.95f
                    AssistantStatus.SPEAKING -> 0.35f + smoothAmp * 0.85f
                    else -> smoothAmp * 0.6f
                }
                for (i in 0 until barCount) {
                    val angle = (i.toFloat() / barCount) * 2f * PI.toFloat()
                    val harmonic = (0.45f + 0.55f * kotlin.math.abs(sin(angle * 3f + wavePhase)))
                    val barLen = (maxBar * energy * harmonic).coerceAtLeast(3.dp.toPx())
                    val sx = center.x + baseR * cos(angle)
                    val sy = center.y + baseR * sin(angle)
                    val ex = center.x + (baseR + barLen) * cos(angle)
                    val ey = center.y + (baseR + barLen) * sin(angle)
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(activeColor, CrimsonGlow.copy(alpha = 0.85f)),
                            start = Offset(sx, sy),
                            end = Offset(ex, ey)
                        ),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // 4. Glitch ghost ring during THINKING / EXECUTING
            if (status == AssistantStatus.THINKING || status == AssistantStatus.EXECUTING) {
                val offsetShift = glitchTick * 4.dp.toPx()
                drawCircle(
                    color = CrimsonGlow.copy(alpha = 0.28f),
                    radius = irisR * 1.05f,
                    center = Offset(center.x + offsetShift, center.y - offsetShift * 0.4f),
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            // 5. Deep crimson sclera vignette + Iris
            drawCircle(
                color = VoidBlack,
                radius = irisR * 1.12f,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CrimsonGlow.copy(alpha = 0.96f),
                        activeColor,
                        CrimsonDeep,
                        CrimsonDark
                    ),
                    center = center,
                    radius = irisR
                ),
                radius = irisR,
                center = center
            )

            // Outer black limbal ring
            drawCircle(
                color = VoidBlack,
                radius = irisR,
                center = center,
                style = Stroke(width = irisR * 0.085f)
            )

            // Inner glowing crimson edge inside limbal ring
            drawCircle(
                color = CrimsonGlow.copy(alpha = 0.45f),
                radius = irisR * 0.92f,
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
            )

            // Inner Sharingan track ring
            val tomoeTrackR = irisR * 0.58f
            drawCircle(
                color = VoidBlack.copy(alpha = 0.78f * (1f - mangekyouMorph * 0.55f)),
                radius = tomoeTrackR,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // 6. Spinning blade/tomoe core
            val eyeRotation = when (status) {
                AssistantStatus.THINKING -> fastSpin
                AssistantStatus.EXECUTING -> fastSpin * 1.4f
                AssistantStatus.LISTENING -> slowSpin * 2.2f
                AssistantStatus.SPEAKING -> slowSpin * 2.6f
                else -> slowSpin
            }

            rotate(degrees = eyeRotation, pivot = center) {
                // Classic 3-Tomoe Sharingan (fades down as Mangekyou blooms)
                if (mangekyouMorph < 0.98f) {
                    drawThreeTomoe(
                        center = center,
                        trackR = tomoeTrackR,
                        irisR = irisR,
                        alpha = 1f - mangekyouMorph
                    )
                }

                // Itachi Mangekyou curved triple-blade pinwheel
                if (mangekyouMorph > 0.02f) {
                    drawItachiMangekyou(
                        center = center,
                        irisR = irisR,
                        alpha = mangekyouMorph
                    )
                }
            }

            // 7. Jet-black pupil with tiny glowing red pinpoint reflection
            val pupilR = irisR * (0.20f - mangekyouMorph * 0.04f)
            drawCircle(
                color = VoidBlack,
                radius = pupilR,
                center = center
            )
            if (status == AssistantStatus.THINKING || status == AssistantStatus.EXECUTING || status == AssistantStatus.SPEAKING) {
                drawCircle(
                    color = CrimsonGlow.copy(alpha = 0.85f),
                    radius = pupilR * 0.28f,
                    center = center
                )
            }

            // Subtle specular glint
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = irisR * 0.08f,
                center = Offset(center.x - irisR * 0.34f, center.y - irisR * 0.34f)
            )
        }
    }
}

private fun DrawScope.drawThreeTomoe(
    center: Offset,
    trackR: Float,
    irisR: Float,
    alpha: Float
) {
    val headR = irisR * 0.125f
    val color = VoidBlack.copy(alpha = alpha)
    for (i in 0 until 3) {
        rotate(degrees = i * 120f, pivot = center) {
            val headCenter = Offset(center.x, center.y - trackR)
            drawCircle(color = color, radius = headR, center = headCenter)
            val tailPath = Path().apply {
                moveTo(headCenter.x + headR * 0.15f, headCenter.y - headR * 0.9f)
                quadraticTo(
                    headCenter.x + headR * 2.1f,
                    headCenter.y - headR * 0.2f,
                    headCenter.x + headR * 1.45f,
                    headCenter.y + headR * 1.85f
                )
                quadraticTo(
                    headCenter.x + headR * 0.95f,
                    headCenter.y + headR * 0.4f,
                    headCenter.x - headR * 0.3f,
                    headCenter.y + headR * 0.4f
                )
                close()
            }
            drawPath(path = tailPath, color = color)
        }
    }
}

private fun DrawScope.drawItachiMangekyou(
    center: Offset,
    irisR: Float,
    alpha: Float
) {
    val color = VoidBlack.copy(alpha = alpha)
    for (i in 0 until 3) {
        rotate(degrees = i * 120f, pivot = center) {
            val blade = Path().apply {
                moveTo(center.x, center.y - irisR * 0.12f)
                cubicTo(
                    center.x + irisR * 0.56f, center.y - irisR * 0.22f,
                    center.x + irisR * 0.92f, center.y - irisR * 0.62f,
                    center.x + irisR * 0.14f, center.y - irisR * 0.92f
                )
                cubicTo(
                    center.x + irisR * 0.42f, center.y - irisR * 0.54f,
                    center.x + irisR * 0.16f, center.y - irisR * 0.32f,
                    center.x - irisR * 0.10f, center.y - irisR * 0.18f
                )
                close()
            }
            drawPath(path = blade, color = color)
        }
    }
    drawCircle(
        color = color,
        radius = irisR * 0.24f,
        center = center
    )
}
