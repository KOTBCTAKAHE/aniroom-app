package space.aniroom.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import space.aniroom.app.data.Api
import space.aniroom.app.data.PackResult
import space.aniroom.app.data.TradingCardData
import space.aniroom.app.ui.components.CardBack
import space.aniroom.app.ui.components.CardInk
import space.aniroom.app.ui.components.CardPaper
import space.aniroom.app.ui.components.GoldLight
import space.aniroom.app.ui.components.GoldMid
import space.aniroom.app.ui.components.Halftone
import space.aniroom.app.ui.components.NewCardBadge
import space.aniroom.app.ui.components.RarityEpic
import space.aniroom.app.ui.components.RarityRare
import space.aniroom.app.ui.components.TradingCard
import space.aniroom.app.ui.components.cardGlow
import space.aniroom.app.ui.components.rarityRank
import space.aniroom.app.ui.theme.DisplayFont
import space.aniroom.app.ui.theme.parseColor
import space.aniroom.app.util.Sounds
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

data class PackInfo(val name: String, val poster: String?, val accent: String?, val daily: Boolean = false)

private enum class Stage { SEALED, TEARING, DEALT }

private val Deal = CubicBezierEasing(0.2f, 1.3f, 0.4f, 1f)
private val FlipEase = CubicBezierEasing(0.3f, 1.3f, 0.5f, 1f)
private val PopEase = CubicBezierEasing(0.2f, 1.6f, 0.4f, 1f)
private val Lavender = Color(0xFFD8BCFF)
private val SFX = mapOf("epic" to "ВАУ!", "legendary" to "ЛЕГЕНДА!")

private data class BurstFx(val index: Int, val text: String, val rarity: String)

/**
 * The site's pack-opening sequence (PackOpening.tsx):
 * sealed booster → pull the strip (or tap) → «ХРЯСЬ!» → cards fly out face-down in a fan →
 * tap each one to flip. Rare+ cards glow on the back; a legendary charges up, shakes the
 * screen and bursts with gold speed lines. Plus haptics and the achievement sounds.
 */
