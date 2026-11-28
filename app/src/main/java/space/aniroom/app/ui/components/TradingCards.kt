package space.aniroom.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import space.aniroom.app.data.Api
import space.aniroom.app.data.TradingCardData
import space.aniroom.app.ui.theme.DisplayFont
import space.aniroom.app.ui.theme.parseColor

// Cards are physical objects: they keep their own ink/paper colours in every theme (cards.css).
val CardInk = Color(0xFF141210)
val CardPaper = Color(0xFFFAF7F0)
val RarityCommon = Color(0xFF141210)
val RarityRare = Color(0xFF2F6FE0)
val RarityEpic = Color(0xFF8A3FFC)
val RarityLegendary = Color(0xFFF2B400)
val GoldLight = Color(0xFFFFF3B8)
val GoldMid = Color(0xFFFFD23A)
private val GoldFoil = listOf(
    Color(0xFFB57A00), Color(0xFFFFD23A), Color(0xFFFFF3B8), Color(0xFFFFC21A),
    Color(0xFFB97F00), Color(0xFFFFE27A), Color(0xFFC48A00),
)
private val Holo = listOf(Color(0xFFFF5FA2), Color(0xFFFFD84D), Color(0xFF5FF2C4), Color(0xFF59B8FF), Color(0xFFB56BFF), Color(0xFFFF5FA2))

val RARITY_ORDER = listOf("legendary", "epic", "rare", "common")
fun rarityRank(r: String) = when (r) { "legendary" -> 3; "epic" -> 2; "rare" -> 1; else -> 0 }
fun rarityStars(r: String) = rarityRank(r) + 1
fun rarityLabel(r: String) = when (r) { "legendary" -> "Легендарная"; "epic" -> "Эпическая"; "rare" -> "Редкая"; else -> "Обычная" }
fun rarityColor(r: String) = when (r) { "legendary" -> RarityLegendary; "epic" -> RarityEpic; "rare" -> RarityRare; else -> RarityCommon }

/** Gold foil brush that slides along the card (legendary frame, stamps). */
fun goldBrush(width: Float, shift: Float): Brush {
    val w = width.coerceAtLeast(1f) * 2.2f
    return Brush.linearGradient(GoldFoil, start = Offset(-w * shift, 0f), end = Offset(w - w * shift, w * 0.45f), tileMode = androidx.compose.ui.graphics.TileMode.Mirror)
}

private val Silhouette = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    0f, 0f, 0f, 0f, 0f,
    0f, 0f, 0f, 0f, 0f,
    0f, 0f, 0f, 0f, 0f,
    0f, 0f, 0f, 0.22f, 0f,
)))

/**
 * One character card: ink frame, full-bleed art, caption plate and rarity stamp.
 * [glare] (0..1, 0..1) moves the foil highlight — the zoom view feeds it from touch / tilt.
 */
