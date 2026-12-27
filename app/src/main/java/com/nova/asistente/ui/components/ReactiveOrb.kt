package com.nova.asistente.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nova.asistente.data.OrbPhase
import com.nova.asistente.ui.theme.ArcCyan
import com.nova.asistente.ui.theme.ArcIndigo
import com.nova.asistente.ui.theme.ReactorGold
import com.nova.asistente.ui.theme.ReactorGoldBright
import com.nova.asistente.ui.theme.SignalMint
import com.nova.asistente.ui.theme.SignalRose
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class ShellPoint(
    val x: Float,
    val y: Float,
    val z: Float,
    val shell: Int // 0 = gold (58, 1.0R), 1 = cyan (40, 0.78R), 2 = white (24, 0.52R)
)

private data class ProjectedNode(
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
    val shell: Int
)

private fun buildFibonacciShell(count: Int, radius: Float, shell: Int): List<ShellPoint> {
    val golden = PI * (3.0 - sqrt(5.0))
    return List(count) { i ->
        val y = 1.0 - (i.toDouble() / (count - 1).coerceAtLeast(1)) * 2.0
        val rAtY = sqrt((1.0 - y * y).coerceAtLeast(0.0))
        val theta = golden * i
        ShellPoint(
            x = (cos(theta) * rAtY * radius).toFloat(),
            y = (y * radius).toFloat(),
            z = (sin(theta) * rAtY * radius).toFloat(),
            shell = shell
        )
    }
}

/**
 * Orbe 3D fiel a Vexia 3.1.0:
 * - 3 capas Fibonacci esféricas (58 doradas 1.0R, 40 cian 0.78R, 24 blancas 0.52R)
 * - Proyección 3D con enlaces sinápticos entre nodos cercanos
 * - 12 bobinas de reactor radiales, 3 cáusticas rotatorias, núcleo volumétrico
 * - 3 cometas orbitales con estela, anillos segmentados oro/cian y 72 ticks de brújula
 * - Arrastrar para girar con inercia + tocar para lanzar onda expansiva
 */