@Composable
fun PackOpening(
    pack: PackInfo,
    result: PackResult?,
    error: String?,
    onClose: () -> Unit,
    onZoom: (TradingCardData) -> Unit,
) {
    BackHandler(onBack = onClose)
    val scope = rememberCoroutineScope()
    val accent = parseColor(pack.accent, Color(0xFFE2342A))
    var stage by remember { mutableStateOf(Stage.SEALED) }
    val pull = remember { Animatable(0f) }
    val flipped = remember { mutableStateListOf<Int>() }
    var charging by remember { mutableStateOf<Int?>(null) }
    var burst by remember { mutableStateOf<BurstFx?>(null) }
    var auto by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    val cards = result?.cards.orEmpty()

    fun tear() {
        if (stage != Stage.SEALED || error != null) return
        stage = Stage.TEARING
        Sounds.stamp("rare")
        scope.launch { pull.animateTo(1f, tween(120)) }
    }

    // Tearing finishes once the server answered (and the booster has dropped away).
    LaunchedEffect(stage, result) {
        if (stage == Stage.TEARING && result != null) {
            delay(650)
            stage = Stage.DEALT
        }
    }

    fun reveal(index: Int) {
        val card = cards.getOrNull(index) ?: return
        if (index !in flipped) flipped += index
        when (card.rarity) {
            "legendary" -> { Sounds.play("legendary", "legendary"); Sounds.stamp("legendary") }
            "epic" -> { Sounds.play("rare", "rare"); Sounds.stamp("rare") }
            "rare" -> Sounds.stamp("rare")
            else -> Sounds.stamp("common")
        }
        SFX[card.rarity]?.let { text ->
            val fx = BurstFx(index, text, card.rarity)
            burst = fx
            scope.launch { delay(1400); if (burst == fx) burst = null }
        }
        if (card.rarity == "legendary") scope.launch {
            shake.snapTo(0f)
            shake.animateTo(0f, keyframes {
                durationMillis = 450
                -1f at 45; 2f at 90; -3.5f at 135; 3.5f at 180; -3.5f at 225; 3.5f at 270; -3.5f at 315; 2f at 360; -1f at 405
            })
        }
    }

    fun flip(index: Int) {
        if (index in flipped || charging != null) return
        val card = cards.getOrNull(index) ?: return
        if (card.rarity == "legendary") {
            charging = index
            Sounds.stamp("common")
            scope.launch { delay(900); charging = null; reveal(index) }
        } else reveal(index)
    }

    // «Открыть все»: flip the rest one by one, waiting out a legendary's charge.
    LaunchedEffect(auto, charging, flipped.size) {
        if (!auto || charging != null) return@LaunchedEffect
        val next = cards.indices.firstOrNull { it !in flipped }
        if (next == null) { auto = false; return@LaunchedEffect }
        delay(300)
        flip(next)
    }

    val burstRarity = burst?.rarity
    Box(
        Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF2A2420), Color(0xFF0D0B0A)), radius = 1400f))
            .clickable(remember { MutableInteractionSource() }, indication = null) { }
            .graphicsLayer {
                translationX = shake.value * 2f * density
                translationY = -shake.value * 0.9f * density
            },
    ) {
        StageLines(burstRarity, Modifier.fillMaxSize())

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val landscape = maxWidth > maxHeight
            if (stage != Stage.DEALT) {
                Sealed(
                    pack, accent, stage, pull.value, error, result == null,
                    maxW = maxWidth, maxH = maxHeight,
                    onPull = { v -> scope.launch { pull.snapTo(v) }; if (v >= 1f) tear() },
                    onRelease = { if (stage == Stage.SEALED) scope.launch { pull.animateTo(0f, spring(dampingRatio = 0.5f)) } },
                    onTap = ::tear,
                )
            } else {
                val n = cards.size.coerceAtLeast(1)
                val gap = if (landscape) 14.dp else 10.dp
                val perRow = if (landscape) n else if (n <= 3) n else ceil(n / 2f).toInt()
                val rows = ceil(n / perRow.toFloat()).toInt()
                val reserved = if (landscape) 130.dp else 200.dp
                val byWidth = (maxWidth - 32.dp - gap * (perRow - 1)) / perRow
                val byHeight = ((maxHeight - reserved - gap * (rows - 1)) / rows) * (5f / 7f)
                val cardW = min(min(byWidth, byHeight), if (landscape) 190.dp else 160.dp)
                val arc = rows == 1
                Column(
                    Modifier.align(Alignment.Center).padding(bottom = if (landscape) 56.dp else 90.dp),
                    verticalArrangement = Arrangement.spacedBy(gap + if (arc) 0.dp else 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    cards.indices.chunked(perRow).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            row.forEach { index ->
                                val offset = index - (cards.size - 1) / 2f
                                FanSlot(
                                    card = cards[index], index = index, accent = pack.accent, width = cardW,
                                    arcOffset = if (arc) offset else 0f, dealOffset = offset, screenH = maxHeight,
                                    flipped = index in flipped, charging = charging == index,
                                    burst = burst?.takeIf { it.index == index }?.text,
                                    onClick = { if (index in flipped) onZoom(cards[index]) else flip(index) },
                                )
                            }
                        }
                    }
                }
                Footer(
                    cards, flipped.size, auto, result?.pityHit == true,
                    onFlipAll = { auto = true }, onClose = onClose,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        Box(
            Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(14.dp).size(44.dp)
                .border(2.5.dp, CardPaper).clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Close, "Закрыть", tint = CardPaper) }
    }
}

