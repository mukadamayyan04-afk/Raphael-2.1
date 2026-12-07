package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.HologramState
import com.example.data.model.RaphaelMood
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.EnergyOrange
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class OrbitParticle(
    val theta0: Float,
    val phi0: Float,
    val radiusFactor: Float,
    val speed: Float,
    val size: Float,
    val isAmber: Boolean,
)

private data class Vec3(val x: Float, val y: Float, val z: Float)

@Composable
fun RaphaelHologram(
    state: HologramState,
    voiceAmplitude: Float = 0f,
    highDetail: Boolean = true,
    showParticles: Boolean = true,
    size: Dp = 220.dp,
    mood: RaphaelMood = RaphaelMood.NEUTRAL,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "raphael_hologram")

    val basePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "base_phase",
    )

    val fastPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "fast_phase",
    )

    val pulseWave by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_wave",
    )

    val smoothedAmp by animateFloatAsState(
        targetValue = voiceAmplitude.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 400f),
        label = "voice_amp",
    )

    val particleCount = if (highDetail) 44 else 20
    val particles = remember(particleCount) {
        List(particleCount) { idx ->
            val f = idx.toFloat() / particleCount
            OrbitParticle(
                theta0 = f * (2f * PI.toFloat()),
                phi0 = ((idx * 137.5f) % 180f) * (PI.toFloat() / 180f) - (PI.toFloat() / 2f),
                radiusFactor = 0.68f + ((idx % 7) * 0.055f),
                speed = 0.6f + (idx % 5) * 0.25f,
                size = 1.6f + (idx % 3) * 0.9f,
                isAmber = idx % 3 == 0,
            )
        }
    }

    val coreColor = when {
        state == HologramState.ERROR -> ErrorRed
        state == HologramState.EXECUTING -> AmberAccent
        mood == RaphaelMood.CONCERNED -> EnergyOrange
        mood == RaphaelMood.CALM || mood == RaphaelMood.EMPATHETIC -> Color(0xFFFFCA62)
        else -> PrimaryGold
    }
    val secondaryColor = when {
        state == HologramState.ERROR -> EnergyOrange
        state == HologramState.SPEAKING -> Color(0xFFFFDDAF)
        mood == RaphaelMood.EXCITED || mood == RaphaelMood.CREATIVE -> Color(0xFFFFCC4D)
        else -> AmberAccent
    }
    val baseSpeed = when (state) {
        HologramState.IDLE -> 1.0f
        HologramState.LISTENING -> 1.4f + smoothedAmp * 1.2f
        HologramState.THINKING -> 2.4f
        HologramState.SPEAKING -> 1.8f + smoothedAmp * 0.9f
        HologramState.EXECUTING -> 3.0f
        HologramState.ERROR -> 0.8f
    }
    val speedMultiplier = (baseSpeed * mood.speedFactor).coerceIn(0.65f, 3.6f)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val r = minOf(this.size.width, this.size.height) * 0.38f

            val moodPulse = mood.pulseIntensity
            val dynamicBoost = when (state) {
                HologramState.LISTENING -> 1f + smoothedAmp * 0.22f
                HologramState.SPEAKING -> 1f + (0.08f + smoothedAmp * 0.18f) * (0.5f + 0.5f * sin(fastPhase * 3f))
                HologramState.THINKING -> 1f + 0.08f * pulseWave * moodPulse
                HologramState.EXECUTING -> 1f + 0.12f * sin(fastPhase * 2f)
                HologramState.ERROR -> 1f + 0.06f * sin(fastPhase * 4f)
                HologramState.IDLE -> 1f + 0.03f * pulseWave * moodPulse
            }

            // 1. Volumetric outer atmospheric halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.28f),
                        secondaryColor.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = r * 1.65f * dynamicBoost,
                ),
                radius = r * 1.65f * dynamicBoost,
                center = Offset(cx, cy),
            )

            // 2. Geodesic 3D Wireframe Sphere (latitude + longitude circuits)
            val rotY = basePhase * speedMultiplier
            val rotX = 0.42f + 0.18f * sin(basePhase)
            val latSteps = if (highDetail) 6 else 4
            val lonSteps = if (highDetail) 8 else 5
            val segs = if (highDetail) 36 else 22

            // Latitude rings
            for (i in 1 until latSteps) {
                val lat = -PI / 2.0 + (i.toDouble() / latSteps) * PI
                val ringR = (r * 0.72f * dynamicBoost) * cos(lat).toFloat()
                val yOff = (r * 0.72f * dynamicBoost) * sin(lat).toFloat()
                drawProjectedCircle(
                    cx = cx,
                    cy = cy,
                    radius = r * 0.72f * dynamicBoost,
                    segments = segs,
                    pointAt = { t ->
                        val x = ringR * cos(t)
                        val z = ringR * sin(t)
                        rotate3D(Vec3(x, yOff, z), rotX, rotY, 0.12f)
                    },
                    color = coreColor,
                    strokeWidth = 1.0f,
                    baseAlpha = 0.28f,
                )
            }

            // Longitude meridians
            for (j in 0 until lonSteps) {
                val lon = (j.toFloat() / lonSteps) * PI.toFloat()
                drawProjectedCircle(
                    cx = cx,
                    cy = cy,
                    radius = r * 0.72f * dynamicBoost,
                    segments = segs,
                    pointAt = { t ->
                        val sphereR = r * 0.72f * dynamicBoost
                        val x = sphereR * cos(t) * cos(lon)
                        val y = sphereR * sin(t)
                        val z = sphereR * cos(t) * sin(lon)
                        rotate3D(Vec3(x, y, z), rotX, rotY, 0.12f)
                    },
                    color = secondaryColor,
                    strokeWidth = 1.0f,
                    baseAlpha = 0.24f,
                )
            }

            // 3. Multiple independent tilted 3D orbital rings + circuitry nodes
            val ringConfigs = listOf(
                Triple(1.00f, 0.55f, basePhase * 1.3f * speedMultiplier),
                Triple(1.12f, -0.68f, -fastPhase * 0.9f * speedMultiplier),
                Triple(0.90f, 1.15f, fastPhase * 1.15f * speedMultiplier),
            )
            ringConfigs.forEachIndexed { idx, (rScale, tiltX, spinZ) ->
                val ringRadius = r * rScale * dynamicBoost
                val ringColor = if (idx % 2 == 0) coreColor else secondaryColor
                val ringAlpha = if (state == HologramState.EXECUTING || state == HologramState.THINKING) 0.78f else 0.55f
                drawProjectedCircle(
                    cx = cx,
                    cy = cy,
                    radius = ringRadius,
                    segments = if (highDetail) 54 else 30,
                    pointAt = { t ->
                        val p = Vec3(ringRadius * cos(t), ringRadius * sin(t), 0f)
                        rotate3D(p, tiltX + idx * 0.35f, spinZ * 0.6f, spinZ)
                    },
                    color = ringColor,
                    strokeWidth = if (idx == 0) 2.2f else 1.5f,
                    baseAlpha = ringAlpha,
                )

                // Energy node orbiting along ring
                val nodeAngle = spinZ * 1.7f + idx * 2.1f
                val node3D = rotate3D(
                    Vec3(ringRadius * cos(nodeAngle), ringRadius * sin(nodeAngle), 0f),
                    tiltX + idx * 0.35f,
                    spinZ * 0.6f,
                    spinZ,
                )
                val nodeProj = project3D(node3D, cx, cy, r * 3.4f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.9f),
                    radius = 3.2f,
                    center = nodeProj.first,
                )
                drawCircle(
                    color = ringColor.copy(alpha = 0.55f),
                    radius = 7.5f,
                    center = nodeProj.first,
                )
            }

            // 4. Intricate geometric circuitry hex/octahedron frame in executing/thinking/active states
            if (highDetail || state == HologramState.EXECUTING || state == HologramState.THINKING) {
                val polySides = 6
                val polyR = r * 1.24f
                val path = Path()
                for (k in 0..polySides) {
                    val angle = (k.toFloat() / polySides) * (2f * PI.toFloat()) + basePhase * 0.4f
                    val p3 = rotate3D(
                        Vec3(polyR * cos(angle), polyR * sin(angle), 0f),
                        0.32f,
                        -basePhase * 0.5f,
                        0f,
                    )
                    val (pt, _) = project3D(p3, cx, cy, r * 3.6f)
                    if (k == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = path,
                    color = coreColor.copy(alpha = 0.25f),
                    style = Stroke(width = 1.2f, cap = StrokeCap.Round),
                )
            }

            // 5. Golden & Amber 3D Orbiting Particles with Motion Trails
            if (showParticles) {
                particles.forEach { p ->
                    val theta = p.theta0 + fastPhase * p.speed * speedMultiplier * 0.5f
                    val pr = r * p.radiusFactor * dynamicBoost
                    val pos3 = rotate3D(
                        Vec3(
                            pr * cos(p.phi0) * cos(theta),
                            pr * sin(p.phi0),
                            pr * cos(p.phi0) * sin(theta),
                        ),
                        rotX * 0.5f,
                        rotY * 0.7f,
                        0.2f,
                    )
                    val prevTheta = theta - 0.18f * speedMultiplier
                    val prev3 = rotate3D(
                        Vec3(
                            pr * cos(p.phi0) * cos(prevTheta),
                            pr * sin(p.phi0),
                            pr * cos(p.phi0) * sin(prevTheta),
                        ),
                        rotX * 0.5f,
                        rotY * 0.7f,
                        0.2f,
                    )
                    val (pt, depth) = project3D(pos3, cx, cy, r * 3.4f)
                    val (prevPt, _) = project3D(prev3, cx, cy, r * 3.4f)
                    val pColor = if (state == HologramState.ERROR) ErrorRed else if (p.isAmber) secondaryColor else coreColor
                    val alpha = (0.25f + depth * 0.65f).coerceIn(0.15f, 0.95f)
                    drawLine(
                        color = pColor.copy(alpha = alpha * 0.45f),
                        start = prevPt,
                        end = pt,
                        strokeWidth = p.size * 0.8f,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = pColor.copy(alpha = alpha),
                        radius = p.size * (0.7f + depth * 0.5f),
                        center = pt,
                    )
                }
            }

            // 6. Central Luminous Nucleus & Volumetric Energy Core
            val nucleusRadius = r * (0.28f + 0.06f * pulseWave + smoothedAmp * 0.12f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.95f),
                        coreColor.copy(alpha = 0.85f),
                        secondaryColor.copy(alpha = 0.35f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = nucleusRadius * 2.2f,
                ),
                radius = nucleusRadius * 2.2f,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.92f),
                radius = nucleusRadius * 0.42f,
                center = Offset(cx, cy),
            )
        }
    }
}

