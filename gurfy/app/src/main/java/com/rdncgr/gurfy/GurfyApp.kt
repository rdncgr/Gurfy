package com.rdncgr.gurfy

import android.app.Application
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.room.Room
import com.rdncgr.gurfy.shared.Backend
import com.rdncgr.gurfy.shared.EmptyNote
import com.rdncgr.gurfy.shared.Graph
import com.rdncgr.gurfy.shared.Guide
import com.rdncgr.gurfy.shared.InfoTitle
import com.rdncgr.gurfy.shared.Library
import com.rdncgr.gurfy.shared.MusicService
import com.rdncgr.gurfy.shared.PhoneMusic
import com.rdncgr.gurfy.shared.SectionTitle
import com.rdncgr.gurfy.shared.SettingsCard
import com.rdncgr.gurfy.shared.Status
import com.rdncgr.gurfy.shared.StatusRow
import com.rdncgr.gurfy.shared.errorText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import java.util.concurrent.TimeUnit

/** Gurfy: sunucu yok; kütüphane, indirme, öneri ve şarkı tanıma telefonda. */
class GurfyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.backendFactory = { ctx, _ -> GurfyBackend(ctx) }
        // Arka plana geçince kullanıcı verisinin JSON yedeği (Documents/Gurfy)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStopped(a: android.app.Activity) { if (Local.ready) Backup.saveSoon() }
            override fun onActivityCreated(a: android.app.Activity, b: android.os.Bundle?) {}
            override fun onActivityStarted(a: android.app.Activity) {}
            override fun onActivityResumed(a: android.app.Activity) {}
            override fun onActivityPaused(a: android.app.Activity) {}
            override fun onActivitySaveInstanceState(a: android.app.Activity, b: android.os.Bundle) {}
            override fun onActivityDestroyed(a: android.app.Activity) {}
        })
    }
}

/** Gurfy'nin telefondaki "sunucu" parçaları. */
object Local {
    lateinit var http: OkHttpClient
        private set
    lateinit var db: GurfyDb
        private set
    lateinit var library: LocalLibrary
        private set
    lateinit var service: LocalService
        private set
    val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val ready get() = ::db.isInitialized

    @Synchronized
    fun init(ctx: Context) {
        if (::db.isInitialized) return
        val app = ctx.applicationContext
        http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
        db = Room.databaseBuilder(app, GurfyDb::class.java, "gurfy.db").build()
        library = LocalLibrary(app, db)
        service = LocalService(app)
        NewPipe.init(NewPipeHttp(http), Localization("tr", "TR"), ContentCountry("TR"))
    }
}

class GurfyBackend(ctx: Context) : Backend {
    init { Local.init(ctx) }

    override val library: Library get() = Local.library
    override val service: MusicService get() = Local.service
    override val libraryReady: Boolean = true
    override val serviceReady: Boolean = true
    override val hasRemoteLibrary: Boolean = false
    override val accent: Color = com.rdncgr.gurfy.design.GurfyPalette.GurfyTeal
    override val releaseTag = "gurfy-v"

    override fun start(ctx: Context) {
        Local.io.launch {
            Local.library.sync() // Müzik/Gurfy klasörüyle uzlaştır
            Backup.afterStart() // yeniden kurulduysa yedek sorulur
            if (Local.db.jobs().activeCount() > 0) Downloads.start() // yarım kalan indirmeler
        }
    }

    // Çalan sesin kopyası: "Bu şarkı ne?" yayına yeniden bağlanmadan son 12 sn'yi kullanır
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    override fun audioProcessors(): List<AudioProcessor> = listOf(TeeAudioProcessor(AudioTap))

    @Composable
    override fun ConnectionSettings() = GurfyConnectionSettings()

    @Composable
    override fun Overlay() = RestoreDialog()
}

// --------------------------------------------------------- ayarlar: bağlantılar

private fun checkAll(): List<Status> {
    val out = mutableListOf<Status>()
    out += try {
        val n = YouTube.search("Tarkan").size
        Status("YouTube", n > 0, if (n > 0) "Arama ve indirme çalışıyor" else "Arama sonuç vermedi")
    } catch (e: Exception) {
        Status("YouTube", false, errorText(e, "Ulaşılamadı"))
    }
    out += Status("Müzik klasörü", true, "Music/Gurfy · ${Local.library.all().size} şarkı")
    // Eşleşmeyecek bir imza gönderilir: yanıtın biçimi doğruysa servis çalışıyor demektir
    out += try {
        val noise = ShortArray(6 * ShazamSignature.RATE) { ((it * 7919L) % 2001 - 1000).toShort() }
        ShazamApi.recognize(ShazamSignature.create(noise), Local.http)
        Status("Şarkı tanıma (Shazam)", true, "Servis yanıt veriyor")
    } catch (e: ShazamChanged) {
        Status("Şarkı tanıma (Shazam)", false, "${e.message}. Yayın bilgisinden tanıma çalışır.")
    } catch (e: Exception) {
        Status("Şarkı tanıma (Shazam)", false, errorText(e, "Ulaşılamadı"))
    }
    out += Status("Yedek", if (Backup.lastOk() != null) true else null, Backup.describe())
    out += Catalog.deezerCheck().let { err ->
        Status("Deezer", err == null, err ?: "Benzer şarkılar, öneriler, türler ve listeler açık")
    }
    val lb = Graph.settings.listenbrainzUser
    if (lb.isNotBlank()) out += try {
        val n = Catalog.lbListenCount(lb).optInt("listens")
        Status("ListenBrainz hesabı", true, if (n > 0) "$lb · $n dinleme" else "$lb · henüz dinleme yok")
    } catch (e: Exception) {
        Status("ListenBrainz hesabı", false, errorText(e, "Kullanıcı bulunamadı"))
    }
    out += if (Catalog.lbToken.isBlank()) {
        Status("Dinlemeleri gönderme", null, "Kapalı: ListenBrainz anahtarını gir")
    } else try {
        val owner = Catalog.lbValidateToken()
        Status("Dinlemeleri gönderme", true, "Dinlediğin şarkılar $owner hesabına işleniyor")
    } catch (e: Exception) {
        Status("Dinlemeleri gönderme", false, errorText(e, "Anahtar doğrulanamadı"))
    }
    return out
}

