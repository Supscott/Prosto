<div align="center">

[English](README.md) · [Русский](README.ru.md) · [Español](README.es.md) · [Deutsch](README.de.md) · [Français](README.fr.md) · [Português (Brasil)](README.pt-BR.md) · **Türkçe**

<picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/hero.png"><img src="assets/readme/light/hero.png" alt="Prosto, Android için bir tarayıcı: sekmelerin hep gözünün önünde. Tek elle, hızlı, gizli." width="100%"></picture>

# Prosto

**Sekmelerini gözünün önünde tutan, Material 3 arayüzlü, ücretsiz ve açık kaynaklı bir Android tarayıcısı.**

<p align="center">
  <a href="https://github.com/Supscott/Prosto/releases/latest/download/prosto.apk"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/download-apk.svg"><img src="assets/readme/light/download-apk.svg" alt="prosto.apk dosyasını indir" width="31%"></picture></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Supscott/Prosto"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/obtainium.svg"><img src="assets/readme/light/obtainium.svg" alt="Obtainium ile edin" width="31%"></picture></a>
  <a href="https://prostobrowser.com/tr/testers"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/google-play.svg"><img src="assets/readme/light/google-play.svg" alt="Google Play’deki kapalı teste katıl" width="31%"></picture></a>
  <br>
  <a href="https://prostobrowser.com/tr"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/website.svg"><img src="assets/readme/light/website.svg" alt="Web sitesi: prostobrowser.com" width="31%"></picture></a>
  <a href="https://ko-fi.com/jestk"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/ko-fi.svg"><img src="assets/readme/light/ko-fi.svg" alt="Ko-fi’de destekle" width="31%"></picture></a>
  <a href="https://github.com/Supscott/Prosto/issues"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/report-issue.svg"><img src="assets/readme/light/report-issue.svg" alt="Sorun bildir" width="31%"></picture></a>
</p>

