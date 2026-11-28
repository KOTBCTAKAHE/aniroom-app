package space.aniroom.app.ui.screens

import android.content.Context
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import space.aniroom.app.data.Api
import space.aniroom.app.data.CardTitleSet
import space.aniroom.app.data.CardTitleTile
import space.aniroom.app.data.CardsCatalog
import space.aniroom.app.data.PackResult
import space.aniroom.app.data.TradingCardData
import space.aniroom.app.data.UserHub
import space.aniroom.app.data.api
import space.aniroom.app.data.obj
import space.aniroom.app.ui.components.ButtonKind
import space.aniroom.app.ui.components.CardInk
import space.aniroom.app.ui.components.CardPaper
import space.aniroom.app.ui.components.Halftone
import space.aniroom.app.ui.components.MangaButton
import space.aniroom.app.ui.components.MangaPanel
import space.aniroom.app.ui.components.RARITY_ORDER
import space.aniroom.app.ui.components.RoundIcon
import space.aniroom.app.ui.components.SelectChip
import space.aniroom.app.ui.components.SkeletonBox
import space.aniroom.app.ui.components.TradingCard
import space.aniroom.app.ui.components.YenChip
import space.aniroom.app.ui.components.goldBrush
import space.aniroom.app.ui.components.rarityColor
import space.aniroom.app.ui.components.rarityLabel
import space.aniroom.app.ui.theme.DisplayFont
import space.aniroom.app.ui.theme.Kicker
import space.aniroom.app.ui.theme.Manga
import space.aniroom.app.ui.theme.parseColor
import space.aniroom.app.util.Sounds
import java.time.Instant

// ------------------------------------------------------------------------------------ state

data class Opening(val pack: PackInfo, val result: PackResult? = null, val error: String? = null)

class CardsViewModel : ViewModel() {
    val catalog = MutableStateFlow<CardsCatalog?>(null)
    val loadError = MutableStateFlow<String?>(null)
    val notice = MutableStateFlow<String?>(null)
    val opening = MutableStateFlow<Opening?>(null)
    val sets = MutableStateFlow<Map<String, CardTitleSet>>(emptyMap())
    val collection = MutableStateFlow<List<TradingCardData>?>(null)
    val showcase = MutableStateFlow<List<Int>>(emptyList())
    val busy = MutableStateFlow(false)
    val filter = MutableStateFlow<String?>(null)
    private var welcomed = false

    init {
        load()
        viewModelScope.launch {
            // Titles still syncing from Shikimori: look again shortly.
            while (true) {
                delay(15_000)
                if (catalog.value?.titles?.any { !it.ready } == true) load()
            }
        }
    }

    fun load() = viewModelScope.launch {
        api { cardsCatalog() }
            .onSuccess { data ->
                catalog.value = data
                loadError.value = null
                if (data.welcomeBonus > 0 && !welcomed) {
                    welcomed = true
                    val packs = if (data.packPrice > 0) data.welcomeBonus / data.packPrice else 0
                    showNotice("Подарок для старта: ${data.welcomeBonus} ¥ — хватит на $packs ${plural(packs, "пак", "пака", "паков")}")
                }
                syncYen(data.yen, local = false)
            }
            .onFailure { loadError.value = it.message ?: "Не получилось. Попробуйте ещё раз" }
    }

    fun loadTitle(id: String, force: Boolean = false) {
        if (!force && sets.value.containsKey(id)) return
        viewModelScope.launch { api { cardsTitle(id) }.onSuccess { set -> sets.update { it + (id to set) } } }
    }

    fun loadCollection() = viewModelScope.launch {
        api { myCards() }
            .onSuccess { data -> collection.value = data.cards; showcase.value = data.showcase.map { it.id } }
            .onFailure { if (collection.value == null) collection.value = emptyList() }
    }

    fun openPack(title: CardTitleTile?) {
        val pack = if (title != null) PackInfo(title.name, title.poster, title.accent)
        else PackInfo("Случайные персонажи", null, "#e2342a", daily = true)
        opening.value = Opening(pack)
        viewModelScope.launch {
            api { openPack(if (title != null) obj("title_id" to title.id) else obj("daily" to true)) }
                .onSuccess { result ->
                    opening.update { it?.copy(result = result) }
                    syncYen(result.yen)
                }
                .onFailure { e -> opening.update { it?.copy(error = e.message ?: "Не получилось открыть пак") } }
        }
    }