/** Spinning conic speed lines behind everything; gold and fast after a legendary. */
@Composable
private fun StageLines(burst: String?, modifier: Modifier) {
    val speed by animateFloatAsState(
        when (burst) { "legendary" -> 60f; "epic" -> 20f; else -> 9f }, tween(400), label = "speed",
    )
    val color = when (burst) { "legendary" -> GoldMid; "epic" -> RarityEpic; else -> Color.White }
    val strength by animateFloatAsState(when (burst) { "legendary" -> 0.45f; "epic" -> 0.32f; else -> 0.035f }, tween(300), label = "lines")
    val width by animateFloatAsState(when (burst) { "legendary" -> 2f; "epic" -> 1.6f; else -> 1.4f }, tween(300), label = "w")
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameNanos { now ->
            if (last != 0L) angle = (angle + (now - last) / 1e9f * speed) % 360f
            last = now
        }
    }
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height * 0.45f)
        val far = size.maxDimension * 1.2f
        var deg = 0f
        while (deg < 360f) {
            val a0 = Math.toRadians((deg + angle).toDouble())
            val a1 = Math.toRadians((deg + angle + width).toDouble())
            val p = Path().apply {
                moveTo(c.x, c.y)
                lineTo(c.x + cos(a0).toFloat() * far, c.y + sin(a0).toFloat() * far)
                lineTo(c.x + cos(a1).toFloat() * far, c.y + sin(a1).toFloat() * far)
                close()
            }
            drawPath(p, color.copy(alpha = strength))
            deg += if (burst == "legendary") 6f else 7f
        }
    }
}