private fun rotate3D(v: Vec3, ax: Float, ay: Float, az: Float): Vec3 {
    val cosX = cos(ax)
    val sinX = sin(ax)
    val y1 = v.y * cosX - v.z * sinX
    val z1 = v.y * sinX + v.z * cosX

    val cosY = cos(ay)
    val sinY = sin(ay)
    val x2 = v.x * cosY + z1 * sinY
    val z2 = -v.x * sinY + z1 * cosY

    val cosZ = cos(az)
    val sinZ = sin(az)
    val x3 = x2 * cosZ - y1 * sinZ
    val y3 = x2 * sinZ + y1 * cosZ

    return Vec3(x3, y3, z2)
}

private fun project3D(v: Vec3, cx: Float, cy: Float, focal: Float): Pair<Offset, Float> {
    val perspective = focal / (focal - v.z).coerceAtLeast(10f)
    val px = cx + v.x * perspective
    val py = cy + v.y * perspective
    val depthNorm = ((perspective - 0.7f) / 0.6f).coerceIn(0f, 1f)
    return Offset(px, py) to depthNorm
}

private fun DrawScope.drawProjectedCircle(
    cx: Float,
    cy: Float,
    radius: Float,
    segments: Int,
    pointAt: (Float) -> Vec3,
    color: Color,
    strokeWidth: Float,
    baseAlpha: Float,
) {
    val focal = radius * 3.4f
    var prevPt: Offset? = null
    for (i in 0..segments) {
        val t = (i.toFloat() / segments) * (2f * PI.toFloat())
        val p3 = pointAt(t)
        val (pt, depth) = project3D(p3, cx, cy, focal)
        prevPt?.let { start ->
            drawLine(
                color = color.copy(alpha = (baseAlpha * (0.45f + 0.55f * depth)).coerceIn(0.08f, 0.95f)),
                start = start,
                end = pt,
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
        prevPt = pt
    }
}