    fun closeOpening() {
        opening.value = null
        sets.value = emptyMap()
        collection.value = null
        load()
    }

    fun dust() {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            api { dustDuplicates(obj("title_id" to null)) }
                .onSuccess { r ->
                    syncYen(r.yen)
                    Sounds.play("rare", "rare")
                    Sounds.stamp("rare")
                    showNotice("Обменяли ${r.removed} ${plural(r.removed, "дубликат", "дубликата", "дубликатов")} на ${r.gained} ¥")
                    loadCollection().join()
                }
                .onFailure { showNotice(it.message ?: "Не получилось") }
            busy.value = false
        }
    }

    fun toggleShowcase(card: TradingCardData) {
        val current = showcase.value
        val next = if (card.id in current) current - card.id else (current + card.id).takeLast(3)
        showcase.value = next
        viewModelScope.launch {
            api { setCardShowcase(obj("card_ids" to JsonArray(next.map { JsonPrimitive(it) }))) }
                .onFailure { showNotice(it.message ?: "Не получилось"); loadCollection() }
        }
    }

    private fun showNotice(text: String) {
        notice.value = text
        viewModelScope.launch { delay(6000); if (notice.value == text) notice.value = null }
    }

    fun dismissNotice() { notice.value = null }

    private fun syncYen(yen: Int, local: Boolean = true) {
        if (local) catalog.update { it?.copy(yen = yen) }
        UserHub.game.value?.let { if (it.yen != yen) UserHub.setGame(it.copy(yen = yen)) }
    }
}

private fun plural(n: Int, one: String, few: String, many: String): String {
    val m10 = n % 10
    val m100 = n % 100
    return when {
        m10 == 1 && m100 != 11 -> one
        m10 in 2..4 && m100 !in 12..14 -> few
        else -> many
    }
}

private fun untilText(iso: String?): String {
    val at = iso?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() ?: runCatching { java.time.OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }
        ?: return "скоро"
    val ms = at - System.currentTimeMillis()
    if (ms <= 0) return "уже доступен"
    val hours = ms / 3_600_000
    val minutes = ((ms % 3_600_000) + 59_999) / 60_000
    return if (hours > 0) "через $hours ч $minutes мин" else "через $minutes мин"
}

// ------------------------------------------------------------------------------------ screen

/**
 * Character cards — the site's /cards page: a pack per anime for in-game yen, a free daily
 * pack, the pity meter, the album of every title and the collection with duplicates → yen
 * and up to three favourites for the profile.
 */