[![Release](https://img.shields.io/github/v/release/Supscott/Prosto?style=flat-square&color=0B57D0&label=Release)](https://github.com/Supscott/Prosto/releases)
[![License: GPL v3](https://img.shields.io/badge/License-GPL_v3-3B82F6.svg?style=flat-square)](https://www.gnu.org/licenses/gpl-3.0)
[![Android Min SDK](<https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-34D399.svg?style=flat-square>)](https://developer.android.com/about/versions/oreo)
[![Material 3](https://img.shields.io/badge/Material-3-0B57D0.svg?style=flat-square&logo=materialdesign&logoColor=white)](https://m3.material.io)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202025.12-4285F4.svg?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![PRs Welcome](https://img.shields.io/badge/PRs-welcome-brightgreen.svg?style=flat-square)](CONTRIBUTING.md)

[Ekran görüntüleri](#ekran-görüntüleri) · [Özellikler](#özellikler) · [Kurulum](#kurulum) · [Gizlilik](#gizlilik) · [Bilinen sınırlamalar](#bilinen-sınırlamalar) · [Derleme](#kaynaktan-derleme) · [Katkıda bulunma](#katkıda-bulunma)

<sub>Prosto işine yarıyorsa bir ⭐ başkalarının da bulmasına yardım eder.</sub>

</div>

**Prosto, çok sayıda sekmeyi açık tutanlar için.** Ekranın altındaki dock hepsini gösterir; tek elle, bir dokunuş ya da kaydırmayla geçiş yaparsın. Reklamlar ve izleyiciler, standart filtre listeleri kullanan gerçek bir motorla engellenir ve uygulama telemetri göndermez. Yapay zekâ özelliği yoktur.

❄️ **Yılbaşı teması 10 Ocak’a kadar açık.** Ana sayfada ve dock’un arkasında kar yağar, etkin sekmenin altında bir ışık süsü asılıdır ve diğer sekmeler ağaç süsüne dönüşür. Kapatmak ya da yeniden açmak için ana sayfadaki kar tanesine dokun.

---

## Kısaca

|                                 |                                                                               |
| :------------------------------ | :---------------------------------------------------------------------------- |
| **Platform**                    | Android 8.0+ (API 26), telefonlar                                             |
| **Motor**                       | Android System WebView                                                        |
| **Arayüz**                      | Jetpack Compose, Material 3, açık ve koyu tema, çalışma alanı başına ya da duvar kâğıdından renk |
| **Reklam ve izleyici engelleme** | EasyList, EasyPrivacy, uBlock Origin ve AdGuard listeleriyle [adblock-rust](https://github.com/brave/adblock-rust), ayrıca 30 dil için filtreler |
| **Telemetri**                   | Yok                                                                           |
| **Yapay zekâ**                  | Yok                                                                           |
| **Diller**                      | İngilizce, Rusça, İspanyolca, Almanca, Fransızca, Portekizce (Brezilya), Türkçe |
| **Fiyat ve lisans**             | Ücretsiz, GPL-3.0                                                             |

---

## Ekran görüntüleri

<table>
  <tr>
    <td align="center" width="33%">
      <img src="assets/home-light.png" alt="Açık temada ana sayfa: koruma istatistikleri, favoriler ve sekme dock’u" width="240" /><br/><sub>Açık tema</sub>
    </td>
    <td align="center" width="33%">
      <img src="assets/home-dark.png" alt="Koyu temada ana sayfa: koruma istatistikleri, favoriler ve sekme dock’u" width="240" /><br/><sub>Koyu tema</sub>
    </td>
    <td align="center" width="33%">
      <img src="assets/settings-dark.png" alt="Ayarlar: hızlı anahtar kutucukları ve kategori listesi" width="240" /><br/><sub>Ayarlar</sub>
    </td>
  </tr>
</table>

---

## Özellikler

<table>
  <tr>
    <td valign="top" width="33%">
      <h4>Sekmelerin hep dock’ta</h4>
      Geçmek için sekmeye dokun, menü için dock’u yukarı kaydır. Yay fiziğiyle sürükleyip sırala ya da bir sekmeyi dock’tan yukarı çekerek kapat; geri alabilirsin. Dock aşağı kaydırırken gizlenir, hafif bir yukarı hareketle geri gelir.
    </td>
    <td valign="top" width="33%">
      <h4>Çalışma alanları işlerini ayırır</h4>
      Her çalışma alanının kendi sekmeleri, favorileri ve geçmişi vardır; çerezler ve oturumlar ayrıdır. Alan başına bir renk seç ya da duvar kâğıdının renklerini al (Material You, Android 12+), bütün arayüz ona uyar. Dock’u yukarı çekip bırak ve Android’in son uygulamalar ekranı gibi bir döngüden seç.
    </td>
    <td valign="top" width="33%">
      <h4>Klasörler yerinde açılır</h4>
      Sekmeleri dock’ta ve sekme ızgarasında klasörlerde topla. Izgarada klasör bir pencere açmadan olduğu yerde açılır. Aynı siteden üç ya da daha fazla sekme açıkken Prosto onları gruplamayı önerir.
    </td>
  </tr>
  <tr>
    <td align="center">
      <a href="assets/dock.gif"><img src="assets/dock.gif" alt="Dock’ta sekme değiştirme, sıralama ve kapatma" width="240" /></a>
    </td>
    <td align="center">
      <a href="assets/workspaces.gif"><img src="assets/workspaces.gif" alt="Döngüden çalışma alanı seçmek için dock’u yukarı çekip bırakma" width="240" /></a>
    </td>
    <td align="center">
      <a href="assets/folders.gif"><img src="assets/folders.gif" alt="Sekme ızgarasında bir klasörü açıp kapatma" width="240" /></a>
    </td>
  </tr>
</table>

### Dahası

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/dock-layouts.png"><img src="assets/readme/light/dock-layouts.png" alt="Dock başparmağının olduğu yerde: dört yerleşim; adres sekmede, üstte, dock üstte ve adres altta" width="100%"></picture>
  <br><br>
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/mini-player.png"><img src="assets/readme/light/mini-player.png" alt="Sekme menüsünde mini oynatıcı: sesli bir sekmeye uzun basınca oynat, duraklat ve parça düğmeleri" width="100%"></picture>
  <br><br>
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/user-scripts.png"><img src="assets/readme/light/user-scripts.png" alt="Kendi betiklerin: Ayarlar’dan yazarak ya da dosyadan kullanıcı betiği ekle ve nerede çalışacağını seç" width="100%"></picture>
</p>

### Bir de

- **Ana sayfa:** favorilerinin altında bir arama alanı ve sık ziyaret ettiğin en çok sekiz site. Her çalışma alanına 10 adede kadar duvar kâğıdı ver; yeni sekmeler bunları sırayla kullanır. Tamamlanan indirme ve uygulama güncellemesi orada kart olarak görünür. Günde en fazla bir kez, bir kart henüz denemediğin bir özelliği gösterebilir; bu ipuçları kartın üzerinden ya da Ayarlar’dan kapatılır.
- **Sekme menüsü:** bir sekmeye uzun bas; üst sıradan kapat ya da yenile, bağlantısını kopyala veya paylaş, sayfada metin ara, favorilere ya da telefonun ana ekranına ekle, arka planda dondur, site ayarlarını değiştir, klasöre koy, başka çalışma alanına taşı ya da sesini kapat. Bir sekme ses çalarken dock’ta “+” yanında bir düğme belirir: oynat, duraklat, parça düğmeleri ve ilerleme çubuğu olan bir mini oynatıcı açar.
- **Kamera, mikrofon ve konum:** bir site kullanmadan önce Prosto sorar. Bir kez ya da her zaman izin ver veya engelle; erişimi Ayarlar’dan geri al.
- **Geçmiş:** dock menüsünden, güne ya da siteye göre açılır. Her çalışma alanı kendi geçmişini tutar.
- **Sertifika hataları:** geçersiz sertifikalı bir sayfa açılmaz. Prosto sertifikanın neden reddedildiğini ve kimin verdiğini söyler, geri dönmeyi önerir, başka bir ağda yenileyebilir ya da Android’in Özel DNS ayarına götürür.
- **Çökmeler:** bir sayfanın işlemi çökse de tarayıcı ayakta kalır. Tekrar tekrar çökerse sonsuz yenileme yerine bir ekran gösterilir.
- **Geçiş anahtarları:** telefonunun parola yöneticisi üzerinden passkey ile oturum aç. Bazı yöneticiler önce tarayıcıya güvenmeni ister (Bitwarden gibi). Google Şifre Yöneticisi henüz Prosto’yu kabul etmiyor.
- **Gizli sekmeler:** “+” düğmesine uzun bas ve gizli sekme seç. Ayrı bir profilde çalışır, çerezlerini ve verilerini ayrı tutar, geçmiş kaydetmez, ekran görüntüsünü engeller ve kapatınca silinir. Mor bir dock ve maske simgesi içinde olduğunu gösterir.
- **Temiz başlangıç:** 30 dakikadan sonra döndüğünde yeni bir sekme seni bekler; bir bildirim de son sekmeye götürür.
- **Anında yükleme:** önceden ısıtılmış motor ve ön bağlantı sayfaları hemen başlatır. Sekme geçmişi geri yüklenir, geri/ileri önbelleği Geri’yi anlık yapar ve yeni sayfa çizilene kadar önceki görüntü ekranda kalır, beyaz parlama olmaz.
- **Arama:** adres çubuğunda arama motorları arasında kaydır ya da yazarken önekle değiştir (`g <sorgu>`, `d <sorgu>`, `k <sorgu>`). Otomatik tamamlama geçmişinden gelir; sayfanın zaten açık olduğu sekmeye kısayol vardır. Açarsan arama motorun da öneri ekler. Kendi URL şablonlarınla arama motoru ekleyebilirsin.
- **Reklam ve izleyici engelleme:** istekleri, uygulamaya derlenmiş olan Brave motoru [adblock-rust](https://github.com/brave/adblock-rust) süzer. EasyList, EasyPrivacy, uBlock Origin filtreleri ile AdGuard mobil ve izleme listelerini kullanır ve arka planda günceller. RU AdList ve EasyList Germany gibi 30 başka dildeki siteler için filtreler telefonunun diline göre indirilir ya da Ayarlar’dan seçilir. Adresiyle kendi filtre listeni ekleyebilirsin.
- **Kozmetik filtreler ve scriptlet’ler:** reklam alanları sayfa düzeni zıplamadan gizlenir; uBlock Origin scriptlet’leri gereken sitelerde çalışır.
- **Açılır pencereler, çerez bildirimleri, istisnalar:** popup ve popunder engellenir, “Bu sitede izin ver” tek dokunuş uzakta. Çerez bildirimleri izleme çerezleri reddedilerek kapatılır (kapatılabilir). Her çalışma alanının kendi izin listesi vardır ve ana sayfa engellenenleri canlı gösterir.
- **Siteler çalışmaya devam eder:** engelleme ve eklenen betikler oturum açma sayfalarına ve Cloudflare güvenlik kontrollerine dokunmaz.
- **Video:** YouTube videolarını dikkat dağıtmayan, reklamsız temiz oynatıcıda aç. Ekran kapalıyken ses ve video sürer; arka planda oynatma Ayarlar’dan kapatılabilir. Tam ekran video uygulamadan çıkınca resim içinde resim olarak devam eder ve kendiliğinden yataya döner.
- **Uygulamada aç:** uygulaması olan bağlantılar (Telegram, Instagram ve diğerleri) onu açmayı önerir. Öneriyi site bazında kapatabilirsin.
- **Kısayollar ve uygulamalardan bağlantılar:** ana ekran kısayolu ya da uygulama içi sekme isteyen bir uygulamadan gelen bağlantı dock olmadan açılır.
- **İndirmeler:** bir sayfanın başlattığı indirme onayını bekler. Duraklat, sürdür, iptal et. Yarıda kalan aktarımlar HTTP `Range` ile sürer. Listede ara ve sırala, hedef klasörü seç. Prosto elindeki bir dosyayı indirmeden önce sorar; başarısız indirme uygulama içinde bildirilir.
- **Dock yerleşimleri:** dock’un altta mı üstte mi duracağını, adres çubuğunu içerip içermeyeceğini ya da yalnızca bir daire sırası olacağını seç. Ayarlar’daki anahtarlar arama düğmesini, kapatma çarpısını ve adresi gösterir ya da gizler. Sekmelere genel bakış için bir düğme de ekleyebilir ve sekme önizlemelerini açabilirsin: dock menüsü açıkken sekmelerin üstünde sayfa kartları.
- **Sekme ve alan anahtarları:** JavaScript’i ve masaüstü User-Agent’ı tek sekme ya da bütün bir çalışma alanı için aç ya da kapat.
- **Material 3 tasarımı:** açık, koyu ya da sistem teması; arayüz geçerli çalışma alanının rengini alır. Android 12 ve sonrasında bu renk duvar kâğıdından gelebilir (Material You); yeni kurulum bununla başlar.
- **Kullanıcı betikleri:** Ayarlar → Gelişmiş altında kendi betiklerini yazarak ya da `.js` veya `.txt` dosyasından ekle. Güncel bir Android System WebView gerekir. Oturum açma sitelerinde ve parola veya kart alanı gösteren sayfalarda çalışmazlar.
- **Site verileri ve metin boyutu:** Ayarlar’dan bir çalışma alanının çerezlerini, site verilerini ve önbelleğini temizle; sayfaların metin boyutunu kaydırıcıyla ayarla.
- **Dışa ve içe aktarma:** çalışma alanlarını, klasörleri, sekmeleri, favorileri, geçmişi, ayarları ve betikleri Ayarlar → Gelişmiş’ten tek dosyaya kaydet; yeniden kurunca ya da başka bir telefonda geri yükle. Hesap ve sunucu yok. Dosya şifreli değildir; gizli sekmeleri ve oturumları içermez.
- **Ayarlar ve tur:** ayarlar kendi ekranları olan kategorilere ayrılmıştır; en çok kullandıkların için hızlı kutucuklar vardır. İpuçları kategorisinde her ipucu için bir anahtar ve bir ana anahtar bulunur. Hikâye biçimindeki kısa tur hareketleri gösterir; ana sayfadaki karttan ya da Ayarlar → Prosto hakkında bölümünden başlat.

---

## Kurulum

| Kaynak         | Bağlantı                                                                              | Notlar                                                                                                                          |
| -------------- | ------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------- |
| GitHub sürümü  | [prosto.apk](https://github.com/Supscott/Prosto/releases/latest/download/prosto.apk)  | Android 8.0+ (API 26+). Tüm sürümler ve sağlama toplamları [Sürümler sayfasında](https://github.com/Supscott/Prosto/releases). |
| Obtainium      | [Obtainium’a ekle](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Supscott/Prosto) | Prosto’yu ve güncellemelerini GitHub sürümlerinden kurar.                                                                       |
| Google Play    | Kapalı test, [aşağıdan katıl](#kapalı-teste-katıl)                                    | Henüz herkese açık değil.                                                                                                       |
| Kaynak kod     | [Kaynaktan derleme](#kaynaktan-derleme)                                               | Rust gerekmez.                                                                                                                  |

### Kapalı teste katıl

Prosto, Google Play’de kapalı testte; Google herkese açılmadan önce 14 gün boyunca 12 test kullanıcısı istiyor. Android 8.0+ kullanan herkes kendisi katılabilir:

1. [prostotesters grubuna](https://groups.google.com/g/prostotesters) katıl.
2. [Katılım sayfasında](https://play.google.com/apps/testing/com.jestk.browser) **Test kullanıcısı ol**’a bas.
3. Prosto’yu Google Play’den kur ve 14 gün testte kal.

Üç adımda da aynı Google hesabını kullan: telefonundaki Play’de açık olan hesabı.

Aynı adımlar paylaşabileceğin tek bir sayfada: [prostobrowser.com/tr/testers](https://prostobrowser.com/tr/testers).

---

## Gizlilik

Prosto’da analiz, telemetri ve yapay zekâ özelliği yoktur: okuduğun sayfalar hiçbir yapay zekâ hizmetine gönderilmez. Sekmelerin, geçmişin, favorilerin ve ayarların telefonunda kalır. Açtığın sayfaları yüklemek dışında Prosto’nun yaptığı ağ istekleri şunlardır:

| Ne               | Nereye                                                                                                                                                    | Ne zaman                                                                                                                                                                                                                                          |
| ---------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Filtre listeleri | Liste yayıncılarına: `easylist.to`, `ublockorigin.github.io`, `filters.adtidy.org` (AdGuard), `secure.fanboy.co.nz`, `easylist-downloads.adblockplus.org`; bazı diller için ayrıca `raw.githubusercontent.com`, `cdn.jsdelivr.net`, `ubo-et.lepik.io`, `www.void.gr`; ve eklediğin listenin adresine | Kotasız bağlantıda günde yaklaşık bir kez, 4 gündür denetlenmeyen listeler için her bağlantıda ya da güncellemeyi sen başlattığında. Listeler APK’nın içinde de gelir. |
| Site simgeleri   | Sitenin kendisine (`/apple-touch-icon.png`, sonra `/favicon.ico`)                                                                                         | Sayfa kendi simgesini vermediğinde, örneğin bir süredir açmadığın bir favoride. İstek çerez taşımaz. Google’a istek gitmez: varsayılan arama motorlarının simgeleri uygulamadadır ve simgesi olmayan site bir harf alır. Yerel adresler (`localhost`, `192.168.x.x` ve benzeri) atlanır. |
| Arama önerileri | Seçili arama motoru (`suggestqueries.google.com`, `duckduckgo.com`, `search.brave.com`, `kagisuggest.com`, `ac.ecosia.org`, `www.startpage.com`) | Yalnızca açarsan: arama sayfasında yazdıkların yazarken gönderilir. Gizli sekmelerden ve adresler için asla, çerezsiz. Senin eklediğin arama motorlarına hiçbir şey gitmez. |

Bilmende yarar var:

- Prosto kurulu uygulamaların listesini yalnızca bir bağlantıyı açabilecek uygulamayı bulmak için ister (“Uygulamada aç”).
- Şifrelenmemiş HTTP sayfalarına izin verilir. Bağlantı şifreli değilse Prosto uyarır.
- Gizli sekmeler geçmiş kaydetmez ve kapatınca silinir. Ziyaret ettiğin siteler her tarayıcıda olduğu gibi bağlantını yine görür.

---

## Bilinen sınırlamalar

- **Motor kendi Chromium’umuz değil, Android WebView.** Sayfa uyumluluğu ve hızı telefonundaki WebView sürümüne bağlıdır. Android System WebView’u güncel tut.
- **Eklenti yok.** Reklam engelleme standart listelerle yerleşiktir ve kendi kullanıcı betiklerini ekleyebilirsin. Eklentiler [planlanıyor](#planlananlar).
- **Eşitleme yok.** Sekmeler, favoriler ve ayarlar tek telefonda durur. Cihazlar arası eşitleme [planlanıyor](#planlananlar).
- **Yalnızca Android 8.0 (API 26) ve sonrası.** iOS ya da masaüstü sürümü yok.
- **Google Play’de şimdilik kapalı test.** [Katıl](#kapalı-teste-katıl) ya da APK’yı GitHub’dan kur. Uygulama güncellemeleri kendisi denetlemez: Obtainium kullan ya da yeni APK’yı GitHub sürümlerinden indir.
- **APK üç ABI destekler:** `arm64-v8a`, `armeabi-v7a` ve `x86_64`. 32 bit `x86` cihazlar ve öykünücüler desteklenmez.
- **Engelleme kusursuz değildir.** Bir filtre bir siteyi bozabilir ya da bir reklamı kaçırabilir. Sayfa çalışmazsa “Bu sitede izin ver”i kullan.
- **Prosto 0.x sürümünde.** Sürümler arasında hâlâ değişiklikler oluyor.

---

## Kaynaktan derleme

Gerekenler:

- **JDK:** JDK 23, Gradle daemon’ının sabitlendiği sürüm (kod Java 17’yi hedefler)
- **Android SDK:** Compile SDK 36, Min SDK 26
- **Gradle:** wrapper depoda
- **Rust:** gerekmez. Yerel engelleme kitaplığı `arm64-v8a`, `armeabi-v7a` ve `x86_64` için derlenmiş gelir; yeniden derlemek için [`native/adblock-jni/README.md`](native/adblock-jni/README.md) dosyasına bak.

```bash
# Debug APK derle
./gradlew assembleDebug

# Optimize edilmiş release APK derle (R8 küçültmeli)
./gradlew assembleRelease

# Birim ve Robolectric testlerini çalıştır
./gradlew :app:testDebugUnitTest

# Mimari kurallarını denetle (saf domain, betiklerin iz bırakmaması, dosya boyutu)
python3 tools/check_invariants.py
```

### Teknolojiler

Prosto, Jetpack Compose ile Clean Architecture ilkelerini izler.

| Katman           | Seçim                                                                                                                                    |
| ---------------- | ---------------------------------------------------------------------------------------------------------------------------------------- |
| Arayüz           | Material 3 ile Jetpack Compose (BOM `2025.12.00`)                                                                                        |
| Motor            | Android WebView (AndroidX WebKit): ısıtılmış WebView havuzu, çalışma alanları ve gizli mod için ayrı profiller, iç içe kaydırma          |
| İçerik engelleme | JNI köprüsü (`native/adblock-jni`) üzerinden [adblock-rust](https://crates.io/crates/adblock) `0.13.9`                                   |
| Veritabanı       | AndroidX Room 2.6                                                                                                                        |
| Ağ               | OkHttp 4.12 ve Coil 2.7                                                                                                                  |
| Eşzamanlılık     | Kotlin Coroutines ve `StateFlow`                                                                                                         |
| Domain           | `domain/` katmanı Android’e hiç bağımlı olmayan saf Kotlin’dir                                                                           |

---

## Planlananlar

- [ ] **Akıllı sekme gruplama** _(kısmen hazır)_: Prosto aynı sitenin sekmeleri için klasör öneriyor; sırada konuya göre otomatik gruplama var.
- [ ] **Cihazlar arası eşitleme:** açık sekmeler, favoriler ve ayarlar için güvenli bulut eşitlemesi.
- [ ] **Eklentiler ve modlar:** kullanıcı betiklerinin üstüne topluluk eklentileri.

---

## Katkıda bulunma

Hata bildirimleri, fikirler ve pull request’ler memnuniyetle karşılanır. GitHub hesabın yok mu? [Web sitesinden mesaj gönder](https://prostobrowser.com/tr/feedback). Mevcut [issue’lara](https://github.com/Supscott/Prosto/issues) bak ya da yenisini aç. [CONTRIBUTING.md](CONTRIBUTING.md) geliştirme ortamını, testleri, commit biçimini ve hata bildirmeyi anlatır. Güvenlik sorunu için herkese açık issue açmak yerine [SECURITY.md](SECURITY.md) dosyasını izle.

---

## Lisans

Prosto Browser, [GNU General Public License v3.0 (GPL-3.0)](LICENSE) ile lisanslanmıştır.

Yerel içerik engelleme kitaplığı (`native/adblock-jni`), [Mozilla Public License 2.0](LICENSES/MPL-2.0.txt) lisanslı [adblock-rust](https://crates.io/crates/adblock/0.13.9) (Brave Software) kitaplığını statik olarak bağlar. Tam kaynak kodu crates.io’daki `adblock 0.13.9` sürümüdür. Birlikte gelen filtre listeleri ve lisansları [`LICENSES/filter-lists.md`](LICENSES/filter-lists.md) dosyasında listelenmiştir.
