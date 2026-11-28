package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoolSteelText
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MetallicBorder
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.SunburstGold
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MiningSpeedometer(
    currentHashrateGhs: Long,
    isMiningActive: Boolean,
    isBoostActive: Boolean,
    totalDisplaySatoshis: Long,
    sessionAccruedSatoshis: Long,
    modifier: Modifier = Modifier
) {
    val maxGaugeGhs = 500f
    val targetFraction = if (isMiningActive) {
        (currentHashrateGhs.toFloat() / maxGaugeGhs).coerceIn(0.08f, 1f)
    } else {
        (currentHashrateGhs.toFloat() / maxGaugeGhs).coerceIn(0.05f, 0.35f) * 0.45f
    }

    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "hashrateFraction"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "miningPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerPhase"
    )

    val startAngle = 145f
    val maxSweep = 250f
    val numberFmt = NumberFormat.getNumberInstance(Locale.US)

    Box(
        modifier = modifier.size(268.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasSize = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val strokeWidth = canvasSize * 0.068f
            val arcRadius = (canvasSize / 2f) - strokeWidth * 1.4f
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

            // Ambient radial glow behind gauge when active
            if (isMiningActive) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            (if (isBoostActive) NeonAmber else MoltenGold).copy(alpha = 0.18f * pulseAlpha),
                            Color.Transparent
                        ),
                        center = center,
                        radius = canvasSize * 0.52f
                    ),
                    radius = canvasSize * 0.52f,
                    center = center
                )
            }

            // Outer precision tick ring
            val tickCount = 36
            val tickOuter = arcRadius + strokeWidth * 0.92f
            val tickInner = arcRadius + strokeWidth * 0.62f
            val activeTicks = (tickCount * animatedFraction).toInt()
            for (i in 0..tickCount) {
                val deg = startAngle + (maxSweep / tickCount) * i
                val rad = deg * (PI / 180.0)
                val p1 = Offset(
                    x = center.x + (tickInner * cos(rad)).toFloat(),
                    y = center.y + (tickInner * sin(rad)).toFloat()
                )
                val p2 = Offset(
                    x = center.x + (tickOuter * cos(rad)).toFloat(),
                    y = center.y + (tickOuter * sin(rad)).toFloat()
                )
                val isMajor = i % 6 == 0
                val tickColor = when {
                    isMiningActive && i <= activeTicks -> MoltenGold.copy(alpha = if (isMajor) 0.95f else 0.55f)
                    isMajor -> MetallicBorder.copy(alpha = 0.9f)
                    else -> MetallicBorder.copy(alpha = 0.4f)
                }
                drawLine(
                    color = tickColor,
                    start = p1,
                    end = p2,
                    strokeWidth = if (isMajor) 3.5f else 1.8f,
                    cap = StrokeCap.Round
                )
            }

            // Background metallic arc track
            drawArc(
                color = MetallicBorder.copy(alpha = 0.45f),
                startAngle = startAngle,
                sweepAngle = maxSweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Active neon gold-to-amber energy arc
            val activeSweep = maxSweep * animatedFraction
            if (activeSweep > 0.5f) {
                // Soft outer halo stroke
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            SunburstGold.copy(alpha = if (isMiningActive) 0.35f * pulseAlpha else 0.12f),
                            NeonAmber.copy(alpha = if (isMiningActive) 0.35f * pulseAlpha else 0.12f)
                        )
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 1.65f, cap = StrokeCap.Round)
                )

                // Crisp foreground metallic gold/orange arc
                drawArc(
                    brush = Brush.linearGradient(
                        colors = if (isBoostActive) {
                            listOf(SunburstGold, MoltenGold, NeonAmber)
                        } else {
                            listOf(MoltenGold, NeonAmber)
                        }
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Tip indicator glowing orb
                val tipAngleRad = (startAngle + activeSweep) * (PI / 180.0)
                val tipOffset = Offset(
                    x = center.x + (arcRadius * cos(tipAngleRad)).toFloat(),
                    y = center.y + (arcRadius * sin(tipAngleRad)).toFloat()
                )
                drawCircle(
                    color = SunburstGold.copy(alpha = if (isMiningActive) pulseAlpha else 0.5f),
                    radius = strokeWidth * 0.72f,
                    center = tipOffset
                )
                drawCircle(
                    color = Color.White,
                    radius = strokeWidth * 0.34f,
                    center = tipOffset
                )

                // Travelling hash pulse dot along the active arc when mining
                if (isMiningActive) {
                    val pulseDeg = startAngle + activeSweep * shimmerPhase
                    val pulseRad = pulseDeg * (PI / 180.0)
                    val pulsePos = Offset(
                        x = center.x + (arcRadius * cos(pulseRad)).toFloat(),
                        y = center.y + (arcRadius * sin(pulseRad)).toFloat()
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f),
                        radius = strokeWidth * 0.25f,
                        center = pulsePos
                    )
                }
            }
        }

        // Center telemetry readout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 12.dp)
        ) {
            Text(
                text = if (isMiningActive) "ACTIVE HASHRATE" else "READY HASHRATE",
                style = MaterialTheme.typography.labelSmall,
                color = if (isMiningActive) MoltenGold else CoolSteelText
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = numberFmt.format(currentHashrateGhs),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 44.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = " GH/s",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = MoltenGold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            if (isBoostActive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(
                            color = NeonAmber.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = "Turbo boost active",
                        tint = SunburstGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "+100 GH/s TURBO",
                        style = MaterialTheme.typography.labelSmall,
                        color = SunburstGold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live ticking Satoshi balance counter
            Text(
                text = "${numberFmt.format(totalDisplaySatoshis)} SATS",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = if (isMiningActive) EmeraldLive else MaterialTheme.colorScheme.onSurface
            )

            if (isMiningActive && sessionAccruedSatoshis > 0L) {
                Text(
                    text = "+${numberFmt.format(sessionAccruedSatoshis)} mining live",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldLive.copy(alpha = 0.85f)
                )
            }
        }
    }
}