@Composable
fun CardsScreen(onBack: () -> Unit, initialTab: String? = null) {
    val vm: CardsViewModel = viewModel()
    val m = Manga.colors
    val catalog by vm.catalog.collectAsState()
    val loadError by vm.loadError.collectAsState()
    val notice by vm.notice.collectAsState()
    val opening by vm.opening.collectAsState()
    val sets by vm.sets.collectAsState()
    val myCards by vm.collection.collectAsState()
    val showcase by vm.showcase.collectAsState()
    val filter by vm.filter.collectAsState()
    val game by UserHub.game.collectAsState()
    var tab by rememberSaveable { mutableStateOf(if (initialTab == "collection") 1 else 0) }
    var titleId by rememberSaveable { mutableStateOf<String?>(null) }
    var zoom by remember { mutableStateOf<TradingCardData?>(null) }
    val selected = catalog?.titles?.firstOrNull { it.id == titleId }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val wide = LocalConfiguration.current.screenWidthDp >= 600

    BackHandler(titleId != null && opening == null && zoom == null) { titleId = null }

    val yen by animateIntAsState(catalog?.yen ?: game?.yen ?: 0, tween(700), label = "yen")
    val albumMode = selected != null || tab == 1
    val cols = when {
        albumMode && (landscape || wide) -> 6
        albumMode -> 3
        landscape || wide -> 4
        else -> 2
    }
    val grid = rememberLazyGridState()
    LaunchedEffect(titleId, tab) { grid.scrollToItem(0) }

    Box(Modifier.fillMaxSize().background(m.paper)) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            state = grid,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(if (albumMode) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (albumMode) 14.dp else 20.dp),
        ) {
            val full: (androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan) = { GridItemSpan(maxLineSpan) }
            item(span = full, key = "top") {
                Row(Modifier.statusBarsPadding().padding(top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Назад", { if (titleId != null) titleId = null else onBack() })
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Карточки", fontFamily = DisplayFont, fontSize = 26.sp, color = m.ink,
                        modifier = Modifier.weight(1f).graphicsLayer { rotationZ = -1f },
                    )
                    YenChip(yen, big = true)
                }
            }
            item(span = full, key = "notice") {
                AnimatedVisibility(notice != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    MangaPanel(Modifier.fillMaxWidth(), color = m.yellow, radius = 10.dp, shadow = 3.dp) {
                        Halftone(Modifier.matchParentSize(), alpha = 0.1f)
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CardGiftcard, null, tint = m.onYellow, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(notice.orEmpty(), color = m.onYellow, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Icon(Icons.Rounded.Close, "Скрыть", tint = m.onYellow, modifier = Modifier.size(26.dp).clip(CircleShape).clickable { vm.dismissNotice() }.padding(5.dp))
                        }
                    }
                }
            }
            if (loadError != null && catalog == null) item(span = full, key = "error") {
                MangaPanel(Modifier.fillMaxWidth(), color = m.paper2, shadow = 3.dp) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(loadError.orEmpty(), color = m.red, modifier = Modifier.weight(1f))
                        MangaButton("Повторить", { vm.load() }, kind = ButtonKind.PAPER, compact = true)
                    }
                }
            }
            val c = catalog
            if (c == null) {
                if (loadError == null) {
                    item(span = full, key = "loading") {
                        Text("Раскладываем карточки…", color = m.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
                    }
                    items(cols * 2, key = { "sk$it" }) { SkeletonBox(Modifier.fillMaxWidth().aspectRatio(5f / 7f)) }
                }
            } else if (selected != null) {
                titleView(vm, selected, c, sets[selected.id], full) { zoom = it }
            } else {
                item(span = full, key = "status") { StatusBlock(c, wide || landscape) { vm.openPack(null) } }
                item(span = full, key = "tabs") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip("Паки", tab == 0, { tab = 0 })
                        SelectChip("Моя коллекция", tab == 1, { tab = 1 })
                    }
                }
                if (tab == 0) {
                    items(c.titles, key = { "p" + it.id }) { title ->
                        PackTile(title, c.packPrice, Modifier.animateItem()) { titleId = title.id; vm.loadTitle(title.id) }
                    }
                } else collection(vm, c, myCards, showcase, filter, full) { zoom = it }
            }
        }

        opening?.let { o ->
            PackOpening(o.pack, o.result, o.error, onClose = { vm.closeOpening() }, onZoom = { zoom = it })
        }
        zoom?.let { card -> CardZoom(card) { zoom = null } }
    }
}

// ------------------------------------------------------------------------------------ status

