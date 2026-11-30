# Qıblio — Veri Akışı Envanteri (sürüm 2.2.0)

Bu belge, uygulamadaki **Gizlilik Politikası** ekranının (Profil → Gizlilik politikası) dayandığı teknik envanterdir. Politika metnindeki her cümle, aşağıdaki tablolarda koddaki karşılığıyla eşleştirilmiştir. Kod değiştiğinde önce bu belge, sonra politika metni (`tools/i18n/v3/*.py`, `privacy_*` anahtarları) güncellenmelidir.

> **Hukuki not:** Bu belge hukuki görüş değildir. Uygulama KVKK ve GDPR ilkeleri gözetilerek tasarlanmıştır, ancak **uyumluluk bir hukukçunun incelemesinden önce kesin olarak ilan edilmemelidir.** Yapılması gereken kontroller bölüm 6'dadır.

---

## 1. Hiç toplanmayanlar

| Konu | Durum | Kodda nasıl doğrulanır |
|---|---|---|
| Analiz, izleme, çökme raporlama SDK'sı | Kullanılmaz | `gradle/libs.versions.toml` içinde böyle bir bağımlılık yoktur |
| Reklam kimliği (AAID) | Okunmaz | `AD_ID` izni istenmez |
| Rehber, kamera, mikrofon | İstenmez | `AndroidManifest.xml` |
| Depolama (`WRITE_EXTERNAL_STORAGE`) | Yalnızca **Android 8–9**'da ve yalnızca kullanıcı "Galeriye Kaydet"e dokunduğunda istenir (`maxSdkVersion=28`). Android 10+ sürümlerde izin istenmez (MediaStore) | `AndroidManifest.xml`, `QuoteImageExport.kt` |
| Arka planda konum | Okunmaz | `ACCESS_BACKGROUND_LOCATION` yoktur; konum yalnızca "Mevcut konumumu kullan" düğmesiyle alınır |
| Push bildirimi için cihaz kimliği (FCM) | Kullanılmaz | Hatırlatıcılar cihazda `AlarmManager` ile planlanır |
| Uygulama logları | Yazılmaz | Uygulama kodunda `Log.*` çağrısı yoktur; HTTP logu yalnızca **debug** derlemede, başlıklar olmadan (BASIC) açılır |

## 2. Yalnızca cihazda kalan veriler

