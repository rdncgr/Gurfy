# Gurfy Sync

![Gurfy Sync: Kendi müzik arşivin, cebinde.](docs/kapak.png)

**Kendi müzik arşivini cebine taşıyan Android müzik uygulaması.**

Gurfy Sync, evdeki sunucunda duran müzik arşivini ([Navidrome](https://www.navidrome.org/)) telefonundan
dinlemeni sağlar. Spotify ya da YouTube Music gibi aylık abonelik ödemezsin; müzik senin
diskinde durur. Gurfy Sync bunun üstüne de keşfi kolaylaştırır: sevdiğin şarkılara benzerlerini bulur,
radyoda duyduğun şarkıyı tanır ve tek dokunuşla arşivine ekler.

## Ekran görüntüleri

<table>
  <tr>
    <td align="center"><img src="docs/ekran/1-ana-sayfa.jpg" width="240" alt="Ana sayfa"><br><sub>Ana sayfa</sub></td>
    <td align="center"><img src="docs/ekran/2-simdi-caliyor.jpg" width="240" alt="Şimdi çalıyor"><br><sub>Şimdi çalıyor</sub></td>
    <td align="center"><img src="docs/ekran/3-kesfet.webp" width="240" alt="Keşfet: sana özel öneriler"><br><sub>Keşfet: sana özel öneriler</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/ekran/4-radyolar.webp" width="240" alt="Radyolar"><br><sub>Radyolar</sub></td>
    <td align="center"><img src="docs/ekran/5-radyo-sarki-tanima.webp" width="240" alt="Radyoda şarkı tanıma"><br><sub>Radyoda şarkı tanıma</sub></td>
    <td align="center"><img src="docs/ekran/6-ayarlar.webp" width="240" alt="Ayarlar"><br><sub>Ayarlar</sub></td>
  </tr>
</table>

## Neler yapabilirsin?

### 🎵 Dinle
- Albüm, sanatçı, tür ve çalma listelerine göre düzenlenmiş kütüphane
- Ekran kapalıyken ve başka uygulamadayken kesintisiz çalma
- Telefona indirip internetsiz dinleme; en çok dinlediklerin kendiliğinden telefona iner
- Telefonun kendi müzikleri de "Telefondakiler" ekranında, arşivden indirilenlerle birlikte çalınır
- Tekrar (kapalı / liste / tek şarkı), karışık çalma ve şarkılar arası yumuşak geçiş (crossfade)
- **Sana özel karışık:** favorilerin, sık dinlediklerin, sevdiğin türler ve uzun süredir
  açmadıkların karışık bir listede. Sürekli geçtiğin şarkılar listeye bir daha girmez.
- Şarkıların türünü elle ekleme ve değiştirme
- Ayarların sunucuda yedeklenir: uygulamayı silip yeniden kurunca servis parolasını girmen yeter

### 📻 Radyo
- Türkiye'nin radyoları ve dünyanın en çok dinlenen 50 radyosu, tek listede ve aranabilir
- Favori radyolar, istasyonlar arasında ileri/geri geçiş, rastgele radyo
- Yayında çalan şarkının adı ekranda
- **Bu şarkı ne?** Radyoda çalan şarkıyı tanır, tek dokunuşla arşivine indirir.
- **Şarkı bulma topu:** Ana sayfadaki kulak simgesi, diğer uygulamaların üzerinde duran bir top açar. Instagram ya da
  başka bir uygulamada müzik çalarken topa dokununca iki seçenek çıkar: **Telefon sesi** (Android'in ekran kaydı izni penceresiyle cihazın
  çaldığı ses) ya da **Mikrofon**. Ses 11 sn dinlenir,
  sunucu Shazam'a sorar (`/recognize/audio`) ve şarkı tek dokunuşla indirilir. Top istenen yere sürüklenir,
  alttaki X'e bırakılınca kapanır.
  Tanınan şarkılar "Radyoda duyduklarım" listesinde birikir.

### 🔍 Keşfet
- Kütüphanede, radyolarda ve internette aynı anda arama; arşivinde olmayanları önce dinleyip sonra indirme
- Çalan şarkıya benzerler ve popüler listeler
- Spotify ve YouTube listelerini bağlantısıyla içeri aktarma; eksik şarkılar arşive iner
- İndirmelerin durumunu takip etme, hatalıları tekrar deneme

### 📊 ListenBrainz, Deezer ve Apple Music
- Dinleme geçmişin [ListenBrainz](https://listenbrainz.org)'den okunur (Navidrome dinlemeleri oraya gönderir):
  geçmişe göre öneriler, "Unuttukların" listesi, dinleme istatistiklerin ve haftalık keşif listen
- Arama, benzer sanatçılar ve sevilen şarkılar Deezer'dan; benzer sanatçılarda ListenBrainz de katılır,
  ikisinin de önerdiği sanatçılar öne çıkar
- Popüler listeler: Türkiye Apple Music'ten, dünya Deezer'dan; türler Apple Music Türkiye'den
  ("Türkçe Pop", "Arabesk", "Türk Halk Müziği"…)
- Hiçbiri anahtar istemez. Last.fm 1 Aralık 2026'dan beri okumada ücretli üyelik istediği için kullanılmıyor;
  eski Last.fm geçmişini ListenBrainz'e [aktarabilirsin](https://listenbrainz.org/settings/import/)

## Nasıl çalışır?

Gurfy Sync iki parçadan oluşur:

| Parça | Nerede çalışır | Ne yapar |
|---|---|---|
| **Uygulama** | Android telefon | Dinleme, radyo, arama, keşif, indirme takibi |
| **Gurfy servisi** | Ev sunucun (Navidrome'un yanında) | Şarkı bulur ve indirir, etiketler, türünü yazar, radyodaki şarkıyı tanır |

Yalnızca dinlemek için Navidrome yeterli. İndirme, benzer şarkılar, radyoda şarkı tanıma ve
geçmişe göre öneriler için Gurfy servisi gerekir.

## Gerekenler

- Android 8.0 veya üstü bir telefon
- Kurulu ve çalışan bir [Navidrome](https://www.navidrome.org/) sunucusu
- Gurfy servisi için Docker çalıştırabilen bir sunucu (ZimaOS, CasaOS, Unraid, düz Docker…)
  (benzer şarkılar ve türler için)

## Kurulum

### 1. Uygulamayı yükle
[Releases](../../releases) bölümündeki en yeni `gurfy-sync-X.Y.apk` dosyasını telefonuna indirip aç.
Telefon "bilinmeyen kaynak" izni isterse ver. Yeni sürümler eskisinin üzerine kurulur;
ayarların ve indirdiklerin silinmez.

### 2. Gurfy servisini kur (isteğe bağlı ama önerilir)
1. [`server/app.py`](server/app.py) dosyasını indir (sayfada sağ üstteki indirme düğmesi). ZimaOS'ta
   **Dosyalar** uygulamasıyla `/DATA/AppData` altında `gurfy-servis` adında bir klasör aç ve `app.py`'yi
   içine yükle. Sonuç: `/DATA/AppData/gurfy-servis/app.py`.
2. [`server/zimaos-app.yaml`](server/zimaos-app.yaml) dosyasındaki **DEĞİŞTİR** yazan satırları doldur:
   servis parolası (`API_KEY`, kendin belirlersin), Navidrome kullanıcı adı ve parolası, müzik klasörü.
   Müzik klasörü Navidrome'unkiyle **aynı** olmalı.
3. ZimaOS'ta **Özelleştirilmiş Uygulama Yükle > İçe aktar** ile YAML'ı yapıştır.
   Başka bir sistemde `docker compose up -d` yeterli.
4. İlk açılış 1-2 dakika sürer. Sonra ZimaOS'ta Gurfy Servis simgesine tıkla ya da tarayıcıda
   `http://SUNUCU-ADRESİ:8099` adresini aç. "Gurfy servisi çalışıyor" sayfası açılır: uygulamaya yazacağın
   adresi ve servisin durumunu (Navidrome, Deezer, YouTube, şarkı tanıma) yeşil / kırmızı olarak gösterir.

**Servisi güncellemek:** yeni `app.py`'yi indirip `/DATA/AppData/gurfy-servis/app.py`'nin üzerine yaz,
sonra ZimaOS'ta Gurfy Servis'i yeniden başlat. Ayarların ve indirme kuyruğun aynı klasörde durur, silinmez.

### 3. Uygulamayı bağla
Uygulamada **Ayarlar > Bağlantılar**:
- **Sunucu adresi:** Navidrome ve Gurfy servisi aynı sunucuda olduğu için bir kez yazılır. Ev dışından da
  dinlemek için [Tailscale](https://tailscale.com) gibi bir VPN ile sunucunun VPN adresini yaz (`100.x.x.x`);
  bu adres evde de dışarıda da çalışır.
- **Navidrome portu:** `4533`; **kullanıcı adı / parola:** Navidrome hesabın
- **Gurfy servisi portu:** `8099` (boş bırakılırsa servis kullanılmaz)
- **Servis parolası:** YAML'da `API_KEY` olarak belirlediğin parola
- **ListenBrainz kullanıcı adı:** isteğe bağlı, öneriler ve istatistikler için (Navidrome'da da
  Kişisel ayarlar > ListenBrainz'e anahtarını gir ki dinlemeler oraya gitsin)

Bağlantıların durumu aynı ekranda yeşil / kırmızı olarak görünür.

## Sık sorulanlar

**Radyolar nereden geliyor?**
[radio-browser.info](https://www.radio-browser.info/) üzerinden, güncel yayın adresleriyle. Liste günde bir yenilenir.
Bozuk bir adresi düzeltmek ya da listede olmayan bir radyo eklemek için servis klasörüne
`radyolar-ozel.json` yaz:
`[{"name": "Radyo Adı", "url": "https://yayın-adresi"}, {"name": "İstemediğim Radyo", "hidden": true}]`

**Şarkılar arşive nasıl iniyor?**
Servis şarkıyı YouTube'dan en iyi kalitede indirir; kapak, albüm ve tür bilgisini yazıp
`Sanatçı/Albüm/Şarkı.m4a` düzeninde müzik klasörüne koyar, ardından Navidrome'u taratır.
YouTube'un engeline takılmamak için indirmeler sırayla ve aralarında 20–30 saniye beklenerek yapılır.

**Eski şarkılarımın türü boş, ne yapabilirim?**
Kütüphane > Türler > **Otomatik tür ekle** düğmesi türü boş şarkılara Apple Music ve Deezer'dan tür yazar.
Türü dolu olanlara dokunmaz. Tek bir şarkının türünü eklemek ya da değiştirmek için şarkının ⋮ menüsündeki **Türü düzenle**'yi kullan.

**Telefondan sildiğim şarkı tekrar iniyor mu?**
Hayır. Telefondan silinen şarkı otomatik indirmeye bir daha alınmaz. Şarkıyı sunucudan da silmek
istersen şarkının menüsünde **Sunucudan sil** seçeneği var.

**YouTube bir şeyi değiştirirse nasıl haberim olur?**
Servis 6 saatte bir kendini sınar: YouTube'da bir şarkı arar ve ses akışını çözer, Shazam'ın (şarkı tanıma)
yanıt verip vermediğine bakar, yt-dlp'nin ve Gurfy'nin kullandığı NewPipeExtractor'ın yeni sürümü çıkmış mı bakar.
Sonuç servis sayfasında ("YouTube denetimi", "Shazam denetimi") görünür; `http://SUNUCU-ADRESİ:8099/youtube/status` son 30 denetimin geçmişini verir. Aralık YAML'da
`YOUTUBE_WATCH_HOURS` ile değişir. yt-dlp güncellemesi için konteyneri yeniden başlatmak yeter.
Uygulamalar da açılışta GitHub'daki yeni sürüme bakar ve varsa indirme bağlantısını sunar.

**Gizli Spotify / YouTube listelerimi aktarabilir miyim?**
Hayır, yalnızca herkese açık listeler okunabilir. Spotify listelerinin ilk ~100 şarkısı anahtarsız gelir.
Daha uzun listeler için YAML'a `SPOTIFY_CLIENT_ID` ve `SPOTIFY_CLIENT_SECRET` ekleyebilirsin.

## Geliştiriciler için

> Bu depoda ikinci bir uygulama da var: [`gurfy/`](gurfy/README.md) klasöründeki **Gurfy**,
> aynı arayüzle ama sunucu gerektirmeden her şeyi telefonda yapar (ayrı paket, ayrı sürümler).
> Ekranlar iki uygulamada ortak: `shared/` modülü. Gurfy Sync'e özel veri katmanı `app/`, Gurfy'ninki `gurfy/app/`.

- Uygulama: Kotlin, Jetpack Compose, Media3 (ExoPlayer). Servis: Python, FastAPI, yt-dlp, shazamio.
- `main` dalına her gönderimde GitHub Actions APK'yı derleyip Releases'a koyar.
- İmza anahtarı depoda tutulmaz. Kendi kopyanda Settings > Secrets and variables > Actions altına
  `KEYSTORE_BASE64` adıyla anahtar dosyasının base64 halini ekle (`base64 -w0 debug.keystore`).
  Aynı anahtarla imzalanmayan APK eskisinin üzerine kurulmaz.

## Lisans

[GPL-3.0](LICENSE). Gurfy, GPL-3.0 lisanslı NewPipeExtractor'ı kullandığı için depo da bu lisansla açıktır.