@Composable
private fun StatusBlock(c: CardsCatalog, wide: Boolean, onDaily: () -> Unit) {
    val m = Manga.colors
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    val daily: @Composable (Modifier) -> Unit = { mod ->
        MangaPanel(mod, color = m.paper2, radius = 4.dp, shadow = 3.dp, border = 2.5.dp) {
            if (c.daily.available) Halftone(Modifier.matchParentSize(), alpha = 0.07f)
            Row(Modifier.drawBehind { if (c.daily.available) drawRect(m.red, size = Size(7.dp.toPx(), size.height)) }.padding(start = if (c.daily.available) 20.dp else 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Ежедневный пак", fontFamily = DisplayFont, fontSize = 13.sp, color = m.ink)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (c.daily.available) "${c.daily.size} ${plural(c.daily.size, "случайная карточка", "случайные карточки", "случайных карточек")} бесплатно"
                        else "Следующий ${remember(now) { untilText(c.daily.nextAt) }}",
                        color = m.muted, fontSize = 13.sp,
                    )
                }
                Spacer(Modifier.width(10.dp))
                MangaButton(if (c.daily.available) "Открыть" else "Открыт", onDaily, kind = ButtonKind.RED, enabled = c.daily.available, compact = true)
            }
        }
    }
    val pity: @Composable (Modifier) -> Unit = { mod ->
        val left = c.pity.max - c.pity.current
        val fill by animateFloatAsState(if (c.pity.max > 0) c.pity.current / c.pity.max.toFloat() else 0f, tween(800), label = "pity")
        MangaPanel(mod, color = m.paper2, radius = 4.dp, shadow = 3.dp, border = 2.5.dp) {
            Column(Modifier.padding(12.dp)) {
                Text("Гарант легендарки", fontFamily = DisplayFont, fontSize = 12.sp, color = m.ink)
                Spacer(Modifier.height(3.dp))
                Text(
                    if (left > 1) "Ещё $left ${plural(left, "пак", "пака", "паков")} без легендарки — и она выпадет точно" else "Следующий пак — с легендаркой",
                    color = m.muted, fontSize = 12.sp, lineHeight = 16.sp,
                )
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(10.dp).background(m.paper).border(2.dp, m.ink)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(fill.coerceIn(0f, 1f)).padding(2.dp).drawBehind { drawRect(goldBrush(size.width + 200f, 0.3f)) })
                }
            }
        }
    }
    val owned: @Composable (Modifier) -> Unit = { mod ->
        MangaPanel(mod, color = m.paper2, radius = 4.dp, shadow = 3.dp, border = 2.5.dp) {
            Column(Modifier.padding(12.dp)) {
                Text("Коллекция", fontFamily = DisplayFont, fontSize = 12.sp, color = m.ink)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${c.ownedTotal}", fontFamily = DisplayFont, fontSize = 26.sp, color = m.ink)
                    Text("  из ${if (c.cardsTotal > 0) c.cardsTotal else "…"}", color = m.ink, fontSize = 13.sp, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
        }
    }
    if (wide) {
        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            daily(Modifier.weight(1.4f).fillMaxHeight())
            pity(Modifier.weight(1f).fillMaxHeight())
            owned(Modifier.weight(0.7f).fillMaxHeight())
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            daily(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pity(Modifier.weight(1.3f).fillMaxHeight())
                owned(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

// ------------------------------------------------------------------------------------ packs

private val Grayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
private fun PackTile(title: CardTitleTile, price: Int, modifier: Modifier, onOpen: () -> Unit) {
    val m = Manga.colors
    val accent = parseColor(title.accent, m.red)
    val done = title.cardsTotal > 0 && title.owned >= title.cardsTotal
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lift by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium), label = "lift")
    val tilt = if (title.id.hashCode() % 2 == 0) -1f else 1f
    Column(
        modifier
            .graphicsLayer { translationY = -4.dp.toPx() * lift; rotationZ = tilt * lift; alpha = if (title.ready) 1f else 0.85f }
            .clickable(interaction, indication = null, enabled = title.ready) { Sounds.stamp("common"); onOpen() },
    ) {
        Box {
            Box(
                Modifier.fillMaxWidth().aspectRatio(5f / 7f)
                    .drawBehind { drawRect(m.ink, Offset(5.dp.toPx(), 5.dp.toPx()), size) }
                    .background(accent).border(2.5.dp, m.ink),
            ) {
                val poster = Api.media(title.poster)
                if (poster != null) AsyncImage(
                    poster, null, contentScale = ContentScale.Crop, colorFilter = if (title.ready) null else Grayscale,
                    modifier = Modifier.fillMaxSize().padding(2.5.dp).graphicsLayer { alpha = if (title.ready) 1f else 0.5f },
                ) else Halftone(Modifier.fillMaxSize(), alpha = 0.18f)
                Crimp(accent, Modifier.align(Alignment.TopCenter), top = true)
                Crimp(accent, Modifier.align(Alignment.BottomCenter), top = false)
                if (done) Box(
                    Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 18.dp).graphicsLayer { rotationZ = -10f }
                        .background(Color.White.copy(alpha = 0.85f)).border(2.5.dp, m.red).padding(horizontal = 8.dp, vertical = 3.dp),
                ) { Text("Собрано", fontFamily = DisplayFont, fontSize = 12.sp, color = m.red) }
            }
            if (title.ready && !done) Box(
                Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-9).dp).graphicsLayer { rotationZ = 6f }
                    .drawBehind { drawRect(m.ink, Offset(2.dp.toPx(), 2.dp.toPx()), size) }
                    .background(m.yellow).border(2.dp, m.ink).padding(horizontal = 8.dp, vertical = 4.dp),
            ) { Text("$price ¥", fontFamily = DisplayFont, fontSize = 11.sp, color = m.onYellow) }
        }
        Spacer(Modifier.height(10.dp))
        Text(title.name, color = m.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        if (title.ready) {
            val fill = if (title.cardsTotal > 0) title.owned / title.cardsTotal.toFloat() else 0f
            Box(Modifier.fillMaxWidth().height(6.dp).background(m.paper2).border(1.5.dp, m.ink)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fill.coerceIn(0f, 1f)).background(accent))
            }
            Spacer(Modifier.height(5.dp))
            Text(if (done) "Собрана целиком" else "${title.owned} из ${title.cardsTotal}", color = m.muted, fontSize = 12.sp)
        } else Text("Загружаем персонажей…", color = m.muted, fontSize = 12.sp)
    }
}