| Veri | Nerede | Ne zaman silinir |
|---|---|---|
| Ayarlar, dil, tema, hesaplama yöntemi, konum koordinatı ve şehir adı | DataStore (uygulamanın özel klasörü) | Uygulama verisi silinince veya kaldırılınca |
| İbadet takibi, tesbih, yer işaretleri, favoriler, okuma geçmişi, indirilen Kur'an metni | `qiblio.db` (Room) | Aynı |
| Kaza, hatim, hedefler, panel içerik önbelleği | `qiblio_platform.db` | Aynı |
| Eğitim dersleri, bilgi yarışması soruları, **son 30 deneme ve cevapları** (ekranda son 10 gösterilir) | `qiblio_learning.db` | Deneme sayısı 30'u aşınca en eskiler silinir; uygulama verisiyle birlikte silinir |
| Bildirim gecikme kaydı (en son teslim ve planlanan zaman, tekrar önleme anahtarları) | `SharedPreferences: qiblio_alarm_log` | Anahtarlar 2 gün sonra budanır |
| Panel görselleri önbelleği (yalnızca https, en fazla 12 MB/görsel, toplam 80 MB) | `cacheDir/panel_images` | En eski dosyalar 80 MB'ı aşınca silinir; Android önbelleği temizlediğinde |
| Yakındaki camiler önbelleği (arama merkezi ~110 m'ye yuvarlanmış anahtar, cami adları/koordinatları) | `cacheDir/mosques` (en fazla 20 dosya) | 7 günden eski kayıtlar kullanılmaz ve silinir; Android önbelleği temizlediğinde |
| Paylaşılan söz görselleri (JPG) | `cacheDir/shared` (yalnızca paylaşım menüsünde seçilen uygulamaya okuma izni verilir) | 24 saat sonra bir sonraki paylaşımda silinir |
| Galeriye kaydedilen söz görselleri | Kullanıcının galerisi: `Resimler/Qiblio` | Kullanıcının kendisi siler (uygulama kaldırılınca silinmez) |
| Saat başı ayet ayarı (açık/kapalı) | `SharedPreferences: qiblio_hourly` | Uygulama verisiyle birlikte |
| Oturum jetonu (hesap açıldıysa) | Android Keystore anahtarıyla şifrelenmiş | Çıkış yapınca veya hesap silinince |
| Yedek dosyası | Kullanıcının seçtiği konum (Android dosya seçici) | Kullanıcının kendisi siler |

Hesaplamalar (namaz vakitleri, kıble açısı, Hicri tarih, istatistikler, yarışma puanı) **cihazda** yapılır.

## 3. Cihazdan üçüncü taraflara giden istekler

Her web isteğinde karşı sunucu, teknik olarak cihazın **IP adresini** ve `User-Agent` bilgisini (`Qiblio-Android/<sürüm>`) görür.

| Hizmet | Ne zaman | Giden veri | Amaç |
|---|---|---|---|
| Android Geocoder (Google Play hizmetleri) | Konum alındıktan sonra | Koordinat | Şehir adını bulmak |
| Open-Meteo Geocoding (`geocoding-api.open-meteo.com`) | Şehir aramasında | Yazılan arama metni, dil | Şehir koordinatı ve saat dilimi |
| Overpass API (`overpass-api.de`, `overpass.kumi.systems`, `overpass.private.coffee`; sırayla denenir) | Yakındaki camiler açıldığında | Arama merkezi koordinatı ve yarıçap | Cami kayıtları |
| OpenStreetMap karo sunucusu (veya `qiblio.mapTileUrl`) | Cami haritası görüntülenirken | İstenen karoların konumu (görüntülenen bölge) | Harita görüntüsü |
| AlQuran.cloud (`api.alquran.cloud`) | İlk kurulumda ve meal/okunuş/tefsir indirmede | Sure/baskı kimliği | Kur'an metni, meal, okunuş, klasik tefsir |
| Islamic Network CDN (`cdn.islamic.network`) | Tilavet dinlenince/indirilince | Kâri ve ayet numarası | Ses dosyası |
| jsDelivr (`cdn.jsdelivr.net`) | Hadis görüntülenince | Koleksiyon ve hadis numarası | Hadis metni |
| CTAN (`mirrors.ctan.org`, yedek `ftp.nluug.nl`) | Amiri yazı tipi indirilirse | — | Yazı tipi dosyası |
| Wikimedia (`upload.wikimedia.org`) | Yerleşik ezan sesi indirilirse | — | Ses dosyası |
| Panel görsellerinin barındırıldığı https sunucular | Özlü söz kartı gösterilirken | — | Lisansı kayıtlı fotoğraf |
| Google Play | Premium satın alırken | Google hesabı ve ödeme bilgisi **Google'da** kalır | Abonelik |

**Konum hiçbir zaman Qıblio sunucusuna gönderilmez.** Yukarıdaki üç konum akışı (coğrafi kodlama, Overpass, harita karoları) yalnızca kullanıcının başlattığı işlemlerde çalışır.

## 4. Qıblio sunucusu (yalnızca `qiblio.serverUrl` tanımlıysa)

| Veri grubu | Saklanan | Koruma | Saklama süresi |
|---|---|---|---|
| Yapılandırma, yayımlanan içerik, duyurular, Mevlid bölümleri | Kimlik içermez | — | — |
| Hesap | E-posta, parola özeti (scrypt), oturum jetonu **özeti** | Parola ve jeton düz metin tutulmaz | Hesap silinene kadar |
| Senkronizasyon | İbadet kayıtlarının kopyası | Sunucu anahtarıyla şifreli (**uçtan uca değildir**; panelde gösterilmez) | Hesap silinene kadar (`ON DELETE CASCADE`) |
| Satın alma | Ürün, durum, bitiş tarihi, sipariş no, jeton özeti, **şifreli** jeton | Jeton yanıtlara, loglara ve hata tablosuna yazılmaz (bkz. `tests/test_secret_logging.py`) | Hesap silinince kişiden ayrılır (`user_id = NULL`); yasal saklama süresi boyunca kalır |
| Geri bildirim | Kategori, mesaj, isteğe bağlı iletişim, uygulama sürümü, dil, Android sürümü | Kimlik veya hesap bağlantısı yoktur | Yeni/inceleniyor: işlem görene kadar. **Tamamlandı/İstenmeyen: gönderimden 30 gün sonra otomatik silinir** (`security.privacy_sweep`) |
| Anonim günlük toplamlar | Gün bazında toplam sayılar | Kullanıcı açarsa gönderilir (varsayılan kapalı); kimlik yoktur | Süresiz (yalnızca toplamlar) |
| Kelime anlamları vekili | Ayet anahtarı | Quran Foundation kullanıcının IP'sini değil sunucunun IP'sini görür | Yanıtlar 7 gün önbellekte |
| Mevlid ses erişimi | — | Premium kontrolü sunucuda; 6 saat geçerli HMAC imzalı bağlantı | — |
| Hız sınırlama | IP adresinin **anahtarlı özeti** (HMAC); IP'nin kendisi tutulmaz | — | Son istekten sonra **en fazla 2 gün** (saatlik, rastgeleliğe bağlı olmayan temizlik; sağlık denetimi her 30 sn'de bir tetikler) |
| Hata kaydı (`error_log`) | Hata türü, yığın izi, istek yolu | IP ve sorgu dizesi yoktur; satın alma jetonu yazılmaz | 180 gün (gece temizliği) |
| Erişim logu (gunicorn → Docker) | Zaman, yöntem, yol, durum, boyut, süre | **IP, sorgu dizesi, referer ve User-Agent yazılmaz** | Docker log döndürme: 3 × 10 MB |
| Yönetim işlem kaydı (`audit_log`) | Yöneticinin adı, işlemi ve IP'si | Yalnızca **panel yöneticileri** için; uygulama kullanıcılarını kapsamaz | Silinmez (güvenlik kaydı) |

