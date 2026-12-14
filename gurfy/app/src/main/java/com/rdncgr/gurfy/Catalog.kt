package com.rdncgr.gurfy

import com.rdncgr.gurfy.shared.Graph
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Şarkı kataloğu ve dinleme geçmişi: Gurfy servisindeki (server/app.py) karşılıklarının telefondaki hali.
 *  - Deezer: benzer sanatçılar, sanatçının sevilen şarkıları, şarkı karışımı, albüm adı, dünya listesi
 *  - Apple Music Türkiye: Türkiye listesi ve tür ("Türkçe Pop", "Arabesk"…)
 *  - ListenBrainz: dinleme geçmişi (istatistikler, öneriler, unuttukların) ve dinleme gönderme
 * Hiçbiri anahtar istemez; yalnızca dinleme göndermek için ListenBrainz kişisel anahtarı gerekir.
 * (Last.fm 1 Aralık 2026'dan beri okumada ücretli üyelik istediği için kullanılmıyor.)
 */
object Catalog {
    private val prefs get() = Graph.settings.prefs

    /** ListenBrainz kişisel anahtarı (listenbrainz.org/settings): dinlemeleri göndermek için. Yedeğe yazılmaz. */
    var lbToken: String
        get() = prefs.getString("lbToken", "") ?: ""
        set(v) = prefs.edit().putString("lbToken", v.trim()).apply()

    /** Tek istek yapan işler (alt iş açmaz). */
    private val pool = Executors.newFixedThreadPool(6)
    /** Kendi içinde `pool`'a iş atıp bekleyen işler. Aynı havuzda olsalar havuz dolunca birbirini bekleyip kilitlenir. */
    private val outer = Executors.newFixedThreadPool(6)
    /** ListenBrainz benzerleri: MusicBrainz saniyede bir istek istediği için yavaş; diğerlerini bekletmesin. */
    private val lbPool = Executors.newFixedThreadPool(2)

    // ----------------------------------------------------------------- önbellek

    private class Hit(val at: Long, val value: Any?)
    private val cache = ConcurrentHashMap<String, Hit>()

    @Suppress("UNCHECKED_CAST")
    fun <T> cached(key: String, ttlSec: Int, build: () -> T): T {
        cache[key]?.let { if (System.currentTimeMillis() - it.at < ttlSec * 1000L) return it.value as T }
        val v = build()
        cache[key] = Hit(System.currentTimeMillis(), v)
        if (cache.size > 300) cache.entries.sortedBy { it.value.at }.take(100).forEach { cache.remove(it.key) }
        return v
    }

    fun forget(key: String) { cache.remove(key) }

    fun list(x: Any?): List<JSONObject> = when (x) {
        is JSONArray -> (0 until x.length()).mapNotNull { x.optJSONObject(it) }
        is JSONObject -> listOf(x)
        else -> emptyList()
    }

    private fun <A, B> parallel(items: List<A>, fn: (A) -> B): List<B> =
        items.map { outer.submit(Callable { fn(it) }) }.map { it.get() }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    // ------------------------------------------------------------------- Deezer
    // Sınır: 5 saniyede 50 istek. Hepsi tek kapıdan geçer.

    private var dzLast = 0L
    private val dzLock = Any()

    private fun dz(path: String, vararg params: Pair<String, Any>): JSONObject {
        val url = ("https://api.deezer.com/$path").toHttpUrl().newBuilder()
            .apply { params.forEach { (k, v) -> addQueryParameter(k, v.toString()) } }.build()
        repeat(3) { attempt ->
            synchronized(dzLock) {
                val wait = 110 - (System.currentTimeMillis() - dzLast)
                if (wait > 0) Thread.sleep(wait)
                dzLast = System.currentTimeMillis()
            }
            val o = Local.http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                try { JSONObject(r.body?.string().orEmpty()) } catch (e: Exception) { throw IOException("Deezer geçersiz yanıt verdi (${r.code})") }
            }
            val err = o.optJSONObject("error") ?: return o
            when (err.optInt("code")) {
                4 -> Thread.sleep(1000L + attempt * 1000L) // istek sınırı: kısa bekleyip yeniden dene
                800 -> return JSONObject() // bulunamadı
                else -> throw IOException("Deezer hatası: " + err.optString("message", err.optInt("code").toString()))
            }
        }
        throw IOException("Deezer istek sınırı aşıldı; biraz sonra dene")
    }

    private fun brief(t: JSONObject): Pair<String, String> =
        t.optJSONObject("artist")?.optString("name").orEmpty() to t.optString("title")

    /** Sanatçı + şarkı adına en uyan Deezer şarkısı. */
    private fun findTrack(artist: String, title: String): JSONObject? {
        var rows = list(dz("search/track", "q" to "artist:\"$artist\" track:\"$title\"", "limit" to 5).optJSONArray("data"))
        if (rows.isEmpty()) rows = list(dz("search/track", "q" to "$artist $title", "limit" to 5).optJSONArray("data"))
        val a = norm(artist)
        val t = norm(title)
        return rows.firstOrNull { norm(brief(it).first) == a && norm(it.optString("title")) == t } ?: rows.firstOrNull()
    }

    private fun artistId(name: String): Long? {
        val key = norm(name).ifEmpty { return null }
        return cached("dz-artist|$key", 7 * 24 * 3600) {
            val rows = list(dz("search/artist", "q" to name, "limit" to 5).optJSONArray("data"))
            (rows.firstOrNull { norm(it.optString("name")) == key } ?: rows.firstOrNull())?.optLong("id")
        }
    }

    /** Deezer'ın "benzer sanatçılar"ı: (ad, 0..1 puan), sıraya göre azalan. */
    private fun dzSimilarArtists(name: String, limit: Int = 20): List<Pair<String, Double>> =
        cached("dz-similar|${norm(name)}|$limit", 7 * 24 * 3600) {
            val id = artistId(name) ?: return@cached emptyList<Pair<String, Double>>()
            val rows = list(dz("artist/$id/related", "limit" to limit).optJSONArray("data")).filter { it.optString("name").isNotBlank() }
            val n = rows.size.coerceAtLeast(1)
            rows.mapIndexed { i, a -> a.optString("name") to 1.0 - i.toDouble() / n * 0.7 }
        }

    /** Sanatçının Deezer'da en çok dinlenen şarkıları. */
    fun artistTop(name: String, limit: Int = 5): List<Pair<String, String>> =
        cached("dz-top|${norm(name)}|$limit", 24 * 3600) {
            val id = artistId(name) ?: return@cached emptyList<Pair<String, String>>()
            list(dz("artist/$id/top", "limit" to limit).optJSONArray("data")).filter { it.optString("title").isNotBlank() }.map(::brief)
        }

    /** Sanatçının Deezer "radyosu": kendisinin ve benzerlerinin şarkılarından karışım. */
    private fun artistMix(name: String, limit: Int = 40): List<Pair<String, String>> =
        cached("dz-mix|${norm(name)}|$limit", 6 * 3600) {
            val id = artistId(name) ?: return@cached emptyList<Pair<String, String>>()
            list(dz("artist/$id/radio", "limit" to limit).optJSONArray("data")).filter { it.optString("title").isNotBlank() }.map(::brief)
        }

    /** Deezer'a ulaşılıyorsa null, yoksa hata metni. */
    fun deezerCheck(): String? = try {
        dz("chart/0/tracks", "limit" to 1)
        null
    } catch (e: Exception) {
        e.message ?: e.javaClass.simpleName
    }

    // -------------------------------------------------------------------- Apple

    private var appleLast = 0L
    private val appleLock = Any()

    /** Apple Music Türkiye araması (dakikada ~20 istek sınırı; istekler sıraya girer). */
    private fun apple(term: String, limit: Int): List<JSONObject> {
        synchronized(appleLock) {
            val wait = 3100 - (System.currentTimeMillis() - appleLast)
            if (wait > 0) Thread.sleep(wait)
            appleLast = System.currentTimeMillis()
        }
        val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("term", term).addQueryParameter("entity", "song").addQueryParameter("country", "tr")
            .addQueryParameter("lang", "tr_tr").addQueryParameter("limit", limit.toString()).build()
        return try {
            Local.http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (r.isSuccessful) list(JSONObject(r.body?.string().orEmpty()).optJSONArray("results")) else emptyList()
            }
        } catch (e: Exception) { emptyList() }
    }

    /** Apple'daki tür: ilk 5 sonuçta eşlenebilen türler oylanır, sanatçısı tutan sonucun oyu 3 sayılır. */
    private fun appleGenre(term: String, artist: String): List<Pair<String, Int>> {
        val votes = LinkedHashMap<String, Int>()
        for (x in apple(term, 5)) {
            val g = x.optString("primaryGenreName")
            if (isKnownGenre(g)) votes.merge(g, if (norm(x.optString("artistName")) == norm(artist)) 3 else 1, Int::plus)
        }
        return votes.maxByOrNull { it.value }?.let { listOf(it.key to 100) } ?: emptyList()
    }

    private fun appleTopTr(limit: Int): List<Pair<String, String>> {
        val req = Request.Builder().url("https://itunes.apple.com/tr/rss/topsongs/limit=$limit/json").build()
        val entries = Local.http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("Apple Music listesi alınamadı (${r.code})")
            JSONObject(r.body?.string().orEmpty()).optJSONObject("feed")?.opt("entry")
        }
        return list(entries).mapNotNull { e ->
            val title = e.optJSONObject("im:name")?.optString("label").orEmpty()
            if (title.isBlank()) null else e.optJSONObject("im:artist")?.optString("label").orEmpty() to title
        }
    }

    // ---------------------------------------------------------- listeler, benzerler

    /** "tr" = Apple Music Türkiye, "world" = Deezer dünya listesi. */
    fun charts(scope: String, limit: Int = 50): List<Pair<String, String>> = cached("charts|$scope|$limit", 3600) {
        if (scope == "world") list(dz("chart/0/tracks", "limit" to limit).optJSONArray("data"))
            .filter { it.optString("title").isNotBlank() }.map(::brief)
        else appleTopTr(limit)
    }

    /** Deezer ve ListenBrainz birleşik: ikisinin de benzer dediği sanatçılar öne çıkar. */
    fun similarArtists(name: String, limit: Int = 12): List<Pair<String, Double>> {
        val fd = pool.submit(Callable { try { dzSimilarArtists(name, 25) } catch (e: Exception) { emptyList() } })
        val fb = lbPool.submit(Callable { try { lbSimilarArtists(name) } catch (e: Exception) { emptyList() } })
        // ListenBrainz yetişmezse yalnızca Deezer; iş sürer ve sonucu bir sonraki sefer için önbelleğe girer
        val lb = try { fb.get(8, TimeUnit.SECONDS) } catch (e: Exception) { emptyList() }
        val lists = listOf(fd.get(), lb)
        val weights = listOf(1.0, 0.6)
        val score = LinkedHashMap<String, Double>()
        val label = HashMap<String, String>()
        val per = listOf(HashMap<String, Double>(), HashMap())
        val self = norm(name)
        lists.forEachIndexed { i, lst ->
            for ((n, m) in lst) {
                val k = norm(n)
                if (k.isEmpty() || k == self) continue
                per[i][k] = maxOf(per[i][k] ?: 0.0, m)
                score.merge(k, m * weights[i], Double::plus)
                label.putIfAbsent(k, n)
            }
        }
        for (k in per[0].keys intersect per[1].keys) score[k] = score.getValue(k) + 0.5 * minOf(per[0].getValue(k), per[1].getValue(k))
        return score.entries.sortedByDescending { it.value }.take(limit).map { label.getValue(it.key) to it.value }
    }

    /** Şarkıya benzerler: Deezer'ın sanatçı karışımı, azsa benzer sanatçıların sevilen şarkıları. */
    fun similarTracks(artist: String, title: String, limit: Int): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        val seen = HashSet<Pair<String, String>>()
        val selfKey = norm(artist) to norm(title)
        fun add(a: String, t: String) {
            val k = norm(a) to norm(t)
            if (a.isNotBlank() && t.isNotBlank() && k != selfKey && seen.add(k)) out += a to t
        }
        if (artist.isBlank()) return out
        artistMix(artist, limit).forEach { (a, t) -> add(a, t) }
        if (out.size < limit / 2) {
            for (name in listOf(artist) + similarArtists(artist, 8).map { it.first }) {
                if (out.size >= limit) break
                artistTop(name, 3).forEach { (a, t) -> add(a.ifBlank { name }, t) }
            }
        }
        return out.take(limit)
    }

    fun albumOf(artist: String, title: String): String? = try {
        findTrack(artist, title)?.optJSONObject("album")?.optString("title")?.takeIf { it.isNotBlank() }
    } catch (e: Exception) { null }

    private val artistGenres = ConcurrentHashMap<String, List<String>>()
    private val TURKISH_CHARS = Regex("[çğıöşüÇĞİÖŞÜ]")

    private fun albumGenres(track: JSONObject?): List<Pair<String, Int>> {
        val id = track?.optJSONObject("album")?.optLong("id")?.takeIf { it > 0 } ?: return emptyList()
        return list(dz("album/$id").optJSONObject("genres")?.optJSONArray("data"))
            .mapNotNull { g -> g.optString("name").takeIf { it.isNotBlank() }?.let { it to 100 } }
    }

    /**
     * Şarkının türü: önce Apple Music Türkiye'den (Türkçe türleri ayırıyor), bulunamazsa Deezer'daki albüm
     * türünden; şarkıya göre çıkmazsa sanatçıya göre. Adlarda Türkçe harf varsa "Pop" "Türkçe Pop" olur.
     */
    fun genreFor(artist: String, title: String): List<String> {
        if (artist.isBlank()) return emptyList()
        return try {
            val turkish = TURKISH_CHARS.containsMatchIn("$artist $title")
            genresFromTags(appleGenre("$artist $title".trim(), artist), turkish).let { if (it.isNotEmpty()) return it }
            if (title.isNotBlank()) {
                val found = genresFromTags(albumGenres(findTrack(artist, title)), turkish)
                if (found.isNotEmpty()) return found
            }
            val key = norm(artist)
            artistGenres[key] ?: run {
                genresFromTags(appleGenre(artist, artist), turkish).ifEmpty {
                    val top = artistTop(artist, 1).firstOrNull()
                    genresFromTags(albumGenres(top?.let { findTrack(it.first, it.second) }), turkish)
                }
            }.also {
                if (artistGenres.size > 5000) artistGenres.clear()
                artistGenres[key] = it
            }
        } catch (e: Exception) { emptyList() }
    }

    // --------------------------------------------------------------- ListenBrainz

    private const val LB_UA = "Gurfy/1.0 ( https://github.com/rdncgr/Gurfy )"
    private const val LB_ALGO = "session_based_days_7500_session_300_contribution_5_threshold_10_limit_100_filter_True_skip_30"
    private val mbidFile get() = File(Graph.appContext.filesDir, "mbid.json")
    private var mbids: JSONObject? = null
    private var mbLast = 0L

    private fun lbGet(url: String): JSONObject {
        val req = Request.Builder().url(url).header("User-Agent", LB_UA).header("Accept", "application/json").build()
        Local.http.newCall(req).execute().use { r ->
            if (r.code == 404) throw IOException("ListenBrainz kullanıcısı bulunamadı")
            if (r.code == 204) return JSONObject() // istatistik henüz hesaplanmadı
            if (!r.isSuccessful) throw IOException("ListenBrainz cevap vermedi (${r.code})")
            return JSONObject(r.body?.string().orEmpty())
        }
    }

    /** Sanatçının MusicBrainz kimliği; bulunamayan da kaydedilir. MusicBrainz saniyede bir istek ister. */
    @Synchronized
    private fun artistMbid(name: String): String? {
        val key = norm(name).ifEmpty { return null }
        val cache = mbids ?: (try { JSONObject(mbidFile.readText()) } catch (e: Exception) { JSONObject() }).also { mbids = it }
        if (cache.has(key)) return cache.optString(key).ifEmpty { null }
        var found: String? = null
        for (attempt in 0 until 3) {
            val wait = 1100 - (System.currentTimeMillis() - mbLast)
            if (wait > 0) Thread.sleep(wait)
            mbLast = System.currentTimeMillis()
            val url = "https://musicbrainz.org/ws/2/artist/".toHttpUrl().newBuilder()
                .addQueryParameter("query", "artist:\"$name\"").addQueryParameter("fmt", "json").addQueryParameter("limit", "3").build()
            val code: Int
            val body: String
            try {
                Local.http.newCall(Request.Builder().url(url).header("User-Agent", LB_UA).build()).execute().use { r ->
                    code = r.code
                    body = r.body?.string().orEmpty()
                }
            } catch (e: Exception) {
                return null // ağ hatası: kaydetme, sonra tekrar denensin
            }
            if (code == 503) { Thread.sleep(2000L + attempt * 2000L); continue }
            if (code != 200) return null
            for (a in list(JSONObject(body).optJSONArray("artists"))) {
                val names = listOf(a.optString("name")) + list(a.optJSONArray("aliases")).map { it.optString("name") }
                if (a.optInt("score") >= 90 && names.any { norm(it) == key }) { found = a.optString("id"); break }
            }
            cache.put(key, found ?: "")
            try { mbidFile.writeText(cache.toString()) } catch (e: Exception) { }
            return found
        }
        return null
    }

    private fun lbSimilarArtists(name: String): List<Pair<String, Double>> = cached("lb-similar|${norm(name)}", 7 * 24 * 3600) {
        val mbid = artistMbid(name) ?: return@cached emptyList<Pair<String, Double>>()
        val url = "https://labs.api.listenbrainz.org/similar-artists/json".toHttpUrl().newBuilder()
            .addQueryParameter("artist_mbids", mbid).addQueryParameter("algorithm", LB_ALGO).build()
        val rows = try {
            Local.http.newCall(Request.Builder().url(url).header("User-Agent", LB_UA).build()).execute().use { r ->
                if (r.code == 200) list(JSONArray(r.body?.string().orEmpty())) else emptyList()
            }
        } catch (e: Exception) { emptyList() }
        val ok = rows.filter { it.optString("name").isNotBlank() }
        val top = ok.maxOfOrNull { it.optDouble("score", 0.0) }?.takeIf { it > 0 } ?: 1.0
        ok.take(40).map { it.optString("name") to it.optDouble("score", 0.0) / top }
    }

    fun lbListenCount(user: String): JSONObject {
        val o = lbGet("https://api.listenbrainz.org/1/user/${enc(requireUser(user))}/listen-count")
        return JSONObject().put("name", user).put("listens", o.optJSONObject("payload")?.optInt("count") ?: 0)
    }

    /** ListenBrainz'in kullanıcıya her hafta hazırladığı keşif listesindeki şarkılar. */
    private fun lbExploration(user: String): List<JSONObject> = cached("lb-explore|${norm(user)}", 6 * 3600) {
        val lists = list(lbGet("https://api.listenbrainz.org/1/user/${enc(user)}/playlists/createdfor?count=25").optJSONArray("playlists"))
        val pick = lists.map { it.optJSONObject("playlist") }.firstOrNull { "exploration" in it?.optString("title").orEmpty().lowercase() }
            ?: return@cached emptyList<JSONObject>()
        val pid = pick.optString("identifier").trimEnd('/').substringAfterLast('/')
        list(lbGet("https://api.listenbrainz.org/1/playlist/$pid").optJSONObject("playlist")?.optJSONArray("track"))
            .filter { it.optString("title").isNotBlank() && it.optString("creator").isNotBlank() }
            .map { JSONObject().put("artist", it.optString("creator")).put("title", it.optString("title")).put("note", "ListenBrainz haftalık keşif") }
    }.map { JSONObject(it.toString()) }

    // ----------------------------------------------------- dinleme gönderme

    /** Dinlemeyi ListenBrainz'e gönderir (anahtar girilmişse). playingNow: "şu an çalıyor", sayılmaz. */
    fun submitListen(artist: String, title: String, album: String?, startedAtMs: Long, playingNow: Boolean) {
        val token = lbToken.ifBlank { return }
        val meta = JSONObject().put("artist_name", artist).put("track_name", title)
            .put("additional_info", JSONObject().put("media_player", "Gurfy").put("submission_client", "Gurfy"))
        if (!album.isNullOrBlank()) meta.put("release_name", album)
        val listen = JSONObject().put("track_metadata", meta)
        if (!playingNow) listen.put("listened_at", startedAtMs / 1000)
        val body = JSONObject().put("listen_type", if (playingNow) "playing_now" else "single").put("payload", JSONArray().put(listen))
        val req = Request.Builder().url("https://api.listenbrainz.org/1/submit-listens")
            .header("Authorization", "Token $token").header("User-Agent", LB_UA)
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        Local.http.newCall(req).execute().use { r ->
            if (r.code == 401) throw IOException("ListenBrainz anahtarı geçersiz")
            if (!r.isSuccessful) throw IOException("ListenBrainz dinlemeyi almadı (${r.code})")
        }
    }

    /** Anahtar geçerliyse sahibinin kullanıcı adı. */
    fun lbValidateToken(): String {
        val req = Request.Builder().url("https://api.listenbrainz.org/1/validate-token")
            .header("Authorization", "Token $lbToken").header("User-Agent", LB_UA).build()
        Local.http.newCall(req).execute().use { r ->
            val o = try { JSONObject(r.body?.string().orEmpty()) } catch (e: Exception) { JSONObject() }
            if (!o.optBoolean("valid")) throw IOException("ListenBrainz anahtarı geçersiz")
            return o.optString("user_name")
        }
    }

    // --------------------------------------------------------- kullanıcı geçmişi

    private fun requireUser(u: String): String = u.trim().ifBlank { throw IOException("ListenBrainz kullanıcı adı girilmemiş: Ayarlar > Bağlantılar") }

    /** Uygulamadaki dönem adları -> ListenBrainz aralıkları. */
    private val PERIODS = mapOf(
        "7day" to "week", "1month" to "month", "3month" to "quarter", "6month" to "half_yearly",
        "12month" to "year", "overall" to "all_time", "thisyear" to "this_year",
    )

    /** ListenBrainz istatistiği; 100'den fazlası sayfa sayfa alınır. */
    private fun lbStats(u: String, kind: String, period: String, count: Int): List<JSONObject> {
        val range = PERIODS[period] ?: "month"
        val key = kind.replace('-', '_')
        val out = mutableListOf<JSONObject>()
        while (out.size < count) {
            val n = minOf(100, count - out.size)
            val o = lbGet("https://api.listenbrainz.org/1/stats/user/${enc(u)}/$kind?range=$range&count=$n&offset=${out.size}")
            val rows = list(o.optJSONObject("payload")?.optJSONArray(key))
            out += rows
            if (rows.size < n) break
        }
        return out
    }

    fun topTracks(u: String, period: String, limit: Int): List<JSONObject> =
        lbStats(u, "recordings", period, limit).filter { it.optString("track_name").isNotBlank() }.map {
            JSONObject().put("artist", it.optString("artist_name")).put("title", it.optString("track_name"))
                .put("plays", it.optInt("listen_count"))
        }

    fun topArtists(u: String, period: String, limit: Int): List<JSONObject> =
        lbStats(u, "artists", period, limit).filter { it.optString("artist_name").isNotBlank() }.map {
            JSONObject().put("name", it.optString("artist_name")).put("plays", it.optInt("listen_count")).put("image", JSONObject.NULL)
        }

    private fun topAlbums(u: String, period: String, limit: Int): List<JSONObject> =
        lbStats(u, "release-groups", period, limit).filter { it.optString("release_group_name").isNotBlank() }.map {
            val mbid = it.optString("caa_release_mbid")
            JSONObject().put("name", it.optString("release_group_name")).put("artist", it.optString("artist_name"))
                .put("plays", it.optInt("listen_count"))
                .put("image", if (mbid.isNotBlank() && mbid != "null") "https://coverartarchive.org/release/$mbid/front-250" else JSONObject.NULL)
        }

    // İstatistik ekranının dönemleri. ListenBrainz'in "week"/"month"/"year" aralıkları son 7/30 gün değil, GEÇEN
    // takvim haftası/ayı/yılıdır (iki sekme aynı görünüyordu). Kısa dönemler dinlemelerden sayılır; yıl "bu yıl".
    private val ROLLING_DAYS = mapOf("7day" to 7, "1month" to 30)

    /** Son [days] günün dinlemeleri (yeniden eskiye). */
    private fun recentListens(u: String, days: Int, limit: Int = 10000): List<JSONObject> {
        val since = System.currentTimeMillis() / 1000 - days * 86400L
        val out = mutableListOf<JSONObject>()
        var maxTs: Long? = null
        while (out.size < limit) {
            val url = "https://api.listenbrainz.org/1/user/${enc(u)}/listens?count=1000" + (maxTs?.let { "&max_ts=$it" } ?: "")
            val rows = list(lbGet(url).optJSONObject("payload")?.optJSONArray("listens"))
            val fresh = rows.filter { it.optLong("listened_at") >= since }
            out += fresh
            if (rows.size < 1000 || fresh.size < rows.size) break
            maxTs = rows.last().optLong("listened_at")
        }
        return out
    }

    /** Dinlemelerden en çok dinlenen sanatçı, şarkı ve albümler (ListenBrainz istatistikleriyle aynı biçim). */
    private fun statsFromListens(listens: List<JSONObject>): Triple<List<JSONObject>, List<JSONObject>, List<JSONObject>> {
        val artists = LinkedHashMap<String, JSONObject>()
        val tracks = LinkedHashMap<String, JSONObject>()
        val albums = LinkedHashMap<String, JSONObject>()
        fun JSONObject.bump() = put("plays", optInt("plays") + 1)
        for (l in listens) {
            val tm = l.optJSONObject("track_metadata") ?: continue
            val artist = tm.optString("artist_name").takeIf { it.isNotBlank() && it != "null" } ?: continue
            val title = tm.optString("track_name").takeIf { it.isNotBlank() && it != "null" }
            val album = tm.optString("release_name").takeIf { it.isNotBlank() && it != "null" }
            val caa = tm.optJSONObject("mbid_mapping")?.optString("caa_release_mbid")?.takeIf { it.isNotBlank() && it != "null" }
            artists.getOrPut(norm(artist)) {
                JSONObject().put("name", artist).put("plays", 0).put("image", JSONObject.NULL)
            }.bump()
            if (title != null) tracks.getOrPut(norm(artist) + "|" + norm(title)) {
                JSONObject().put("artist", artist).put("title", title).put("plays", 0)
            }.bump()
            if (album != null) {
                val b = albums.getOrPut(norm(artist) + "|" + norm(album)) {
                    JSONObject().put("name", album).put("artist", artist).put("plays", 0).put("image", JSONObject.NULL)
                }.bump()
                if (caa != null && b.isNull("image")) b.put("image", "https://coverartarchive.org/release/$caa/front-250")
            }
        }
        fun top(m: Map<String, JSONObject>, n: Int) = m.values.sortedByDescending { it.optInt("plays") }.take(n)
        return Triple(top(artists, 10), top(tracks, 25), top(albums, 10))
    }

    /** Bu takvim yılındaki dinleme sayısı (dinleme etkinliğinde geçen yılın ayları da gelir, atlanır). */
    private fun listensThisYear(u: String): Int {
        val start = java.util.Calendar.getInstance().apply {
            set(get(java.util.Calendar.YEAR), java.util.Calendar.JANUARY, 1, 0, 0, 0)
        }.timeInMillis / 1000
        val rows = list(
            lbGet("https://api.listenbrainz.org/1/stats/user/${enc(u)}/listening-activity?range=this_year")
                .optJSONObject("payload")?.optJSONArray("listening_activity"),
        )
        return rows.filter { it.optLong("from_ts") >= start }.sumOf { it.optInt("listen_count") }
    }

    /**
     * En çok dinlenenler. Dönem: 7day (son 7 gün), 1month (son 30 gün), 12month (bu yıl), overall (tümü).
     * Toplam da seçilen dönemin dinleme sayısıdır.
     */
    fun stats(uIn: String, periodIn: String): JSONObject {
        val u = requireUser(uIn)
        val period = periodIn.takeIf { it in PERIODS } ?: "1month"
        return cached("stats|${norm(u)}|$period", 600) {
            val days = ROLLING_DAYS[period]
            val total: Int
            val artists: List<JSONObject>
            val tracks: List<JSONObject>
            val albums: List<JSONObject>
            if (days != null) {
                val listens = recentListens(u, days)
                val (a, t, b) = statsFromListens(listens)
                total = listens.size; artists = a; tracks = t; albums = b
            } else {
                val lbPeriod = if (period == "12month") "thisyear" else period
                val fu = pool.submit(Callable { if (period == "12month") listensThisYear(u) else lbListenCount(u).optInt("listens") })
                val fa = pool.submit(Callable { topArtists(u, lbPeriod, 10) })
                val ft = pool.submit(Callable { topTracks(u, lbPeriod, 25) })
                val fb = pool.submit(Callable { topAlbums(u, lbPeriod, 10) })
                total = fu.get(); artists = fa.get(); tracks = ft.get(); albums = fb.get()
            }
            JSONObject().put("user", u).put("period", period).put("total", total)
                .put("artists", JSONArray(artists)).put("tracks", JSONArray(Local.library.withLibrary(tracks)))
                .put("albums", JSONArray(albums))
        }
    }

    fun topLibrary(uIn: String, periodIn: String, limitIn: Int): JSONObject {
        val u = requireUser(uIn)
        val period = periodIn.takeIf { it in PERIODS } ?: "1month"
        val limit = limitIn.coerceIn(5, 100)
        val tracks = cached("top-library|${norm(u)}|$period|$limit", 3600) {
            Local.library.withLibrary(topTracks(u, period, limit)).filter { it.optBoolean("in_library") }
        }
        return JSONObject().put("tracks", JSONArray(tracks))
    }

    fun forgotten(uIn: String, limitIn: Int): JSONObject {
        val u = requireUser(uIn)
        val limit = limitIn.coerceIn(5, 100)
        val tracks = cached("forgotten|${norm(u)}|$limit", 6 * 3600) {
            val fo = pool.submit(Callable { topTracks(u, "overall", 300) })
            val fr = pool.submit(Callable { topTracks(u, "3month", 500) })
            val heard = fr.get().map { norm(it.optString("artist")) to norm(it.optString("title")) }.toSet()
            val cands = fo.get().filter {
                it.optInt("plays") >= 3 && (norm(it.optString("artist")) to norm(it.optString("title"))) !in heard
            }
            Local.library.withLibrary(cands.take(limit * 2)).filter { it.optBoolean("in_library") }.take(limit)
        }
        return JSONObject().put("tracks", JSONArray(tracks))
    }

    /** Son 1 ay ve 1 yılda en çok dinlenen sanatçılara benzeyen, az dinlenmiş sanatçıların sevilen şarkıları
     *  + ListenBrainz'in haftalık keşif listesi. */
    fun recommend(uIn: String, limitIn: Int, refresh: Boolean): JSONObject {
        val u = requireUser(uIn)
        val limit = limitIn.coerceIn(5, 80)
        val key = "recommend|${norm(u)}|$limit"
        if (refresh) {
            forget(key)
            forget("lb-explore|${norm(u)}")
        }
        val tracks: List<JSONObject> = cached(key, 6 * 3600) { buildRecommend(u, limit) }
        val lb = try {
            Local.library.withLibrary(lbExploration(u).take(limit)).filter { !it.optBoolean("in_library") }
        } catch (e: Exception) { emptyList() }
        // İki kaynağı sırayla karıştır, aynı şarkıyı bir kez göster
        val seen = HashSet<Pair<String, String>>()
        val mixed = mutableListOf<JSONObject>()
        for (i in 0 until maxOf(tracks.size, lb.size)) {
            for (t in listOfNotNull(tracks.getOrNull(i), lb.getOrNull(i))) {
                if (seen.add(norm(t.optString("artist")) to norm(t.optString("title")))) mixed += t
            }
        }
        return JSONObject().put("tracks", JSONArray(mixed.take(limit)))
    }

    private fun buildRecommend(u: String, limit: Int): List<JSONObject> {
        val recent = topArtists(u, "1month", 10)
        val year = topArtists(u, "12month", 15)
        val known = topArtists(u, "overall", 150).map { norm(it.optString("name")) }.toSet()
        // Ağırlık: son ay daha önemli
        val seeds = LinkedHashMap<String, Double>()
        recent.forEachIndexed { i, a -> seeds.merge(a.optString("name"), 2.0 - i * 0.1, Double::plus) }
        year.forEachIndexed { i, a -> seeds.merge(a.optString("name"), 1.0 - i * 0.05, Double::plus) }
        val seedList = seeds.entries.sortedByDescending { it.value }.take(15).map { it.key }
        val sims = parallel(seedList) { similarArtists(it, 12) }
        val score = LinkedHashMap<String, Double>()
        val because = HashMap<String, String>()
        seedList.zip(sims).forEach { (seed, lst) ->
            for ((name, match) in lst) {
                if (name.isBlank() || norm(name) in known) continue
                score.merge(name, match * seeds.getValue(seed), Double::plus)
                because.putIfAbsent(name, seed)
            }
        }
        val picks = score.entries.sortedByDescending { it.value }.take(maxOf(8, limit / 3)).map { it.key }
        val perArtist = parallel(picks) { name ->
            try { artistTop(name, 5) } catch (e: Exception) { emptyList() }.map { (a, t) ->
                JSONObject().put("artist", a.ifBlank { name }).put("title", t).put("because", because[name].orEmpty())
            }
        }
        // Her sanatçıdan sırayla birer şarkı (çeşitlilik)
        val out = mutableListOf<JSONObject>()
        var i = 0
        while (out.size < limit * 2 && perArtist.any { i < it.size }) {
            perArtist.forEach { if (i < it.size) out += it[i] }
            i++
        }
        return Local.library.withLibrary(out).filter { !it.optBoolean("in_library") }.take(limit)
    }
}