@Composable
private fun Sealed(
    pack: PackInfo,
    accent: Color,
    stage: Stage,
    pull: Float,
    error: String?,
    waiting: Boolean,
    maxW: Dp,
    maxH: Dp,
    onPull: (Float) -> Unit,
    onRelease: () -> Unit,
    onTap: () -> Unit,
) {
    val boosterW = min(min(maxW * 0.64f, 280.dp), (maxH * 0.6f) * (5f / 7.6f))
    val boosterH = boosterW * (7.6f / 5f)
    val t = rememberInfiniteTransition(label = "booster")
    val float by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "float")
    val nudge by t.animateFloat(0f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "nudge")
    val drop = remember { Animatable(0f) }
    val fly = remember { Animatable(0f) }
    val sfx = remember { Animatable(0f) }
    LaunchedEffect(stage) {
        if (stage == Stage.TEARING) {
            launch { fly.animateTo(1f, tween(350, easing = PopEase)) }
            launch { sfx.animateTo(1f, tween(500, easing = PopEase)) }
            drop.animateTo(1f, tween(650, easing = LinearEasing))
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(boosterW, boosterH).graphicsLayer {
                    val d = drop.value
                    if (stage == Stage.SEALED) {
                        translationY = -8.dp.toPx() * float
                        rotationZ = -1.5f * float
                    } else if (d < 0.3f) {
                        val k = d / 0.3f
                        translationY = -14.dp.toPx() * k
                        scaleX = 1f + 0.04f * k; scaleY = scaleX
                    } else {
                        val k = FastOutLinearInEasing.transform((d - 0.3f) / 0.7f)
                        translationY = -14.dp.toPx() + (maxH.toPx() * 0.7f + 14.dp.toPx()) * k
                        rotationZ = 8f * k
                        scaleX = 1.04f; scaleY = 1.04f
                        alpha = 1f - k
                    }
                },
            ) {
                // body
                Box(
                    Modifier.fillMaxSize().padding(top = boosterH * 0.09f)
                        .drawBehind { drawRect(Color.Black.copy(alpha = 0.5f), Offset(8.dp.toPx(), 8.dp.toPx()), size) }
                        .background(accent)
                        .border(3.dp, CardInk),
                ) {
                    val poster = Api.media(pack.poster)
                    if (poster != null) AsyncImage(poster, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().padding(3.dp))
                    else {
                        Halftone(Modifier.fillMaxSize(), alpha = 0.18f)
                        Canvas(Modifier.fillMaxSize()) {
                            val c = Offset(size.width / 2, size.height * 0.4f)
                            for (i in 0 until 26) {
                                val a0 = Math.toRadians(i * 360.0 / 26)
                                val a1 = a0 + Math.toRadians(6.0)
                                val far = size.maxDimension
                                drawPath(Path().apply {
                                    moveTo(c.x, c.y)
                                    lineTo(c.x + cos(a0).toFloat() * far, c.y + sin(a0).toFloat() * far)
                                    lineTo(c.x + cos(a1).toFloat() * far, c.y + sin(a1).toFloat() * far); close()
                                }, Color.White.copy(alpha = 0.12f))
                            }
                        }
                    }
                    // crimped bottom edge
                    Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(14.dp)) {
                        val step = 14.dp.toPx()
                        val dark = lerp(accent, Color.Black, 0.3f)
                        var x = 0f
                        while (x < size.width) {
                            drawPath(Path().apply { moveTo(x, size.height); lineTo(x + step / 2, 0f); lineTo(x + step, size.height); close() }, dark)
                            x += step
                        }
                    }
                    Column(
                        Modifier.align(Alignment.BottomCenter).padding(start = 10.dp, end = 10.dp, bottom = 24.dp).fillMaxWidth()
                            .graphicsLayer { rotationZ = -1.5f }
                            .drawBehind { drawRect(CardInk, Offset(3.dp.toPx(), 3.dp.toPx()), size) }
                            .background(CardPaper).border(2.5.dp, CardInk).padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(if (pack.daily) "ЕЖЕДНЕВНЫЙ ПАК" else "ПАК ПЕРСОНАЖЕЙ", fontFamily = DisplayFont, fontSize = 10.sp, color = Color(0xFFE2342A))
                        Text(pack.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = CardInk, maxLines = 2, lineHeight = 18.sp)
                    }
                }
                // tear strip
                Box(
                    Modifier.fillMaxWidth().height(boosterH * 0.1f)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 1f)
                            val f = fly.value
                            val base = pull * 0.3f * size.width
                            translationX = base + (1.4f * size.width - base) * f
                            translationY = -0.6f * size.height * f * 3f
                            rotationZ = pull * 8f + 20f * f
                            alpha = 1f - (f - 0.5f).coerceAtLeast(0f) * 2f
                        }
                        .background(lerp(accent, Color.Black, 0.28f))
                        .border(3.dp, CardInk)
                        .pointerInput(stage, error) {
                            if (stage != Stage.SEALED || error != null) return@pointerInput
                            var acc = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { acc = 0f },
                                onDragEnd = onRelease,
                                onDragCancel = onRelease,
                            ) { change, dx ->
                                change.consume()
                                acc = (acc + dx).coerceAtLeast(0f)
                                onPull((acc / (size.width * 0.6f)).coerceIn(0f, 1f))
                            }
                        }
                        .pointerInput(stage, error) { if (stage == Stage.SEALED && error == null) detectTapGestures { onTap() } },
                    contentAlignment = Alignment.Center,
                ) {
                    if (stage == Stage.SEALED) Text(
                        "Потяните, чтобы вскрыть  →", color = CardPaper, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.graphicsLayer { translationX = nudge * 6.dp.toPx() },
                    )
                    // perforation
                    Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(7.dp).offset(y = 7.dp)) {
                        var x = 5.dp.toPx()
                        while (x < size.width) { drawCircle(CardInk, 1.8.dp.toPx(), Offset(x, 1.dp.toPx())); x += 10.dp.toPx() }
                    }
                }
                if (stage == Stage.TEARING) Box(
                    Modifier.align(Alignment.TopEnd).offset(x = boosterW * 0.14f, y = -boosterH * 0.06f).zIndex(4f)
                        .graphicsLayer {
                            val v = sfx.value
                            alpha = v.coerceIn(0f, 1f)
                            scaleX = 0.3f + 0.7f * v; scaleY = scaleX
                            rotationZ = -8f - (1f - v) * 17f
                        },
                ) { SfxText("ХРЯСЬ!", 38.sp, GoldMid) }
            }
            Spacer(Modifier.height(18.dp))
            when {
                error != null -> Text(
                    error, color = Color(0xFFFFB3AB), fontSize = 14.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 320.dp).background(Color(0xFF1A1816)).border(2.5.dp, Color(0xFFFF4A3D)).padding(horizontal = 12.dp, vertical = 8.dp),
                )
                stage == Stage.TEARING && waiting -> Text("Достаём карточки…", color = Color(0xFFCFC8BB), fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun FanSlot(
    card: TradingCardData,
    index: Int,
    accent: String?,
    width: Dp,
    arcOffset: Float,
    dealOffset: Float,
    screenH: Dp,
    flipped: Boolean,
    charging: Boolean,
    burst: String?,
    onClick: () -> Unit,
) {
    val deal = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 110L)
        if (index == 0) Sounds.stamp("common")
        deal.animateTo(1f, tween(550, easing = Deal))
    }
    val rot = remember { Animatable(0f) }
    LaunchedEffect(flipped) { if (flipped) rot.animateTo(180f, tween(600, easing = FlipEase)) }
    val land = remember { Animatable(1f) }
    LaunchedEffect(flipped) {
        if (flipped && card.rarity == "legendary") { land.snapTo(1.35f); land.animateTo(1f, tween(700, easing = PopEase)) }
    }
    val chargeShake = remember { Animatable(0f) }
    LaunchedEffect(charging) {
        if (charging) chargeShake.animateTo(1f, tween(900, easing = LinearEasing)) else chargeShake.snapTo(0f)
    }
    val pulse = rememberInfiniteTransition(label = "pulse").animateFloat(
        0f, 1f, infiniteRepeatable(tween(if (card.rarity == "legendary") 500 else 700), RepeatMode.Reverse), label = "p",
    ).value
    val glowColor = when (card.rarity) { "legendary" -> GoldMid; "epic" -> RarityEpic; "rare" -> RarityRare; else -> Color.Transparent }
    val glow = when {
        charging -> 1.2f + chargeShake.value * 1.2f
        card.rarity == "legendary" -> 0.9f + 0.25f * pulse
        card.rarity == "epic" -> 0.7f + 0.2f * pulse
        card.rarity == "rare" -> 0.55f
        else -> 0f
    }
    Box(
        Modifier.width(width).zIndex(if (flipped && card.rarity == "legendary") 3f else if (charging) 2f else 0f)
            .graphicsLayer {
                val d = deal.value
                val from = 1f - d
                translationX = from * dealOffset * -60.dp.toPx()
                translationY = from * screenH.toPx() * 0.6f + d * arcOffset * arcOffset * 7.dp.toPx()
                rotationZ = from * dealOffset * 18f + d * arcOffset * 3f
                val s = 0.6f + 0.4f * d
                scaleX = s; scaleY = s
                alpha = (d * 3f).coerceIn(0f, 1f)
            }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
    ) {
        val r = rot.value
        Box(
            Modifier.fillMaxWidth().graphicsLayer {
                cameraDistance = 14f * density
                rotationY = if (r < 90f) r else r - 180f
                val c = chargeShake.value
                if (charging) {
                    val wobble = sin(c * Math.PI * 8).toFloat()
                    translationX = wobble * 4.dp.toPx()
                    rotationZ = wobble * 2f
                    val s = 1f + 0.12f * c
                    scaleX = s; scaleY = s
                }
                val l = land.value
                if (l != 1f) { scaleX = l; scaleY = l }
            },
        ) {
            if (r < 90f) {
                Box(Modifier.fillMaxWidth().cardGlow(if (charging) GoldLight else glowColor, glow)) {
                    CardBack(accent, Modifier.fillMaxWidth())
                    if (card.rarity == "epic" || card.rarity == "legendary") Box(
                        Modifier.matchParentSize().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.12f * pulse)),
                    )
                }
            } else {
                TradingCard(card, Modifier.fillMaxWidth(), showTitle = width >= 120.dp) {
                    if (card.new) NewCardBadge(Modifier.align(Alignment.TopEnd))
                }
            }
        }
        if (burst != null) BurstText(burst, card.rarity, Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun BurstText(text: String, rarity: String, modifier: Modifier) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(text) { a.animateTo(1f, tween(1400, easing = LinearEasing)) }
    Box(
        modifier.offset(y = (-30).dp).zIndex(6f).wrapUnbounded().graphicsLayer {
            val t = a.value
            val (s, o, dy, rot) = when {
                t < 0.2f -> { val k = PopEase.transform(t / 0.2f); listOf(0.2f + k, k, 0f, -20f + 12f * k) }
                t < 0.8f -> { val k = (t - 0.2f) / 0.6f; listOf(1.2f - 0.2f * k, 1f, 0f, -8f + 2f * k) }
                else -> { val k = (t - 0.8f) / 0.2f; listOf(1f, 1f - k, -14f * k, -6f) }
            }
            scaleX = s; scaleY = s; alpha = o.coerceIn(0f, 1f); translationY = dy * density; rotationZ = rot
        },
    ) { SfxText(text, if (rarity == "legendary") 30.sp else 34.sp, if (rarity == "epic") Lavender else GoldMid) }
}