Caddy (HTTPS vekili) yapılandırmasında `log` yönergesi yoktur, dolayısıyla erişim logu tutmaz.

## 5. Kullanıcı hakları ve kontrolleri

| Hak (KVKK m. 11, GDPR m. 15–22) | Uygulamadaki karşılığı |
|---|---|
| Erişim, taşınabilirlik | Profil → Hesap → Yedekleme: tüm kayıtların dosyaya dışa aktarımı |
| Silme | Hesabı silme (uygulama içinden); cihaz verisi için uygulama verisini temizleme |
| Rızayı geri alma | Anonim istatistik anahtarı; konum izni Android ayarlarından geri alınabilir |
| İtiraz, düzeltme ve diğer talepler | Mağaza sayfasındaki geliştirici iletişim adresi |

## 6. Yayından önce hukukçuyla kontrol edilmesi gerekenler

1. Veri sorumlusunun kimliği ve iletişim bilgisi mağaza sayfasına ve politika metnine yazılmalı (şu an metin "mağaza sayfasındaki geliştirici" diyor).
2. **Yurt dışına aktarım (KVKK m. 9, 2024 değişikliği):** Sunucunun barındırıldığı ülke; cihazın doğrudan bağlandığı yurt dışı hizmetler (Overpass, Open-Meteo, AlQuran.cloud, jsDelivr, Google).
3. VERBİS kayıt yükümlülüğünün değerlendirilmesi.
4. İbadet kayıtları dinî inanca ilişkin veri sayılabilir (**özel nitelikli kişisel veri**, KVKK m. 6 / GDPR m. 9). Senkronizasyon için açık rıza metni gerekip gerekmediği değerlendirilmeli. Şu an senkronizasyon hesap açıp özelliği etkinleştirmeyle başlar ve veri şifreli tutulur.
5. Satın alma kayıtlarının yasal saklama süresinin netleştirilmesi.
6. Politikanın tarih ve sürüm bilgisinin her değişiklikte güncellenmesi (`privacy_updated`).