/** Crimped foil edge of a booster: a zig-zag in a darker pack colour. */
@Composable
private fun Crimp(accent: Color, modifier: Modifier, top: Boolean) {
    val dark = lerp(accent, Color.Black, 0.3f)
    Canvas(modifier.fillMaxWidth().height(11.dp)) {
        val step = 11.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawPath(Path().apply {
                if (top) { moveTo(x, 0f); lineTo(x + step / 2, size.height); lineTo(x + step, 0f) }
                else { moveTo(x, size.height); lineTo(x + step / 2, 0f); lineTo(x + step, size.height) }
                close()
            }, dark)
            x += step
        }
    }
}

// ------------------------------------------------------------------------------------ title

@OptIn(ExperimentalLayoutApi::class)
private fun androidx.compose.foundation.lazy.grid.LazyGridScope.titleView(
    vm: CardsViewModel,
    title: CardTitleTile,
    c: CardsCatalog,
    set: CardTitleSet?,
    full: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan,
    onZoom: (TradingCardData) -> Unit,
) {
    item(span = full, key = "hero-${title.id}") {
        val m = Manga.colors
        val accent = parseColor(title.accent, m.red)
        val enter = remember { Animatable(0f) }
        LaunchedEffect(title.id) { enter.animateTo(1f, tween(520, easing = CubicBezierEasing(0.2f, 1.4f, 0.4f, 1f))) }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.width(118.dp).aspectRatio(5f / 7f)
                    .graphicsLayer { rotationZ = -3f - (1f - enter.value) * 10f; translationY = (1f - enter.value) * 40.dp.toPx(); alpha = enter.value.coerceIn(0f, 1f) }
                    .drawBehind { drawRect(m.ink, Offset(6.dp.toPx(), 6.dp.toPx()), size) }
                    .background(accent).border(2.5.dp, m.ink),
            ) {
                Api.media(title.poster)?.let { AsyncImage(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().padding(2.5.dp)) }
                Crimp(accent, Modifier.align(Alignment.TopCenter), top = true)
                Crimp(accent, Modifier.align(Alignment.BottomCenter), top = false)
            }
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f)) {
                Text(title.name, fontFamily = DisplayFont, fontSize = 18.sp, lineHeight = 22.sp, color = m.ink)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${c.packSize} карточек в паке, минимум одна редкая или лучше. Собрано ${title.owned} из ${title.cardsTotal}.",
                    color = m.muted, fontSize = 13.sp, lineHeight = 18.sp,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RARITY_ORDER.forEach { r -> title.byRarity[r]?.takeIf { it > 0 }?.let { RarityChip("${rarityLabel(r)}: $it", r) } }
                }
            }
        }
    }
    item(span = full, key = "buy-${title.id}") {
        val m = Manga.colors
        val canBuy = c.yen >= c.packPrice
        Column {
            MangaButton("Открыть пак за ${c.packPrice} ¥", { vm.openPack(title) }, Modifier.fillMaxWidth(), enabled = canBuy)
            if (!canBuy) Text(
                "Не хватает ${c.packPrice - c.yen} ¥. Иены приходят вместе с опытом: досматривайте серии, выполняйте квесты и держите серию дней.",
                color = m.muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 10.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text("АЛЬБОМ", style = Kicker, color = m.red, fontSize = 14.sp)
        }
    }
    item(span = full, key = "album-load-${title.id}") {
        LaunchedEffect(title.id) { vm.loadTitle(title.id) }
        if (set == null) Text("Листаем альбом…", color = Manga.colors.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(16.dp))
    }
    if (set == null) return
    items(set.cards, key = { "a" + it.id }) { card ->
        val owned = card.count > 0
        TradingCard(
            card, Modifier.fillMaxWidth().animateItem().clickable(enabled = owned) { onZoom(card) },
            locked = !owned, showTitle = false,
        )
    }
}

