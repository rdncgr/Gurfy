package com.rdncgr.gurfysync

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.rdncgr.gurfy.shared.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Gurfy Sync: veri Navidrome'dan ve ev sunucusundaki Gurfy servisinden gelir. */
class SyncApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.backendFactory = { ctx, settings -> SyncBackend(ctx, settings) }
    }
}

class SyncBackend(ctx: Context, private val settings: Settings) : Backend {
    // Navidrome + telefonun kendi müzikleri tek kütüphane
    override val library: Library = PhoneLibrary(ctx, Subsonic(settings, File(ctx.filesDir, "cache")))
    override val service: MusicService = ServiceApi(settings)
    override val libraryReady: Boolean get() = settings.navidromeUrl.isNotBlank() && settings.user.isNotBlank()
    override val serviceReady: Boolean get() = settings.serviceUrl.isNotBlank()
    override val hasRemoteLibrary: Boolean = true
    override val accent: Color = com.rdncgr.gurfy.design.GurfyPalette.SyncYellow
    override val releaseTag = "gurfy-sync-v"

    override fun start(ctx: Context) = SettingsBackup.start(settings.prefs)

    @Composable
    override fun ConnectionSettings() = SyncConnectionSettings()
}

// --------------------------------------------------------- ayarlar: bağlantılar

/** Navidrome, Gurfy servisi, Deezer ve servis içi bağlantıları tek seferde sınar. */
internal fun checkAll(): List<Status> {
    val out = mutableListOf<Status>()
    try {
        Graph.subsonic.ping()
        out += Status("Navidrome", true, "Telefondan bağlanılıyor")
    } catch (e: Exception) {
        out += Status("Navidrome", false, errorText(e, "Ulaşılamadı"))
    }
    if (!Graph.settings.serviceConfigured) {
        out += Status("Gurfy servisi", null, "Adres girilmemiş")
        out += Status("Deezer", null, "Servis olmadan kontrol edilemez")
        return out
    }
    try {
        Graph.service.jobs() // servis parolasını da doğrular
        val h = Graph.service.health()
        out += Status("Gurfy servisi", true, "yt-dlp " + h.optString("yt_dlp", "?"))
        if (h.has("po_token")) {
            out += Status(
                "YouTube PO token", h.optBoolean("po_token"),
                if (h.optBoolean("po_token")) "bgutil çalışıyor; bot engeli daha seyrek"
                else "bgutil-provider konteynerine ulaşılamıyor (${h.optString("po_token_url")})",
            )
            if (h.has("youtube_ipv6")) out += Status(
                "YouTube IPv6", h.optBoolean("youtube_ipv6"),
                if (h.optBoolean("youtube_ipv6")) "IPv6 ile çıkılıyor; bot engeli çok daha seyrek"
                else "Yalnızca IPv4: YAML'da gurfy-servis için network_mode: host kullanın",
            )
            out += Status(
                "YouTube JS çözücü", h.optBoolean("js_runtime"),
                if (h.optBoolean("js_runtime")) "Deno kurulu" else "Deno yok: YAML'daki pip satırına 'deno' ekleyin",
            )
        }
        out += Status(
            "Deezer", h.optBoolean("deezer"),
            if (h.optBoolean("deezer")) "Arama, benzer şarkılar, türler ve öneriler açık"
            else h.optString("deezer_error").takeIf { it.isNotBlank() && it != "null" }
                ?: "Servis Deezer'a ulaşamıyor (servis eski sürümse app.py'yi güncelleyin)",
        )
        val lbUser = Graph.settings.listenbrainzUser
        if (lbUser.isNotBlank()) {
            out += try {
                val u = Graph.service.listenbrainzUser(lbUser)
                val n = u.optInt("listens")
                Status(
                    "ListenBrainz hesabı", true,
                    if (n > 0) "$lbUser · $n dinleme" else "$lbUser · henüz dinleme yok; öneriler birkaç hafta sonra gelir",
                )
            } catch (e: Exception) {
                Status("ListenBrainz hesabı", false, errorText(e, "Kullanıcı bulunamadı"))
            }
        }
        out += Status(
            "Servis → Navidrome", h.optBoolean("navidrome"),
            if (h.optBoolean("navidrome")) "İndirilenler kütüphaneye taranıyor"
            else h.optString("navidrome_error").ifBlank { "Servis Navidrome'a bağlanamıyor" },
        )
        out += Status(
            "Müzik klasörü", h.optBoolean("music_dir_writable"),
            if (h.optBoolean("music_dir_writable")) "Yazılabilir" else "Servis müzik klasörüne yazamıyor",
        )
        out += Status(
            "Spotify API", if (h.optBoolean("spotify_api")) true else null,
            if (h.optBoolean("spotify_api")) "Uzun listeler destekleniyor"
            else "İsteğe bağlı: yalnızca bağlantıyla aktarılan 100'den uzun listeler için",
        )
    } catch (e: Exception) {
        out += Status("Gurfy servisi", false, errorText(e, "Ulaşılamadı"))
    }
    return out
}