@Composable
fun ReactiveOrb(
    phase: OrbPhase,
    rmsLevel: Float,
    size: Dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isMini = size <= 96.dp

    val primaryColor by animateColorAsState(
        targetValue = when (phase) {
            OrbPhase.IDLE -> ArcCyan
            OrbPhase.LISTENING -> SignalMint
            OrbPhase.THINKING -> ArcIndigo
            OrbPhase.SPEAKING -> SignalRose
            OrbPhase.ACTION -> ReactorGold
        },
        animationSpec = tween(420),
        label = "orb_primary"
    )
    val secondaryColor by animateColorAsState(
        targetValue = when (phase) {
            OrbPhase.IDLE -> ReactorGold
            OrbPhase.LISTENING -> ArcCyan
            OrbPhase.THINKING -> ArcCyan
            OrbPhase.SPEAKING -> ReactorGoldBright
            OrbPhase.ACTION -> ArcCyan
        },
        animationSpec = tween(420),
        label = "orb_secondary"
    )

    // Puntos 3D cacheados
    val shellPoints = remember(isMini) {
        if (isMini) {
            buildFibonacciShell(18, 1.0f, 0) + buildFibonacciShell(12, 0.72f, 1)
        } else {
            buildFibonacciShell(58, 1.0f, 0) +
                buildFibonacciShell(40, 0.78f, 1) +
                buildFibonacciShell(24, 0.52f, 2)
        }
    }

    // Estado de simulación (frame loop 60fps fluido)
    var time by remember { mutableFloatStateOf(0f) }
    var rotY by remember { mutableFloatStateOf(0.4f) }
    var rotX by remember { mutableFloatStateOf(0.28f) }
    var velY by remember { mutableFloatStateOf(0f) }
    var velX by remember { mutableFloatStateOf(0f) }
    val ripples = remember { mutableStateListOf<Float>() }

    LaunchedEffect(phase) {
        while (true) {
            val start = withFrameNanos { it }
            var prev = start
            while (true) {
                val now = withFrameNanos { it }
                val dt = ((now - prev) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                prev = now
                time += dt

                val speedMul = when (phase) {
                    OrbPhase.THINKING -> 2.15f
                    OrbPhase.SPEAKING -> 1.45f
                    OrbPhase.LISTENING -> 1.3f
                    else -> 0.58f
                }
                rotY += (0.28f * speedMul + velY) * dt
                rotX = (rotX + velX * dt).coerceIn(-0.9f, 0.9f)
                velY *= 0.94f
                velX *= 0.92f
                if (kotlin.math.abs(velY) < 0.002f) velY = 0f
                if (kotlin.math.abs(velX) < 0.002f) velX = 0f

                var i = ripples.lastIndex
                while (i >= 0) {
                    ripples[i] += dt * 1.45f
                    if (ripples[i] > 1.25f) ripples.removeAt(i)
                    i--
                }
            }
        }
    }

    var lastTapMs by remember { mutableLongStateOf(0L) }
    var lastDragEndMs by remember { mutableLongStateOf(0L) }

    val interactionMod = if (onClick != null) {
        modifier
            .size(size)
            .testTag("orb_button")
            .semantics {
                contentDescription = "Núcleo interactivo de Vexia"
                role = Role.Button
            }
            .pointerInput(isMini) {
                detectTapGestures(
                    onTap = {
                        val now = System.currentTimeMillis()
                        if (now - lastTapMs < 550L || now - lastDragEndMs < 400L) return@detectTapGestures
                        lastTapMs = now
                        if (ripples.size < 4) ripples.add(0f)
                        onClick()
                    }
                )
            }
            .let { m ->
                if (!isMini) {
                    m.pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = { lastDragEndMs = System.currentTimeMillis() },
                            onDragCancel = { lastDragEndMs = System.currentTimeMillis() }
                        ) { change, dragAmount ->
                            lastDragEndMs = System.currentTimeMillis()
                            change.consume()
                            velY += dragAmount.x * 0.032f
                            velX += dragAmount.y * 0.022f
                            rotY += dragAmount.x * 0.006f
                            rotX = (rotX + dragAmount.y * 0.005f).coerceIn(-0.9f, 0.9f)
                        }
                    }
                } else m
            }
    } else {
        modifier.size(size)
    }

    Box(modifier = interactionMod, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val baseR = this.size.minDimension * 0.43f
            val breath = 1f + sin(time * (if (phase == OrbPhase.LISTENING || phase == OrbPhase.SPEAKING) 4.2f else 1.8f)) * 0.038f
            val rmsBoost = 1f + rmsLevel.coerceIn(0f, 1f) * 0.16f
            val sphereR = baseR * 0.72f * breath * rmsBoost

            // 1. Halo atmosférico profundo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.24f),
                        secondaryColor.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = baseR * 1.24f
                ),
                radius = baseR * 1.24f,
                center = Offset(cx, cy)
            )

            // 2. Dial telemétrico discontinuo exterior + 72 ticks de brújula
            val outerR = baseR * 0.98f
            val deg = (time * 18f) % 360f
            val degRev = (-time * 13f) % 360f
            if (!isMini) {
                // Anillo de telemetría discontinuo (estilo Jarvis sutil)
                val dialR = baseR * 1.045f
                val dialTL = Offset(cx - dialR, cy - dialR)
                val dialSize = Size(dialR * 2, dialR * 2)
                for (s in 0 until 8) {
                    val startA = degRev * 0.55f + s * 45f
                    drawArc(
                        color = if (s % 2 == 0) primaryColor.copy(alpha = 0.28f) else secondaryColor.copy(alpha = 0.20f),
                        startAngle = startA,
                        sweepAngle = if (s % 2 == 0) 24f else 12f,
                        useCenter = false,
                        topLeft = dialTL,
                        size = dialSize,
                        style = Stroke(width = 1.6f, cap = StrokeCap.Round)
                    )
                }

                // Ecualizador radial reactivo al audio real (escucha y voz neuronal)
                val barCount = 36
                val activeAudio = phase == OrbPhase.LISTENING || phase == OrbPhase.SPEAKING
                val eqBaseR = baseR * 1.00f
                for (i in 0 until barCount) {
                    val a = (i * (360f / barCount) + time * 10f) * PI / 180.0
                    val wave = 0.5f + 0.5f * sin(time * (if (activeAudio) 9.5f else 2.4f) + i * 0.65f)
                    val energy = if (activeAudio) (0.28f + rmsLevel * 1.45f) * wave else 0.14f * wave
                    val barLen = (baseR * 0.025f) + (baseR * 0.125f) * energy.coerceIn(0f, 1.15f)
                    val col = when {
                        phase == OrbPhase.SPEAKING -> if (i % 3 == 0) ReactorGoldBright else primaryColor
                        phase == OrbPhase.LISTENING -> if (i % 3 == 0) SignalMint else ArcCyan
                        else -> primaryColor
                    }
                    drawLine(
                        color = col.copy(alpha = if (activeAudio) 0.72f else 0.22f),
                        start = Offset(cx + cos(a).toFloat() * eqBaseR, cy + sin(a).toFloat() * eqBaseR),
                        end = Offset(cx + cos(a).toFloat() * (eqBaseR + barLen), cy + sin(a).toFloat() * (eqBaseR + barLen)),
                        strokeWidth = if (activeAudio) 2.6f else 1.4f,
                        cap = StrokeCap.Round
                    )
                }

                for (i in 0 until 72) {
                    val ang = (i * 5f + time * 3.5f) * PI / 180.0
                    val major = i % 6 == 0
                    val len = if (major) baseR * 0.068f else baseR * 0.032f
                    val sR = outerR - len * 0.5f
                    val eR = outerR + len * 0.5f
                    drawLine(
                        color = if (major) secondaryColor.copy(alpha = 0.65f) else primaryColor.copy(alpha = 0.22f),
                        start = Offset(cx + cos(ang).toFloat() * sR, cy + sin(ang).toFloat() * sR),
                        end = Offset(cx + cos(ang).toFloat() * eR, cy + sin(ang).toFloat() * eR),
                        strokeWidth = if (major) 2.2f else 1.1f
                    )
                }
            }

            // Arco escáner holográfico cuando Vexia razona o habla
            if (phase == OrbPhase.THINKING || phase == OrbPhase.SPEAKING) {
                val scanR = baseR * 0.90f
                val scanTL = Offset(cx - scanR, cy - scanR)
                val scanSize = Size(scanR * 2, scanR * 2)
                val sweepColor = if (phase == OrbPhase.THINKING) ArcCyan else ReactorGoldBright
                val sweepSpeed = if (phase == OrbPhase.THINKING) 140f else 82f
                drawArc(
                    color = sweepColor.copy(alpha = 0.85f),
                    startAngle = (time * sweepSpeed) % 360f,
                    sweepAngle = if (phase == OrbPhase.THINKING) 68f else 95f,
                    useCenter = false,
                    topLeft = scanTL,
                    size = scanSize,
                    style = Stroke(width = (baseR * 0.026f).coerceAtLeast(2.2f), cap = StrokeCap.Round)
                )
            }

            // Anillo dorado exterior segmentado
            val arcOuterR = baseR * 0.93f
            val arcOuterTL = Offset(cx - arcOuterR, cy - arcOuterR)
            val arcOuterSize = Size(arcOuterR * 2, arcOuterR * 2)
            for (i in 0 until 3) {
                drawArc(
                    color = secondaryColor.copy(alpha = 0.52f),
                    startAngle = deg + i * 120f,
                    sweepAngle = 62f,
                    useCenter = false,
                    topLeft = arcOuterTL,
                    size = arcOuterSize,
                    style = Stroke(width = (baseR * 0.022f).coerceAtLeast(1.6f), cap = StrokeCap.Round)
                )
            }

            // Anillo cian contrarrotante
            val arcMidR = baseR * 0.83f
            val arcMidTL = Offset(cx - arcMidR, cy - arcMidR)
            val arcMidSize = Size(arcMidR * 2, arcMidR * 2)
            for (i in 0 until 4) {
                drawArc(
                    color = primaryColor.copy(alpha = 0.45f),
                    startAngle = degRev + i * 90f,
                    sweepAngle = 40f,
                    useCenter = false,
                    topLeft = arcMidTL,
                    size = arcMidSize,
                    style = Stroke(width = (baseR * 0.017f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
                )
            }

            // 3. 12 bobinas radiales del reactor
            if (!isMini) {
                for (i in 0 until 12) {
                    val ang = (i * 30f + time * 8f) * PI / 180.0
                    val r0 = baseR * 0.25f
                    val r1 = baseR * 0.40f * breath
                    drawLine(
                        color = if (i % 2 == 0) secondaryColor.copy(alpha = 0.28f) else primaryColor.copy(alpha = 0.24f),
                        start = Offset(cx + cos(ang).toFloat() * r0, cy + sin(ang).toFloat() * r0),
                        end = Offset(cx + cos(ang).toFloat() * r1, cy + sin(ang).toFloat() * r1),
                        strokeWidth = 2.4f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // 4. Cáusticas rotatorias y núcleo volumétrico
            val coreR = baseR * 0.34f * breath * rmsBoost
            for (k in 0 until 3) {
                val a = time * (1.2f + k * 0.45f) + k * 2.1f
                val ox = cx + cos(a) * coreR * 0.26f
                val oy = cy + sin(a * 1.1f) * coreR * 0.22f
                val cCol = if (k == 0) Color.White else if (k == 1) primaryColor else secondaryColor
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(cCol.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(ox, oy),
                        radius = coreR * 1.2f
                    ),
                    radius = coreR * 1.2f,
                    center = Offset(ox, oy)
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.96f),
                        primaryColor.copy(alpha = 0.88f),
                        secondaryColor.copy(alpha = 0.40f),
                        Color.Transparent
                    ),
                    center = Offset(cx - coreR * 0.14f, cy - coreR * 0.14f),
                    radius = coreR * 1.48f
                ),
                radius = coreR * 1.48f,
                center = Offset(cx, cy)
            )

            // 5. Proyección 3D de las 3 capas Fibonacci
            val cosY = cos(rotY)
            val sinY = sin(rotY)
            val cosX = cos(rotX)
            val sinX = sin(rotX)
            val fov = 2.6f

            val projected = shellPoints.map { p ->
                val rx = p.x * cosY + p.z * sinY
                val rz1 = -p.x * sinY + p.z * cosY
                val ry = p.y * cosX - rz1 * sinX
                val rz = p.y * sinX + rz1 * cosX
                val persp = fov / (fov + rz * 0.72f)
                ProjectedNode(
                    x = cx + rx * sphereR * persp,
                    y = cy + ry * sphereR * persp,
                    z = rz,
                    scale = persp,
                    shell = p.shell
                )
            }

            // 6. Filamentos sinápticos entre nodos frontales cercanos (solo orbe principal)
            if (!isMini) {
                val maxLinkDist = baseR * 0.30f
                val maxLinkDistSq = maxLinkDist * maxLinkDist
                val limit = projected.size
                for (i in 0 until limit step 2) {
                    val a = projected[i]
                    if (a.z > 0.38f) continue
                    for (j in i + 1 until limit step 3) {
                        val b = projected[j]
                        if (b.z > 0.38f || a.shell != b.shell) continue
                        val dx = a.x - b.x
                        val dy = a.y - b.y
                        val d2 = dx * dx + dy * dy
                        if (d2 < maxLinkDistSq) {
                            val strength = (1f - sqrt(d2) / maxLinkDist)
                            val col = if (a.shell == 0) secondaryColor else if (a.shell == 1) primaryColor else Color.White
                            drawLine(
                                color = col.copy(alpha = (strength * 0.28f * a.scale).coerceIn(0f, 0.42f)),
                                start = Offset(a.x, a.y),
                                end = Offset(b.x, b.y),
                                strokeWidth = 1.0f
                            )
                        }
                    }
                }
            }

            // 7. Dibujo ordenado por profundidad (de atrás hacia delante)
            projected.sortedByDescending { it.z }.forEach { n ->
                val depthAlpha = ((1.25f - n.z) * 0.58f).coerceIn(0.14f, 0.96f)
                val dotR = when (n.shell) {
                    0 -> (baseR * 0.022f * n.scale).coerceIn(1.3f, 4.4f)
                    1 -> (baseR * 0.019f * n.scale).coerceIn(1.1f, 3.8f)
                    else -> (baseR * 0.016f * n.scale).coerceIn(1.0f, 3.1f)
                }
                val col = when (n.shell) {
                    0 -> if (phase == OrbPhase.LISTENING) SignalMint else secondaryColor
                    1 -> primaryColor
                    else -> Color.White
                }
                drawCircle(color = col.copy(alpha = depthAlpha), radius = dotR, center = Offset(n.x, n.y))
            }

            // 8. 3 cometas orbitales con estela
            if (!isMini) {
                for (c in 0 until 3) {
                    val orbitR = baseR * (0.76f + c * 0.11f)
                    val tilt = (0.35f + c * 0.36f)
                    val speed = (1.1f + c * 0.38f) * (if (c % 2 == 0) 1f else -1f)
                    val baseAng = time * speed + c * 2.1f
                    val trailCol = if (c == 1) secondaryColor else primaryColor
                    for (seg in 0 until 10) {
                        val a = baseAng - seg * 0.075f * (if (c % 2 == 0) 1f else -1f)
                        val px = cx + cos(a) * orbitR
                        val py = cy + sin(a) * orbitR * cos(tilt)
                        val alpha = (1f - seg / 10f) * 0.85f
                        drawCircle(
                            color = if (seg == 0) Color.White else trailCol.copy(alpha = alpha),
                            radius = if (seg == 0) 4.2f else (3.6f * (1f - seg / 11f)),
                            center = Offset(px, py)
                        )
                    }
                }
            }

            // 9. Ondas expansivas al tocar el núcleo
            ripples.forEach { prog ->
                val rr = baseR * (0.35f + prog * 0.85f)
                val alpha = (1f - prog / 1.25f).coerceIn(0f, 1f) * 0.7f
                drawCircle(
                    color = primaryColor.copy(alpha = alpha),
                    radius = rr,
                    center = Offset(cx, cy),
                    style = Stroke(width = (3.5f * (1f - prog * 0.6f)).coerceAtLeast(1f))
                )
            }
        }
    }
}