@Composable
fun TradingCard(
    card: TradingCardData,
    modifier: Modifier = Modifier,
    locked: Boolean = false,
    showTitle: Boolean = true,
    glare: Offset? = null,
    badge: (@Composable androidx.compose.foundation.layout.BoxScope.() -> Unit)? = null,
) {
    val rarity = if (locked) "locked" else card.rarity
    val legendary = rarity == "legendary"
    val foil = rarity == "epic" || legendary
    val shine = if (legendary || foil) {
        val t = rememberInfiniteTransition(label = "foil")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(if (legendary) 5000 else 4200, easing = LinearEasing), RepeatMode.Restart), label = "slide").value
    } else 0f
    BoxWithConstraints(modifier.aspectRatio(5f / 7f)) {
        val k = (maxWidth / 140.dp).coerceIn(0.6f, 2.6f)
        val outer = RoundedCornerShape(10.dp * k.coerceAtMost(1.4f))
        val inner = RoundedCornerShape(6.dp * k.coerceAtMost(1.4f))
        val inset = (if (legendary) 8.dp else 5.dp) * k.coerceAtMost(1.3f)
        Box(
            Modifier.fillMaxSize()
                .drawBehind {
                    val s = (if (locked) 3.dp else 4.dp).toPx() * k.coerceAtMost(1.3f)
                    drawRoundRect(if (locked) CardInk.copy(alpha = 0.35f) else CardInk, Offset(s, s), size, CornerRadius(10.dp.toPx() * k.coerceAtMost(1.4f)))
                }
                .clip(outer)
                .then(
                    when {
                        legendary -> Modifier.drawBehind { drawRect(goldBrush(size.width, shine)) }
                        locked -> Modifier.background(Color(0xFFE7E0D2))
                        else -> Modifier.background(CardPaper)
                    },
                )
                .then(
                    if (locked) Modifier.drawBehind {
                        drawRoundRect(
                            CardInk.copy(alpha = 0.6f), style = Stroke(3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f))),
                            cornerRadius = CornerRadius(10.dp.toPx() * k.coerceAtMost(1.4f)),
                        )
                    } else Modifier.border(3.dp * k.coerceAtMost(1.2f), CardInk, outer),
                ),
        ) {
            // art
            Box(Modifier.fillMaxSize().padding(inset).clip(inner).background(Color(0xFFE7E0D2))) {
                Halftone(Modifier.fillMaxSize(), alpha = 0.08f)
                val image = Api.media(card.image)
                if (image != null) AsyncImage(
                    model = image, contentDescription = null, contentScale = ContentScale.Crop,
                    alignment = BiasAlignment(0f, -0.64f),
                    colorFilter = if (locked) Silhouette else null,
                    modifier = Modifier.fillMaxSize(),
                )
                if (locked) Text(
                    "?", fontFamily = DisplayFont, fontSize = (54 * k).sp, color = CardInk.copy(alpha = 0.5f),
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            // inner frame in the rarity colour
            Box(
                Modifier.fillMaxSize().padding(if (legendary) 6.dp * k.coerceAtMost(1.3f) else inset)
                    .border(
                        if (legendary) 2.dp * k.coerceAtMost(1.3f) else 3.dp * k.coerceAtMost(1.2f),
                        when (rarity) { "locked" -> Color(0xFFB9B1A2); "legendary" -> GoldLight; else -> rarityColor(rarity) },
                        inner,
                    ),
            )
            // foil glare (epic & legendary)
            if (foil) Canvas(Modifier.fillMaxSize().padding(inset).clip(inner).graphicsLayer { alpha = if (glare != null) 0.75f else 0.4f }) {
                val g = glare ?: Offset(0.3f + 0.4f * shine, 0.2f + 0.2f * shine)
                val c = Offset(size.width * g.x, size.height * g.y)
                if (legendary) {
                    drawRect(Brush.sweepGradient(Holo, center = c), alpha = 0.22f, blendMode = BlendMode.Overlay)
                }
                drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.7f), Color.Transparent), center = c, radius = size.width * 0.55f), blendMode = BlendMode.Screen)
                // diagonal sheen band sweeping across
                val band = size.width * 0.35f
                val x = -band + (size.width + band * 2) * shine
                rotate(25f, Offset(x, size.height / 2)) {
                    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.32f), Color.Transparent), startX = x - band / 2, endX = x + band / 2), Offset(x - band / 2, -size.height), Size(band, size.height * 3))
                }
            }
            // rarity stamp
            val stampShape = RoundedCornerShape(2.dp)
            Box(
                Modifier.align(Alignment.TopStart).padding(11.dp * k.coerceAtMost(1.3f))
                    .graphicsLayer { rotationZ = -6f }
                    .drawBehind { drawRect(CardInk, Offset(1.5.dp.toPx(), 1.5.dp.toPx()), size) }
                    .then(
                        when (rarity) {
                            "legendary" -> Modifier.drawBehind { drawRect(goldBrush(size.width * 3, shine)) }
                            "locked" -> Modifier.background(Color(0xFFB9B1A2))
                            else -> Modifier.background(rarityColor(rarity))
                        },
                    )
                    .border(2.dp, CardInk, stampShape)
                    .padding(horizontal = 5.dp * k.coerceAtMost(1.3f), vertical = 3.dp * k.coerceAtMost(1.3f)),
            ) {
                Text(
                    "★".repeat(rarityStars(card.rarity)), fontSize = (9 * k).sp, lineHeight = (10 * k).sp, letterSpacing = 1.sp,
                    color = if (legendary) CardInk else Color.White,
                )
            }
            if (!locked && card.count > 1) Box(
                Modifier.align(Alignment.TopEnd).padding(11.dp * k.coerceAtMost(1.3f)).background(CardPaper).border(2.dp, CardInk)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) { Text("×${card.count}", color = CardInk, fontWeight = FontWeight.Bold, fontSize = (11 * k.coerceAtMost(1.4f)).sp) }
            // caption plate
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .padding(horizontal = (if (k < 0.85f) 7.dp else 11.dp) * k.coerceAtMost(1.3f), vertical = (if (k < 0.85f) 7.dp else 11.dp) * k.coerceAtMost(1.3f))
                    .drawBehind {
                        if (!locked) drawRect(CardInk, Offset(2.dp.toPx(), 2.dp.toPx()), size)
                        when (rarity) {
                            "legendary" -> drawRect(Brush.verticalGradient(listOf(Color(0xFFFFFAF0), Color(0xFFFFF1C4))))
                            "locked" -> drawRect(Color(0xFFF1ECE1))
                            else -> drawRect(CardPaper)
                        }
                        if (rarity == "epic") {
                            var x = -size.height
                            while (x < size.width) {
                                drawLine(RarityEpic.copy(alpha = 0.14f), Offset(x, size.height), Offset(x + size.height, 0f), 2.dp.toPx())
                                x += 7.dp.toPx()
                            }
                        }
                        if (rarity == "rare") drawRect(RarityRare, Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx()))
                    }
                    .border(2.dp, if (locked) CardInk.copy(alpha = 0.4f) else CardInk)
                    .padding(horizontal = 7.dp * k.coerceAtMost(1.4f), vertical = 5.dp * k.coerceAtMost(1.4f)),
            ) {
                Text(
                    if (locked) "???" else card.name, color = if (locked) Color(0xFF8B8478) else CardInk, fontWeight = FontWeight.Bold,
                    fontSize = (12.5f * k).sp, lineHeight = (14 * k).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (showTitle && !card.title.isNullOrBlank() && k >= 0.85f) Text(
                    card.title, color = Color(0xFF6E675C), fontSize = (10 * k).sp, lineHeight = (12 * k).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        badge?.invoke(this)
    }
}

/** «Новая» sticker for freshly pulled cards. */
@Composable
fun NewCardBadge(modifier: Modifier = Modifier) {
    Box(
        modifier.offset(x = 4.dp, y = 30.dp).graphicsLayer { rotationZ = 8f }
            .drawBehind { drawRect(CardInk, Offset(2.dp.toPx(), 2.dp.toPx()), size) }
            .background(Color(0xFFE2342A)).border(2.5.dp, CardInk).padding(horizontal = 8.dp, vertical = 4.dp),
    ) { Text("НОВАЯ", fontFamily = DisplayFont, fontSize = 10.sp, color = Color.White) }
}

/** The back every card shares while face-down: accent screentone, rays and the AniRoom mark. */
@Composable
fun CardBack(accent: String?, modifier: Modifier = Modifier) {
    val color = parseColor(accent, Color(0xFFE2342A))
    BoxWithConstraints(modifier.aspectRatio(5f / 7f)) {
        val k = (maxWidth / 140.dp).coerceIn(0.6f, 2.4f)
        val shape = RoundedCornerShape(10.dp)
        Box(
            Modifier.fillMaxSize()
                .drawBehind { drawRoundRect(CardInk, Offset(4.dp.toPx(), 4.dp.toPx()), size, CornerRadius(10.dp.toPx())) }
                .clip(shape).background(color)
                .drawBehind {
                    val c = center
                    val far = size.maxDimension
                    for (i in 0 until 26) rotate(i * 360f / 26f, c) {
                        drawRect(Color.White.copy(alpha = 0.16f), Offset(c.x, c.y - far * 0.025f), Size(far, far * 0.05f))
                    }
                    val step = 8.dp.toPx()
                    var y = 0f
                    while (y < size.height) {
                        var x = 0f
                        while (x < size.width) { drawCircle(CardInk.copy(alpha = 0.25f), 1.2.dp.toPx(), Offset(x, y)); x += step }
                        y += step
                    }
                }
                .border(3.dp, CardInk, shape)
                .padding(5.dp)
                .border(3.dp, CardPaper, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.graphicsLayer { rotationZ = -8f }
                    .drawBehind { drawRect(CardInk, Offset(3.dp.toPx(), 3.dp.toPx()), size) }
                    .background(CardPaper).border(3.dp, CardInk)
                    .padding(horizontal = 10.dp * k, vertical = 8.dp * k),
            ) {
                Text("Ani\nRoom", fontFamily = DisplayFont, fontSize = (15 * k).sp, lineHeight = (16 * k).sp, color = CardInk, textAlign = TextAlign.Center)
            }
        }
    }
}

/** ¥ balance chip; [big] for page headers. */
@Composable
fun YenChip(value: Int, modifier: Modifier = Modifier, big: Boolean = false) {
    val m = space.aniroom.app.ui.theme.Manga.colors
    Box(
        modifier.graphicsLayer { if (big) rotationZ = 1.5f }
            .drawBehind { val s = (if (big) 3 else 2).dp.toPx(); drawRect(m.ink, Offset(s, s), size) }
            .background(m.yellow).border(2.dp, m.ink)
            .padding(horizontal = if (big) 12.dp else 8.dp, vertical = if (big) 5.dp else 2.dp),
    ) {
        Text(
            buildYen(value), color = m.onYellow, fontWeight = FontWeight.Bold, fontSize = if (big) 19.sp else 13.sp,
        )
    }
}

private fun buildYen(value: Int) = "¥ " + java.text.NumberFormat.getIntegerInstance(java.util.Locale("ru")).format(value)

/** Glow ring around a face-down card that hints at a rare pull (cards.css box-shadow glow). */
fun Modifier.cardGlow(color: Color, strength: Float, radius: Dp = 10.dp): Modifier = drawWithContent {
    if (strength > 0f) {
        val r = radius.toPx()
        for (i in 8 downTo 1) {
            val grow = i * 3.2.dp.toPx() * strength
            drawRoundRect(
                color.copy(alpha = (0.09f * strength * (9 - i) / 8f).coerceIn(0f, 1f)),
                topLeft = Offset(-grow, -grow), size = Size(size.width + grow * 2, size.height + grow * 2),
                cornerRadius = CornerRadius(r + grow),
            )
        }
        drawRoundRect(color, Offset(-3.dp.toPx(), -3.dp.toPx()), Size(size.width + 6.dp.toPx(), size.height + 6.dp.toPx()), CornerRadius(r + 3.dp.toPx()), alpha = strength.coerceIn(0f, 1f))
    }
    drawContent()
}