@Composable
private fun RarityChip(text: String, rarity: String, selected: Boolean = false, onClick: (() -> Unit)? = null) {
    val m = Manga.colors
    Row(
        Modifier.background(if (selected) m.ink else m.paper2).border(1.5.dp, m.ink)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rarity.isNotEmpty()) {
            Box(
                Modifier.size(9.dp).border(1.5.dp, if (selected) m.paper else m.ink)
                    .then(if (rarity == "legendary") Modifier.drawBehind { drawRect(goldBrush(60f, 0.3f)) } else Modifier.background(rarityColor(rarity))),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = if (selected) m.paper else m.ink, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
    }
}

// ------------------------------------------------------------------------------------ collection

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.collection(
    vm: CardsViewModel,
    c: CardsCatalog,
    cards: List<TradingCardData>?,
    showcase: List<Int>,
    filter: String?,
    full: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan,
    onZoom: (TradingCardData) -> Unit,
) {
    item(span = full, key = "col-load") { LaunchedEffect(Unit) { if (vm.collection.value == null) vm.loadCollection() } }
    if (cards == null) {
        item(span = full, key = "col-wait") { Text("Достаём коллекцию…", color = Manga.colors.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(16.dp)) }
        return
    }
    if (cards.isEmpty()) {
        item(span = full, key = "col-empty") {
            Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                SfxText("Пусто!", 34.sp, Manga.colors.yellow)
                Spacer(Modifier.height(10.dp))
                Text("Откройте первый пак — карточки появятся здесь.", color = Manga.colors.muted)
            }
        }
        return
    }
    item(span = full, key = "col-tools") { CollectionTools(vm, cards) }
    val shown = cards.filter { filter == null || it.rarity == filter }
    items(shown, key = { "c" + it.id }) { card ->
        val starred = card.id in showcase
        val pop by animateFloatAsState(if (starred) 1f else 0f, spring(dampingRatio = 0.35f), label = "star")
        Box(Modifier.animateItem()) {
            TradingCard(card, Modifier.fillMaxWidth().clickable { onZoom(card) }, showTitle = false)
            val m = Manga.colors
            Box(
                Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 6.dp).zIndex(3f).size(30.dp)
                    .graphicsLayer { val s = 1f + 0.25f * pop * (1f - pop) * 4f; scaleX = s; scaleY = s }
                    .drawBehind { drawCircle(m.ink, radius = size.minDimension / 2, center = center + Offset(2.dp.toPx(), 2.dp.toPx())) }
                    .clip(CircleShape).background(if (starred) m.yellow else m.paper2).border(2.dp, m.ink, CircleShape)
                    .clickable { Sounds.stamp("common"); vm.toggleShowcase(card) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (starred) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (starred) "Убрать с витрины" else "Поставить на витрину", tint = if (starred) m.onYellow else m.muted, modifier = Modifier.size(16.dp))
            }
        }
    }
    item(span = full, key = "col-total") {
        Text("Всего в игре ${c.cardsTotal} карточек из ${c.titles.size} тайтлов.", color = Manga.colors.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun CollectionTools(vm: CardsViewModel, cards: List<TradingCardData>) {
    val m = Manga.colors
    val filter by vm.filter.collectAsState()
    val busy by vm.busy.collectAsState()
    val dustGain = cards.sumOf { (it.count - 1).coerceAtLeast(0) * it.dust }
    Column {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RarityChip("Все ${cards.size}", "", selected = filter == null) { vm.filter.value = null }
            RARITY_ORDER.forEach { r ->
                RarityChip("${rarityLabel(r)} ${cards.count { it.rarity == r }}", r, selected = filter == r) { vm.filter.value = r }
            }
        }
        Spacer(Modifier.height(10.dp))
        MangaButton(
            if (dustGain > 0) "Обменять дубликаты на $dustGain ¥" else "Дубликатов нет", { vm.dust() },
            Modifier.fillMaxWidth(), kind = ButtonKind.PAPER, icon = Icons.Rounded.AutoAwesome, enabled = dustGain > 0, loading = busy, compact = true,
        )
        Text(
            "Звёздочкой отмечены карточки на витрине профиля — их видно друзьям. Можно выбрать до трёх.",
            color = m.muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
        )
    }
}

// ------------------------------------------------------------------------------------ zoom

/**
 * A card up close. It tilts toward your finger (the site follows the mouse) and — the phone
 * bonus — with the phone itself, so the foil glare slides as you turn it in your hand.
 */
@Composable
fun CardZoom(card: TradingCardData, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val m = Manga.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rx = remember { Animatable(0f) }
    val ry = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }
    var glare by remember { mutableStateOf<Offset?>(null) }
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (card.rarity == "legendary" || card.rarity == "epic") Sounds.stamp(if (card.rarity == "legendary") "legendary" else "rare")
        enter.animateTo(1f, tween(480, easing = CubicBezierEasing(0.2f, 1.4f, 0.4f, 1f)))
    }
    // Gravity tilt: the card leans as the phone does.
    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var baseX = Float.NaN
        var baseY = Float.NaN
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                if (dragging) return
                val x = e.values[0]
                val y = e.values[1]
                if (baseX.isNaN()) { baseX = x; baseY = y }
                // slowly follow the way the phone is held so only movement tilts the card
                baseX += (x - baseX) * 0.01f
                baseY += (y - baseY) * 0.01f
                val tY = ((baseX - x) * 4f).coerceIn(-16f, 16f)
                val tX = ((y - baseY) * 4f).coerceIn(-12f, 12f)
                scope.launch { ry.snapTo(ry.value + (tY - ry.value) * 0.25f) }
                scope.launch { rx.snapTo(rx.value + (tX - rx.value) * 0.25f) }
                glare = Offset((0.5f + tY / 36f).coerceIn(0f, 1f), (0.4f - tX / 30f).coerceIn(0f, 1f))
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (sensor != null) sm?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm?.unregisterListener(listener) }
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f * enter.value.coerceIn(0f, 1f)))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), contentAlignment = Alignment.Center) {
            val landscape = maxWidth > maxHeight
            val w = min(min(maxWidth * 0.78f, 340.dp), (maxHeight - if (landscape) 40.dp else 150.dp) * (5f / 7f))
            val content: @Composable () -> Unit = {
                Box(
                    Modifier.width(w)
                        .graphicsLayer {
                            val e = enter.value
                            cameraDistance = 16f * density
                            rotationX = rx.value
                            rotationY = ry.value + (1f - e) * -40f
                            scaleX = 0.7f + 0.3f * e; scaleY = scaleX
                            alpha = e.coerceIn(0f, 1f)
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { dragging = true },
                                onDragEnd = {
                                    dragging = false
                                    scope.launch { rx.animateTo(0f, spring(dampingRatio = 0.4f)) }
                                    scope.launch { ry.animateTo(0f, spring(dampingRatio = 0.4f)) }
                                },
                                onDragCancel = { dragging = false },
                            ) { change, _ ->
                                val p = change.position
                                val x = (p.x / size.width).coerceIn(0f, 1f)
                                val y = (p.y / size.height).coerceIn(0f, 1f)
                                scope.launch { rx.snapTo((0.5f - y) * 14f) }
                                scope.launch { ry.snapTo((x - 0.5f) * 18f) }
                                glare = Offset(x, y)
                            }
                        }
                        .clickable(remember { MutableInteractionSource() }, indication = null) { },
                ) { TradingCard(card, Modifier.fillMaxWidth(), glare = glare) }
            }
            val meta: @Composable () -> Unit = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        rarityLabel(card.rarity) + (if (card.role == "main") ", главный герой" else "") + (if (card.count > 1) ". Копий: ${card.count}" else ""),
                        color = m.ink, fontSize = 13.sp,
                        modifier = Modifier.background(m.paper2).border(2.dp, m.ink).padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                    if (card.nameEn.isNotBlank() && card.nameEn != card.name) Text(card.nameEn, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    Spacer(Modifier.height(12.dp))
                    MangaButton("Закрыть", onClose, kind = ButtonKind.PAPER, compact = true)
                }
            }
            if (landscape) Row(verticalAlignment = Alignment.CenterVertically) { content(); Spacer(Modifier.width(28.dp)); meta() }
            else Column(horizontalAlignment = Alignment.CenterHorizontally) { content(); Spacer(Modifier.height(18.dp)); meta() }
        }
    }
}

