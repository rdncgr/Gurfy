package com.rdncgr.gurfy.shared

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.lerp
import com.rdncgr.gurfy.design.BouncyButton
import com.rdncgr.gurfy.design.Motion
import com.rdncgr.gurfy.design.PlayPauseButton
import com.rdncgr.gurfy.design.PlayingBars
import com.rdncgr.gurfy.design.Radius
import com.rdncgr.gurfy.design.Sizes
import com.rdncgr.gurfy.design.Spacing
import kotlinx.coroutines.delay
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ------------------------------------------------------------------ gezinme

sealed class Screen {
    object Home : Screen()
    object Library : Screen()
    object Search : Screen()
    object Discover : Screen()
    object SettingsScreen : Screen()
    object Downloads : Screen()
    object Starred : Screen()
    object NowPlaying : Screen()
    object Import : Screen()
    data class AlbumDetail(val id: String) : Screen()
    data class ArtistDetail(val id: String, val name: String) : Screen()
    data class PlaylistDetail(val id: String, val name: String) : Screen()
    data class Similar(val artist: String, val title: String) : Screen()
    data class GenreDetail(val name: String) : Screen()
    object Stats : Screen()
    object DesignCatalog : Screen()
}

class Nav(start: Screen) {
    val stack = mutableStateListOf(start)
    val top: Screen get() = stack.last()
    fun push(s: Screen) { stack.add(s) }
    fun pop(): Boolean = if (stack.size > 1) { stack.removeAt(stack.size - 1); true } else false
    fun tab(s: Screen) { stack.clear(); stack.add(s) }
}

// --------------------------------------------------------------- yükleme durumu

sealed interface Load<out T> {
    object Loading : Load<Nothing>
    data class Ok<T>(val value: T) : Load<T>
    data class Err(val message: String) : Load<Nothing>
}

/** Ağ çağrısını arka planda yapar; sonucu ekrana durum olarak verir. */
@Composable
fun <T> load(vararg keys: Any?, block: () -> T): State<Load<T>> =
    produceState<Load<T>>(Load.Loading, *keys, Graph.version) {
        value = Load.Loading
        value = try {
            Load.Ok(withContext(Dispatchers.IO) { block() })
        } catch (e: Exception) {
            Load.Err(errorText(e, "Bağlantı kurulamadı"))
        }
    }

@Composable
fun <T> LoadBox(state: Load<T>, content: @Composable (T) -> Unit) {
    when (state) {
        is Load.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is Load.Err -> Text(
            state.message,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(24.dp),
        )
        is Load.Ok -> content(state.value)
    }
}

// ------------------------------------------------------------ ortak parçalar