@Composable
private fun GurfyConnectionSettings() {
    val s = Graph.settings
    val ctx = LocalContext.current
    var lbUser by remember { mutableStateOf(s.listenbrainzUser) }
    var lbToken by remember { mutableStateOf(Catalog.lbToken) }
    var busy by remember { mutableStateOf(false) }
    var statuses by remember { mutableStateOf<List<Status>?>(null) }
    var granted by remember { mutableStateOf(PhoneMusic.allowed(ctx)) }
    var scanning by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        if (it) Local.io.launch { Local.library.sync() }
    }

    fun save() {
        s.listenbrainzUser = lbUser
        Catalog.lbToken = lbToken
        Graph.version++
    }

    val field = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)

    Column {
        SettingsCard {
            InfoTitle(
                "ListenBrainz",
                "Dinleme geçmişin (istatistikler, Sana özel öneriler, unuttukların) ListenBrainz'den okunur; " +
                    "okumak için kullanıcı adı yeter. Dinlediğin şarkıların hesabına işlenmesi için kişisel anahtarını da gir. " +
                    "Benzer şarkılar, türler ve listeler anahtarsız çalışır (Deezer, Apple Music).",
            )
            Guide(
                "ListenBrainz nasıl bağlanır?",
                listOf(
                    "[listenbrainz.org](https://listenbrainz.org) sitesini aç ve sağ üstteki **Sign in**'e dokun. Hesabın yoksa " +
                        "açılan MetaBrainz sayfasında **Create account** ile ücretsiz hesap aç.",
                    "Aşağıdaki \"ListenBrainz kullanıcı adı\" kutusuna kullanıcı adını yaz.",
                    "Dinlemelerin gönderilmesi için [listenbrainz.org/settings](https://listenbrainz.org/settings/) sayfasındaki " +
                        "**User token**'ı kopyalayıp \"Kişisel anahtar\" kutusuna yapıştır.",
                    "Eskiden Last.fm kullandıysan geçmişini [Import](https://listenbrainz.org/settings/import/) sayfasından " +
                        "aktarabilirsin; öneriler hemen dolar.",
                    "En alttaki **Kaydet ve sına**'ya dokun.",
                ),
                footer = "İstatistikler günde bir hesaplanır; yeni hesapta ertesi gün dolar. Haftalık keşif listesi " +
                    "yeterince dinleme biriktikten sonra, genellikle pazartesileri hazırlanır.",
            )
            OutlinedTextField(
                lbUser, { lbUser = it }, singleLine = true, modifier = field,
                label = { Text("ListenBrainz kullanıcı adı") }, placeholder = { Text("listenbrainz.org'daki adın") },
            )
            OutlinedTextField(
                lbToken, { lbToken = it }, singleLine = true, modifier = field,
                label = { Text("Kişisel anahtar (User token, isteğe bağlı)") },
                visualTransformation = PasswordVisualTransformation(),
            )
        }

        SettingsCard {
            InfoTitle(
                "Müzik klasörü",
                "İndirilen şarkılar telefonun Music/Gurfy klasörüne kaydedilir; uygulama silinse de kalır. " +
                    "Yeniden kurduğunda ya da bilgisayardan şarkı kopyaladığında kütüphanenin görmesi için izin ver.",
            )
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!granted) {
                    Button(onClick = { ask.launch(PhoneMusic.permission) }) { Text("Müzik klasörüne izin ver") }
                    Spacer(Modifier.width(8.dp))
                }
                OutlinedButton(enabled = !scanning, onClick = {
                    scanning = true
                    scope.launch {
                        withContext(Dispatchers.IO) { Local.library.sync() }
                        scanning = false
                        Graph.toast("Kütüphanede ${withContext(Dispatchers.IO) { Local.library.all().size }} şarkı")
                    }
                }) { Text("Yeniden tara") }
            }
        }

        Button(
            enabled = !busy,
            onClick = {
                save()
                busy = true
                scope.launch {
                    statuses = withContext(Dispatchers.IO) { checkAll() }
                    busy = false
                }
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(8.dp))
            }
            Text("Kaydet ve sına")
        }

        SettingsCard {
            SectionTitle("Durum")
            val list = statuses
            if (list == null) EmptyNote("Durumu görmek için yukarıdaki düğmeye dokun.") else list.forEach { StatusRow(it) }
        }
        SettingsCard { BackupSettings() }
    }
}