/** Lets an sfx word be wider than its card without wrapping. */
private fun Modifier.wrapUnbounded(): Modifier = this.then(Modifier.layoutUnbounded())

private fun Modifier.layoutUnbounded(): Modifier = androidx.compose.ui.layout.layout { measurable, constraints ->
    val p = measurable.measure(constraints.copy(minWidth = 0, maxWidth = androidx.compose.ui.unit.Constraints.Infinity))
    val w = p.width.coerceAtMost(constraints.maxWidth.takeIf { it != androidx.compose.ui.unit.Constraints.Infinity } ?: p.width)
    layout(w, p.height) { p.place((w - p.width) / 2, 0) }
}

@Composable
private fun Footer(
    cards: List<TradingCardData>,
    flippedCount: Int,
    auto: Boolean,
    pityHit: Boolean,
    onFlipAll: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    val all = cards.isNotEmpty() && flippedCount == cards.size
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(600); shown = true }
    AnimatedVisibility(shown, modifier = modifier, enter = fadeIn(tween(400)) + slideInVertically(tween(400)) { it / 2 }) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val news = cards.count { it.new }
            val best = cards.maxOfOrNull { rarityRank(it.rarity) } ?: 0
            Text(
                if (all) {
                    (if (news > 0) "Новых карточек: $news из ${cards.size}" else "Все карточки уже были в коллекции — дубликаты можно обменять на иены") +
                        if (pityHit && best == 3) ". Легендарка по гаранту" else ""
                } else "Нажмите на карточку, чтобы перевернуть",
                color = Color(0xFFCFC8BB), fontSize = 14.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            StageButton(if (all) "Забрать" else "Открыть все", primary = all, enabled = all || !auto, onClick = if (all) onClose else onFlipAll)
        }
    }
}

@Composable
private fun StageButton(text: String, primary: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val alpha by animateFloatAsState(if (enabled) 1f else 0.5f, label = "a")
    Box(
        Modifier.graphicsLayer { this.alpha = alpha }
            .drawBehind { drawRect(CardPaper, Offset(3.dp.toPx(), 3.dp.toPx()), size) }
            .background(if (primary) Color(0xFFE2342A) else Color(0xFF1A1816))
            .border(2.5.dp, CardPaper)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 12.dp),
    ) { Text(text, color = CardPaper, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}