@Composable
fun Cover(coverArt: String?, size: Dp, modifier: Modifier = Modifier) {
    AsyncImage(
        model = Graph.subsonic.coverUrl(coverArt, 300),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

@Composable
fun Header(title: String, nav: Nav, action: @Composable () -> Unit = {}) {
    // Sol el düzeninde düğmeler sola, sayfa adı sağa geçer; düğmelerin sırası da ters döner
    val left = Graph.settings.leftHandState.value
    val back: @Composable () -> Unit = {
        if (nav.stack.size > 1) {
            IconButton(onClick = { nav.pop() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
            }
        } else {
            Box(Modifier.size(12.dp))
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = if (left) 12.dp else 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Sol elde geri düğmesi de en solda kalır: geri, diğer düğmeler (ters sırayla), sağa yaslı başlık
        back()
        if (left) MirrorRow(reverse = true, content = action)
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (left) TextAlign.Right else TextAlign.Left,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
        )
        if (!left) MirrorRow(reverse = false, content = action)
    }
}

/**
 * Liste satırları için: sol el düzeninde satır aynalanır (kapak sağda, menü ve simgeler solda ve ters sırada,
 * yazılar sağa yaslı). Yazının kendisi soldan sağa okunmaya devam eder.
 */
@Composable
fun HandRow(content: @Composable () -> Unit) {
    if (Graph.settings.leftHandState.value) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
    } else content()
}

/** Çocuklarını yan yana dizer; reverse ise sağdan sola (sol el düzeni). İçerik aynalanmaz. */
@Composable
fun MirrorRow(reverse: Boolean, content: @Composable () -> Unit) {
    Layout(content) { measurables, c ->
        val loose = c.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val w = placeables.sumOf { it.width }.coerceAtMost(c.maxWidth)
        val h = placeables.maxOfOrNull { it.height } ?: 0
        layout(w, h) {
            var x = 0
            (if (reverse) placeables.asReversed() else placeables).forEach {
                it.place(x, (h - it.height) / 2)
                x += it.width
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (actionLabel != null) TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

// Tema: designsystem modülündeki GurfyTheme (renkler, köşeler, yazı ölçeği)

// ------------------------------------------------------------------ etkinlik

class MainActivity : ComponentActivity() {
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Graph.init(this)
        Graph.player.connect()
        if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)

        setContent {
            // Uygulamanın rengi çalan şarkının kapağından gelir; kapak yoksa uygulamanın kendi rengi
            val accent = rememberCoverAccent(Graph.player.current, Graph.backend.accent)
            com.rdncgr.gurfy.design.GurfyTheme(accent = accent) {
                Surface(Modifier.fillMaxSize(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
                    GurfyRoot()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Navidrome web arayüzünde ya da başka cihazda yapılan liste/beğeni değişikliklerini çek
        Graph.listsVersion++
        Favorites.refresh()
        // Ayar açıksa ve son eşitlemenin üzerinden yeterli süre geçtiyse sık dinlenenleri indir
        AutoOffline.run()
    }

    // Şarkı bulma topu uygulamanın kendi ekranlarında gizlenir (oynatıcı düğmelerini örtmesin)
    override fun onStart() {
        super.onStart()
        ListenBubble.appVisible(true)
    }

    override fun onStop() {
        ListenBubble.appVisible(false)
        super.onStop()
    }
}

private data class TabItem(val screen: Screen, val label: String, val icon: ImageVector)

@Composable
fun GurfyRoot() {
    val nav = remember { Nav(if (Graph.settings.configured) Screen.Home else Screen.SettingsScreen) }
    BackHandler(enabled = nav.stack.size > 1) { nav.pop() }

    val tabs = remember {
        listOf(
            TabItem(Screen.Home, "Ana Sayfa", Icons.Filled.Home),
            TabItem(Screen.Library, "Kütüphane", Icons.Filled.LibraryMusic),
            TabItem(Screen.Discover, "Keşfet", Icons.Filled.Explore),
            TabItem(Screen.SettingsScreen, "Ayarlar", Icons.Filled.Settings),
        )
    }
    val top = nav.top
    UpdateDialog()
    Graph.backend.Overlay()
    PhoneDeleteHost()

    // Arkada çalan şarkının bulanık kapağı: ana ekranlarda üstte parıltı, şimdi çalıyor ekranında bütün ekran
    val nowPlaying = top == Screen.NowPlaying
    val ambient by animateFloatAsState(if (nowPlaying) 1f else 0f, tween(600), label = "ambient")
    Box(Modifier.fillMaxSize()) {
        AmbientBackdrop(Graph.player.current, ambient)
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                if (!nowPlaying) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = Spacing.m, vertical = Spacing.s),
                        verticalArrangement = Arrangement.spacedBy(Spacing.s),
                    ) {
                        MiniPlayer(nav)
                        TabBar(tabs, selected = nav.stack.first(), onSelect = { nav.tab(it) })
                    }
                }
            },
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                when (top) {
                    Screen.Home -> HomeScreen(nav)
                    Screen.Library -> LibraryScreen(nav)
                    Screen.Search -> DiscoverScreen(nav)
                    Screen.Discover -> DiscoverScreen(nav)
                    Screen.SettingsScreen -> SettingsScreen(nav)
                    Screen.Downloads -> DownloadsScreen(nav)
                    Screen.DesignCatalog -> DesignCatalogScreen(nav)
                    Screen.Starred -> StarredScreen(nav)
                    Screen.NowPlaying -> NowPlayingScreen(nav)
                    Screen.Import -> ImportScreen(nav)
                    is Screen.AlbumDetail -> AlbumScreen(nav, top.id)
                    is Screen.ArtistDetail -> ArtistScreen(nav, top.id, top.name)
                    is Screen.PlaylistDetail -> PlaylistScreen(nav, top.id, top.name)
                    is Screen.Similar -> SimilarScreen(nav, top.artist, top.title)
                    is Screen.GenreDetail -> GenreScreen(nav, top.name)
                    Screen.Stats -> StatsScreen(nav)
                }
                DownloadProgressLine(Modifier.align(Alignment.TopCenter))
            }
        }
    }
}

/** Yüzen hap biçimli sekme çubuğu: seçili sekme vurgu renginde genişler ve adını gösterir. */
@Composable
private fun TabBar(tabs: List<TabItem>, selected: Screen, onSelect: (Screen) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .height(Sizes.miniPlayer)
            .clip(CircleShape)
            .background(scheme.surfaceContainerHigh.copy(alpha = 0.94f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { t ->
            val on = t.screen == selected
            val w by animateFloatAsState(if (on) 1f else 0f, Motion.bouncy(), label = "tab")
            BouncyButton(
                onClick = { onSelect(t.screen) },
                background = scheme.primary.copy(alpha = 0.20f * w.coerceIn(0f, 1f)),
                contentColor = lerp(scheme.onSurfaceVariant, scheme.primary, w.coerceIn(0f, 1f)),
                modifier = Modifier.weight(1f + 0.9f * w.coerceAtLeast(0f)).fillMaxHeight(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(t.icon, contentDescription = t.label)
                    AnimatedVisibility(on) {
                        Text(
                            t.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
                            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Yüzen mini oynatıcı: kapak renginde kart, altında ince ilerleme çizgisi. */
@Composable
fun MiniPlayer(nav: Nav) {
    val p = Graph.player
    // Hiçbir şey çalmıyorken de görünür: çal düğmesi karışık moduna göre bir liste başlatır
    val song = p.current
    val left = Graph.settings.leftHandState.value
    val scheme = MaterialTheme.colorScheme
    var fraction by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(song?.id) {
        while (song != null && !song.isRadio) {
            val d = p.duration()
            fraction = if (d > 0) (p.position().toFloat() / d).coerceIn(0f, 1f) else 0f
            delay(500)
        }
        fraction = 0f
    }
    val shape = RoundedCornerShape(Radius.l)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(lerp(scheme.surfaceContainerHigh, scheme.primary, 0.16f).copy(alpha = 0.96f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .clickable { if (song != null) nav.push(Screen.NowPlaying) else p.startMix() },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val cover: @Composable () -> Unit = {
                if (song != null) Cover(song.coverArt, Sizes.coverSmall, Modifier.clip(RoundedCornerShape(Radius.m)))
                else Box(
                    Modifier.size(Sizes.coverSmall).clip(RoundedCornerShape(Radius.m)).background(scheme.primary.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.MusicNote, contentDescription = null, tint = scheme.primary) }
            }
            val align = if (left) TextAlign.Right else TextAlign.Left
            val texts: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
                Column(Modifier.weight(1f).padding(horizontal = Spacing.m)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (song != null && !left) PlayingBars(p.playing, Modifier.padding(end = 6.dp))
                        Text(
                            song?.title ?: "Çalan şarkı yok", maxLines = 1, overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold, textAlign = align, modifier = Modifier.weight(1f),
                        )
                        if (song != null && left) PlayingBars(p.playing, Modifier.padding(start = 6.dp))
                    }
                    Text(
                        song?.artist ?: if (p.mode == PlayMode.SHUFFLE) "Çal'a bas, karışık başlasın" else "Çal'a bas, sana özel karışık başlasın",
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = align, modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                    )
                }
            }
            val playBtn: @Composable () -> Unit = {
                if (song == null && p.preparing) Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                } else PlayPauseButton(
                    playing = p.playing && song != null,
                    onClick = { if (song != null) p.toggle() else p.startMix() },
                    size = 44.dp,
                )
            }
            val nextBtn: @Composable () -> Unit = {
                BouncyButton(onClick = { p.next() }, enabled = song != null, modifier = Modifier.size(Sizes.touch)) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "Sonraki")
                }
            }
            val prevBtn: @Composable () -> Unit = {
                BouncyButton(onClick = { p.previous() }, enabled = song != null, modifier = Modifier.size(Sizes.touch)) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = "Önceki")
                }
            }
            // Sol el: önceki, çal/duraklat, sonraki solda; sağa yaslı şarkı ve şarkıcı adı, en sağda kapak
            if (!left) { cover(); texts(); playBtn(); nextBtn() }
            else { prevBtn(); playBtn(); nextBtn(); texts(); cover() }
        }
        if (fraction > 0f) Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = Radius.l)
                .fillMaxWidth(fraction)
                .height(2.dp)
                .clip(CircleShape)
                .background(scheme.primary),
        )
    }
}