@Composable
internal fun SyncConnectionSettings() {
    val s = Graph.settings
    // Navidrome ve Gurfy servisi aynı sunucuda: adres bir kez, portlar ayrı girilir
    var host by remember(SettingsBackup.restored) { mutableStateOf(ServerAddress.host(s.navidromeUrl.ifBlank { s.serviceUrl })) }
    var navidromePort by remember(SettingsBackup.restored) { mutableStateOf(ServerAddress.port(s.navidromeUrl, 4533)) }
    var servicePort by remember(SettingsBackup.restored) { mutableStateOf(ServerAddress.port(s.serviceUrl, 8099)) }
    var user by remember(SettingsBackup.restored) { mutableStateOf(s.user) }
    var pass by remember(SettingsBackup.restored) { mutableStateOf(s.pass) }
    var serviceKey by remember(SettingsBackup.restored) { mutableStateOf(s.serviceKey) }
    var lbUser by remember(SettingsBackup.restored) { mutableStateOf(s.listenbrainzUser) }
    var statuses by remember { mutableStateOf<List<Status>?>(null) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun save() {
        s.navidromeUrl = ServerAddress.url(host, navidromePort)
        s.user = user
        s.pass = pass
        s.serviceUrl = ServerAddress.url(host, servicePort)
        s.serviceKey = serviceKey
        s.listenbrainzUser = lbUser
        Graph.version++
        SettingsBackup.tryRestore() // yeni kurulumda servis parolası girilince yedek gelir
    }

    fun check() {
        save()
        checking = true
        scope.launch {
            statuses = withContext(Dispatchers.IO) { checkAll() }
            checking = false
        }
    }

    val field = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)

    val portOnly = KeyboardOptions(keyboardType = KeyboardType.Number)
    Column {
        SettingsCard {
        InfoTitle(
            "Sunucu",
            "Navidrome ve Gurfy servisinin çalıştığı ev sunucusunun adresi. Tailscale kullanıyorsan sunucunun " +
                "Tailscale adresini yaz (100.x.x.x ya da ad.ts.net); evde de dışarıda da aynı adres çalışır.",
        )
        OutlinedTextField(
            host, { host = it }, singleLine = true, modifier = field,
            label = { Text("Sunucu adresi") }, placeholder = { Text("ör. 100.64.0.1") },
        )
        }

        SettingsCard {
        InfoTitle("Navidrome", "Müzik arşivi. Port: Navidrome'un portu (genelde 4533).")
        OutlinedTextField(
            navidromePort, { navidromePort = it.filter(Char::isDigit).take(5) }, singleLine = true, modifier = field,
            label = { Text("Port") }, placeholder = { Text("4533") }, keyboardOptions = portOnly,
        )
        OutlinedTextField(user, { user = it }, singleLine = true, modifier = field, label = { Text("Kullanıcı adı") })
        OutlinedTextField(
            pass, { pass = it }, singleLine = true, modifier = field, label = { Text("Parola") },
            visualTransformation = PasswordVisualTransformation(),
        )
        }

        SettingsCard {
        InfoTitle(
            "Gurfy servisi",
            "Öneri, indirme ve radyoda şarkı tanıma bu servisle çalışır. Servis parolası: kurulumda YAML'da " +
                "API_KEY olarak belirlediğin parola; başkalarının sunucuna şarkı indirmesini ya da silmesini engeller.",
        )
        OutlinedTextField(
            servicePort, { servicePort = it.filter(Char::isDigit).take(5) }, singleLine = true, modifier = field,
            label = { Text("Port") }, placeholder = { Text("8099") }, keyboardOptions = portOnly,
            supportingText = { Text("Boş bırakılırsa servis kullanılmaz") },
        )
        OutlinedTextField(
            serviceKey, { serviceKey = it }, singleLine = true, modifier = field, label = { Text("Servis parolası") },
            visualTransformation = PasswordVisualTransformation(),
        )
        }

        SettingsCard {
        InfoTitle(
            "ListenBrainz",
            "Navidrome'un dinlemeleri gönderdiği hesap. Geçmişin okunur (istatistikler, Sana özel, unuttukların); " +
                "haftalık keşif listen de önerilere karışır. Kullanıcı adı yeterli. Navidrome'da: Kişisel ayarlar > " +
                "ListenBrainz > anahtarı gir. Eski Last.fm geçmişini listenbrainz.org > Settings > Import'tan aktarabilirsin.",
        )
        OutlinedTextField(
            lbUser, { lbUser = it }, singleLine = true, modifier = field,
            label = { Text("ListenBrainz kullanıcı adı") }, placeholder = { Text("listenbrainz.org'daki adın") },
        )
        }

        Button(
            enabled = !checking,
            onClick = { check() },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            if (checking) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(8.dp))
            }
            Text("Kaydet ve bağlantıları sına")
        }

        SettingsCard {
            SectionTitle("Bağlantı durumu")
            val list = statuses
            if (list == null) {
                EmptyNote("Durumu görmek için yukarıdaki düğmeye dokun.")
            } else {
                list.forEach { StatusRow(it) }
            }
        }
    }
}

/** Sunucu adresi + port ⇄ tam adres ("http://100.64.0.1:4533"). */
internal object ServerAddress {
    private fun uri(url: String): java.net.URI? = try {
        java.net.URI(if ("://" in url) url else "http://$url")
    } catch (e: Exception) { null }

    /** Ekranda gösterilen sunucu adresi: http ise yalnızca ad / IP, https ise şemasıyla. */
    fun host(url: String): String {
        val u = uri(url.trim()) ?: return ""
        val h = u.host ?: return ""
        return if (u.scheme == "https") "https://$h" else h
    }

    fun port(url: String, default: Int): String {
        if (url.isBlank()) return ""
        val u = uri(url.trim()) ?: return default.toString()
        return (u.port.takeIf { it > 0 } ?: if (u.scheme == "https") 443 else default).toString()
    }

    /** Port boşsa o bağlantı kapalı sayılır (boş adres). */
    fun url(host: String, port: String): String {
        val h = host.trim().trimEnd('/')
        val p = port.trim()
        if (h.isEmpty() || p.isEmpty()) return ""
        val u = uri(h) ?: return ""
        val name = u.host ?: return ""
        return "${u.scheme ?: "http"}://$name:$p"
    }
}
