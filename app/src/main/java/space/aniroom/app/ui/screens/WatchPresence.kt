package space.aniroom.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import space.aniroom.app.ui.components.ButtonKind
import space.aniroom.app.ui.components.MangaButton
import space.aniroom.app.ui.components.MangaPanel
import space.aniroom.app.ui.components.SpeedLines
import space.aniroom.app.ui.theme.Kicker
import space.aniroom.app.ui.theme.Manga
import space.aniroom.app.util.rememberHaptic
import kotlin.math.cos
import kotlin.math.sin

private val Pop = CubicBezierEasing(0.2f, 1.6f, 0.4f, 1f)

/**
 * Anti-cheat «Вы ещё смотрите?» — the site's WatchPresenceCheck. After a long stretch without
 * any touch the server stops counting watch time; «Да, я тут» answers with `watch_ack`.
 * Lives inside the room tree (not a Dialog) so fullscreen stays immersive.
 */
@Composable
fun WatchPresenceCheck(visible: Boolean, compact: Boolean, onConfirm: () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(tween(220)), exit = fadeOut(tween(180))) {
        val m = Manga.colors
        val haptic = rememberHaptic()
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))
                .clickable(remember { MutableInteractionSource() }, indication = null) { },
            contentAlignment = Alignment.Center,
        ) {
            SpeedLines(Modifier.fillMaxSize(), alpha = 0.12f, focusY = 0.5f)
            val stamp = remember { Animatable(0f) }
            val sfx = remember { Animatable(0f) }
            val shake = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                launch { stamp.animateTo(1f, tween(420, easing = Pop)) }
                delay(260)
                launch { sfx.animateTo(1f, tween(480, easing = Pop)) }
                delay(160)
                haptic(true)
                shake.animateTo(0f, keyframes { durationMillis = 360; 6f at 50; -6f at 110; 4f at 170; -3f at 230; 1f at 290 })
            }
            Box(
                Modifier.padding(20.dp).widthIn(max = if (compact) 360.dp else 340.dp)
                    .graphicsLayer {
                        val v = stamp.value
                        alpha = v.coerceIn(0f, 1f)
                        scaleX = 1.6f - 0.6f * v
                        scaleY = 1.6f - 0.6f * v
                        rotationZ = (1f - v) * -8f - 1.2f
                        translationX = shake.value * density
                    },
            ) {
                MangaPanel(Modifier.fillMaxWidth().padding(top = 18.dp), color = m.paper2, radius = 18.dp, shadow = 6.dp, border = 2.5.dp) {
                    Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(52.dp).background(m.yellow, RoundedCornerShape(14.dp)).border(2.dp, m.ink, RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center,
                            ) { BlinkingEye(Modifier.size(36.dp), m.ink, m.paper2) }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text("АНТИ-ЧИТ", style = Kicker, color = m.red)
                                Text("Вы ещё смотрите?", color = m.ink, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Пока вы не ответите, время просмотра не засчитывается",
                            color = m.inkSoft, fontSize = 13.sp, lineHeight = 18.sp,
                        )
                        Spacer(Modifier.height(14.dp))
                        MangaButton("Да, я тут", { haptic(false); onConfirm() }, Modifier.fillMaxWidth(), kind = ButtonKind.RED, compact = compact)
                    }
                }
                // «ЭЙ!» — pops out of the panel's corner like the site's owner-pause sfx.
                Box(
                    Modifier.align(Alignment.TopStart).offset(x = (-6).dp)
                        .graphicsLayer {
                            val v = sfx.value
                            alpha = v.coerceIn(0f, 1f)
                            scaleX = 0.3f + 0.7f * v
                            scaleY = 0.3f + 0.7f * v
                            rotationZ = -12f + (1f - v) * -20f
                        },
                ) { SfxText("ЭЙ!", 30.sp, m.yellow) }
            }
        }
    }
}

/** A manga eye that glances left and right and blinks every few seconds. */
@Composable
private fun BlinkingEye(modifier: Modifier, ink: Color, white: Color) {
    val t = rememberInfiniteTransition(label = "eye")
    val blink by t.animateFloat(
        1f, 1f,
        infiniteRepeatable(keyframes { durationMillis = 3200; 1f at 2700; 0.08f at 2800; 1f at 2920 }, RepeatMode.Restart),
        label = "blink",
    )
    val look by t.animateFloat(
        0f, 0f,
        infiniteRepeatable(keyframes { durationMillis = 4000; -1f at 600; -1f at 1400; 1f at 1900; 1f at 2900; 0f at 3400 }, RepeatMode.Restart),
        label = "look",
    )
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "spin")
    Canvas(modifier) {
        val w = size.width
        val h = size.height * 0.62f * blink
        val cy = size.height / 2f
        val eye = Path().apply {
            moveTo(0f, cy)
            quadraticBezierTo(w / 2f, cy - h, w, cy)
            quadraticBezierTo(w / 2f, cy + h, 0f, cy)
            close()
        }
        drawPath(eye, white)
        clipPath(eye) {
            val c = Offset(w / 2f + look * w * 0.16f, cy)
            drawCircle(ink, w * 0.2f, c)
            drawCircle(white, w * 0.06f, c + Offset(w * 0.06f, -w * 0.06f))
            // a tiny sparkle that circles in the iris
            val a = Math.toRadians(spin.toDouble())
            drawCircle(white.copy(alpha = 0.7f), w * 0.025f, c + Offset((cos(a) * w * 0.11f).toFloat(), (sin(a) * w * 0.11f).toFloat()))
        }
        drawPath(eye, ink, style = Stroke(width = 2.2.dp.toPx()))
        // lashes
        if (blink > 0.5f) for (i in -1..1) {
            val x = w / 2f + i * w * 0.22f
            val y = cy - h * 0.5f - i * i * h * 0.12f
            drawLine(ink, Offset(x, y), Offset(x + i * w * 0.06f, y - w * 0.12f), strokeWidth = 2.dp.toPx())
        }
        if (blink <= 0.5f) drawLine(ink, Offset(0f, cy), Offset(w, cy), strokeWidth = 2.4.dp.toPx())
    }
}

@Composable
internal fun SfxText(text: String, size: androidx.compose.ui.unit.TextUnit, fill: Color, ink: Color = Color(0xFF141210)) {
    val style = androidx.compose.ui.text.TextStyle(fontFamily = space.aniroom.app.ui.theme.DisplayFont, fontSize = size)
    Box {
        Text(text, style = style.copy(color = ink), modifier = Modifier.offset(3.dp, 3.dp))
        Text(text, style = style.copy(color = ink, drawStyle = Stroke(width = 9f)))
        Text(text, style = style.copy(color = fill))
    }
}
