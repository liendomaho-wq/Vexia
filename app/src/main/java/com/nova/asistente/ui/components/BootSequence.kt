package com.nova.asistente.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nova.asistente.ui.theme.ArcCyan
import com.nova.asistente.ui.theme.ArcIce
import com.nova.asistente.ui.theme.HairlineGold
import com.nova.asistente.ui.theme.ReactorGold
import com.nova.asistente.ui.theme.ReactorGoldBright
import com.nova.asistente.ui.theme.TextMuted
import com.nova.asistente.ui.theme.TextPrimary
import com.nova.asistente.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Secuencia de arranque reactor MARK · HUD fiel a Vexia 3.1.0 (#boot). */
@Composable
fun BootSequence(
    assistantName: String,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stages = remember {
        listOf(
            "inicializando núcleo",
            "cargando memoria semántica",
            "despertando red neuronal",
            "activando sub-agentes",
            "calibrando voz y micrófono",
            "sistemas en línea"
        )
    }

    var activeSegments by remember { mutableIntStateOf(0) }
    var stageIndex by remember { mutableIntStateOf(0) }
    var fadingOut by remember { mutableStateOf(false) }
    val alphaAnim = remember { Animatable(1f) }
    val converge = remember { Animatable(0f) }

    // Partículas que convergen hacia el reactor
    val particles = remember {
        val rng = Random(701)
        List(44) { i ->
            val angle = (i * (360f / 44f) + rng.nextFloat() * 8f) * (PI / 180.0).toFloat()
            Triple(angle, 0.36f + rng.nextFloat() * 0.45f, i % 3 == 0)
        }
    }

    LaunchedEffect(Unit) {
        converge.animateTo(1f, animationSpec = tween(2200, easing = LinearEasing))
    }

    LaunchedEffect(Unit) {
        val stepDelay = 340L
        for (i in 1..8) {
            delay(stepDelay)
            activeSegments = i
            stageIndex = ((i * stages.lastIndex) / 8).coerceIn(0, stages.lastIndex)
        }
        delay(420L)
        fadingOut = true
        alphaAnim.animateTo(0f, animationSpec = tween(520))
        onFinished()
    }

    val inf = rememberInfiniteTransition(label = "boot_reactor")
    val spin by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "boot_spin"
    )
    val spinRev by inf.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(6400, easing = LinearEasing)),
        label = "boot_spin_rev"
    )
    val pulse by inf.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
        label = "boot_pulse"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .alpha(alphaAnim.value)
            .background(VoidBlack)
            .testTag("boot_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Campo de partículas convergentes al centro
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.40f
            val maxR = size.maxDimension * 0.56f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ArcCyan.copy(alpha = 0.16f), ReactorGold.copy(alpha = 0.06f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = size.minDimension * 0.65f
                ),
                radius = size.minDimension * 0.65f,
                center = Offset(cx, cy)
            )

            val t = converge.value
            particles.forEach { (angle, distFactor, isGold) ->
                val curDist = maxR * distFactor * (1f - t * 0.82f)
                val px = cx + cos(angle) * curDist
                val py = cy + sin(angle) * curDist
                val tailDist = curDist + 14f * (1f - t * 0.6f)
                val tx = cx + cos(angle) * tailDist
                val ty = cy + sin(angle) * tailDist
                val col = if (isGold) ReactorGold else ArcIce
                val a = (0.18f + t * 0.6f).coerceIn(0f, 0.85f)
                drawLine(col.copy(alpha = a * 0.55f), Offset(tx, ty), Offset(px, py), strokeWidth = 2f, cap = StrokeCap.Round)
                drawCircle(col.copy(alpha = a), radius = if (isGold) 3f else 2.2f, center = Offset(px, py))
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 28.dp)
        ) {
            // Reactor central con 72 ticks, 2 anillos contrarrotantes, núcleo y triángulo HUD
            Canvas(modifier = Modifier.size(210.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = size.minDimension * 0.46f

                // 72 marcas de brújula
                for (i in 0 until 72) {
                    val ang = (i * 5f) * PI / 180.0
                    val major = i % 6 == 0
                    val inR = r * (if (major) 0.89f else 0.94f)
                    val outR = r
                    drawLine(
                        color = if (major) ReactorGoldBright.copy(alpha = 0.7f) else ArcCyan.copy(alpha = 0.25f),
                        start = Offset(cx + cos(ang).toFloat() * inR, cy + sin(ang).toFloat() * inR),
                        end = Offset(cx + cos(ang).toFloat() * outR, cy + sin(ang).toFloat() * outR),
                        strokeWidth = if (major) 2.6f else 1.2f
                    )
                }

                // Anillo exterior segmentado dorado
                val outerR = r * 0.80f
                val outerTL = Offset(cx - outerR, cy - outerR)
                val outerSize = Size(outerR * 2, outerR * 2)
                for (i in 0 until 3) {
                    drawArc(
                        color = ReactorGold.copy(alpha = 0.85f),
                        startAngle = spin + i * 120f,
                        sweepAngle = 72f,
                        useCenter = false,
                        topLeft = outerTL,
                        size = outerSize,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )
                }

                // Anillo interior contrarrotante cian
                val midR = r * 0.63f
                val midTL = Offset(cx - midR, cy - midR)
                val midSize = Size(midR * 2, midR * 2)
                for (i in 0 until 4) {
                    drawArc(
                        color = ArcCyan.copy(alpha = 0.8f),
                        startAngle = spinRev + i * 90f,
                        sweepAngle = 48f,
                        useCenter = false,
                        topLeft = midTL,
                        size = midSize,
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                    )
                }

                // Núcleo luminoso blanco / cian / dorado
                val coreR = r * 0.42f * pulse
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.96f),
                            ArcCyan.copy(alpha = 0.85f),
                            ReactorGold.copy(alpha = 0.42f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = coreR * 1.45f
                    ),
                    radius = coreR * 1.45f,
                    center = Offset(cx, cy)
                )

                // Aro dorado interno + triángulo reactor sutil
                drawCircle(
                    color = ReactorGoldBright.copy(alpha = 0.72f),
                    radius = r * 0.34f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.2f)
                )
                val triR = r * 0.23f
                val tri = Path().apply {
                    for (k in 0 until 3) {
                        val a = (-90f + k * 120f + 180f) * PI / 180.0
                        val tx = cx + cos(a).toFloat() * triR
                        val ty = cy + sin(a).toFloat() * triR
                        if (k == 0) moveTo(tx, ty) else lineTo(tx, ty)
                    }
                    close()
                }
                drawPath(tri, color = Color.White.copy(alpha = 0.65f), style = Stroke(width = 1.8f))
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = assistantName.uppercase(),
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp, letterSpacing = 12.sp),
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(26.dp).height(1.dp).background(ReactorGold.copy(alpha = 0.65f)))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "NÚCLEO LOCAL EN LÍNEA",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 3.2.sp),
                    color = ReactorGoldBright
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(Modifier.width(26.dp).height(1.dp).background(ReactorGold.copy(alpha = 0.65f)))
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Barra de 8 segmentos dorados
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 1..8) {
                    val lit = i <= activeSegments
                    Box(
                        modifier = Modifier
                            .size(width = 22.dp, height = 5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (lit) Brush.horizontalGradient(listOf(ReactorGoldBright, ReactorGold))
                                else Brush.horizontalGradient(listOf(Color(0x28F0B24A), Color(0x1838BDF8)))
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stages[stageIndex].uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, letterSpacing = 2.2.sp),
                color = TextMuted
            )
        }

        // Botón SALTAR
        if (!fadingOut) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 28.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(99.dp))
                    .border(1.dp, HairlineGold, RoundedCornerShape(99.dp))
                    .background(Color(0x66080D16))
                    .clickable(onClick = onFinished)
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .testTag("btn_boot_skip"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "SALTAR",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 2.4.sp),
                    color = ReactorGoldBright
                )
            }
        }
    }
}