// ------------------------------------------------------------------------------------ entry points

/** Dashboard strip: a little fan of cards, the yen balance and a «free pack» nudge. */
@Composable
fun CardsEntryStrip(yen: Int?, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val m = Manga.colors
    var dailyReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { api { cardsCatalog() }.onSuccess { dailyReady = it.daily.available } }
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "fan")
    val sway by t.animateFloat(-1f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(1800), androidx.compose.animation.core.RepeatMode.Reverse), label = "sway")
    MangaPanel(modifier.fillMaxWidth(), color = m.paper2, radius = 6.dp, shadow = 3.dp, border = 2.5.dp, onClick = onOpen) {
        Halftone(Modifier.matchParentSize(), alpha = 0.06f)
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 50.dp, height = 42.dp)) {
                listOf(-18f to Color(0xFF2F6FE0), 0f to Color(0xFF8A3FFC), 18f to Color(0xFFFFD23A)).forEach { (deg, color) ->
                    Box(
                        Modifier.align(Alignment.BottomCenter).size(24.dp, 34.dp)
                            .graphicsLayer {
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                                rotationZ = deg * (1f + 0.15f * sway)
                            }
                            .clip(RoundedCornerShape(4.dp)).background(color).border(2.dp, m.ink, RoundedCornerShape(4.dp)),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Карточки", fontFamily = DisplayFont, fontSize = 14.sp, color = m.ink)
                Text(
                    if (dailyReady) "Бесплатный пак уже ждёт!" else "Паки по 20 тайтлам и бесплатный пак каждый день",
                    color = if (dailyReady) m.red else m.muted, fontSize = 12.sp, fontWeight = if (dailyReady) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 2, lineHeight = 15.sp,
                )
            }
            if (yen != null) { Spacer(Modifier.width(8.dp)); YenChip(yen) }
        }
    }
}

/** Up to three favourite cards on a profile, fanned out a little. */
@Composable
fun ProfileCardShowcase(userId: Int, isOwn: Boolean, modifier: Modifier = Modifier, openCollection: () -> Unit) {
    val m = Manga.colors
    var data by remember(userId) { mutableStateOf<space.aniroom.app.data.CardsSummary?>(null) }
    var zoom by remember { mutableStateOf<TradingCardData?>(null) }
    LaunchedEffect(userId) { api { userCards(userId) }.onSuccess { data = it } }
    val d = data ?: return
    if (d.showcase.isEmpty() && !isOwn) return
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("КАРТОЧКИ", style = Kicker, color = m.red)
                Text("Собрано ${d.ownedTotal} из ${d.cardsTotal}", color = m.ink, fontWeight = FontWeight.Bold)
            }
            if (isOwn) Text(
                "Коллекция", color = m.red, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = openCollection).padding(8.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        if (d.showcase.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                d.showcase.forEachIndexed { i, card ->
                    val appear = remember { Animatable(0f) }
                    LaunchedEffect(card.id) { delay(i * 90L); appear.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 300f)) }
                    Box(
                        Modifier.widthIn(max = 120.dp).weight(1f, fill = false)
                            .graphicsLayer {
                                val a = appear.value
                                rotationZ = (i - (d.showcase.size - 1) / 2f) * 3f * a
                                translationY = (1f - a) * 30.dp.toPx()
                                alpha = a.coerceIn(0f, 1f)
                            },
                    ) { TradingCard(card, Modifier.width(110.dp).clickable { zoom = card }, showTitle = false) }
                }
            }
        } else {
            Text(
                "Отметьте звёздочкой до трёх карточек в коллекции, и они появятся здесь.",
                color = m.muted, fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().border(2.dp, m.ink.copy(alpha = 0.4f), RoundedCornerShape(10.dp)).clickable(enabled = isOwn, onClick = openCollection).padding(14.dp),
            )
        }
    }
    zoom?.let { card ->
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { zoom = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) { CardZoom(card) { zoom = null } }
    }
}
