# Qıblio 2.1.0 — Geliştirme Raporu

**Tarih:** 26 Kasım 2026
**Kapsam:** "MASTER DEVELOPMENT PROMPT — QIBLIO" talimatının 26 bölümü
**Sürümler:** Android uygulaması 2.1.0 (versionCode 3), sunucu ve yönetim paneli 2.1.0

## Özet

- **Mevcut mimari korundu.** Kotlin, Jetpack Compose (Material 3), Hilt, Room, DataStore ve Retrofit; sunucuda Flask ve SQLite. Mevcut veritabanlarının şeması değişmedi (`qiblio.db` ve `qiblio_platform.db`). Yeni veriler ayrı bir veritabanına (`qiblio_learning.db`) ve sunucuda yeni bir tabloya (`mevlid_sections`) yazılıyor.
- **Kritik hatalar kök nedenleriyle düzeltildi.** Namaz vakitleri, Diyanet'in yayımladığı 324 vakitle karşılaştırıldı: 305'i (%94,1) birebir tutuyor, geri kalan 19'u 1 dakika sapıyor ve sapmaların tamamı güvenli yönde. Kıble 12 şehirde bağımsız bir yöntemle doğrulandı.
- **Doğrulanmadan hiçbir içerik eklenmedi.** Ayet açıklaması, nüzul sebebi, Mevlüt metni ve kayıtları, özlü söz fotoğrafları ve kelime kökleri için lisanslı ya da editör onaylı kaynak gerekiyor. Bu alanlar boş bırakılmadı; nedeni açıkça yazılıyor ve içerik panelden kaynak zorunluluğuyla girilebiliyor.
- **Testler:** 81 sunucu testi ve 73 Kotlin birim testi geçiyor; 12 dilin metinleri tutarlı. Android arayüz kodu bu ortamda derlenemedi; sözdizimi, import ve kaynak denetimlerinden geçti. Cihaz testleri bekliyor (bölüm 1).

---

## 1. Doğrulama kapsamı — önce bunu okuyun

Geliştirme ortamında Android SDK ve internet erişimi yoktu (yalnızca web araması vardı). Bu nedenle durumlar aşağıdaki kurala göre verildi:

- **Tamamlandı ve test edildi:** İşin tamamı burada çalıştırılan testlerle doğrulandı (saf Kotlin mantığı, sunucu, metin kaynakları).
- **Geliştirildi ancak test bekliyor:** Arayüz ya da Android sistem bileşeni içeriyor; derleme ve cihaz testi gerekiyor. Mantık kısmı test edildiyse not sütununda yazıyor.

| Doğrulanan | Yöntem | Sonuç |
|---|---|---|
| Alan mantığı ve kataloglar (namaz, kıble, Hicri, camiler, yarışma, dualar, istatistik, widget saati, güvenlik) | JVM'de derlenip çalıştırıldı | **73/73 geçti** |
| Sunucu ve yönetim paneli | `pytest`; panelin 51 sayfası başlangıç verisiyle açılıyor | **81/81 geçti** |
| 12 dilin metinleri | `tools/i18n/gen.py` ve `StringResourcesTest` | 814 metin × 12 dil, eksik, fazla ya da yer tutucu hatası yok |
| Tüm Kotlin dosyalarının sözdizimi | Kotlin 2.0.21 ayrıştırıcısı (bozuk örnekle sınandı) | 128 dosya, 0 hata |
| Proje içi import'lar | Her import'un tanımına çözülmesi | 893 import çözüldü (`R` ve `BuildConfig` derlemede üretilir) |
| Kaynak referansları | Koddaki `R.string/id/layout/drawable/array` | 807 metin referansının ve diğer tüm referansların karşılığı var |

| Burada doğrulanamayan | Nasıl doğrulanır |
|---|---|
| Android derlemesi (Compose, Room, Hilt, KSP) | GitHub Actions `build-apk.yml` (her gönderimde derler) veya Android Studio |
| Cihaz testleri: sensörler, bildirim zamanlaması, widget, kilit ekranı, ekran boyutları, tema görünümü, arka planda oynatma | Bölüm 9.3'teki cihaz test listesi |
| Ağ bağlantılı uçtan uca testler (Overpass, AlQuran.cloud, Google Play) | Gerçek cihaz ve sunucuyla |
| gunicorn erişim logu biçimi | Sunucu kurulunca `docker compose logs server` (gunicorn bu ortamda kurulu değildi) |

---

## 2. Özellik durum tablosu

### Aşama 2 — Temel arayüz

| Özellik | Durum | Not |
|---|---|---|
| Uygulama adı her yerde "Qıblio" | Tamamlandı ve test edildi | 12 dilde `app_name` |
| Dile göre alt başlık | Tamamlandı ve test edildi | TR "Kur'an, Kıble, Namaz, Dua", EN "Quran, Qibla, Prayer, Dua", AR "القرآن، القبلة، الصلاة، الدعاء" ve 9 dil daha; merkezî çeviri sistemi |
| Reklam ifadelerinin kaldırılması | Tamamlandı ve test edildi | Karşılama metni yeniden yazıldı; 12 dil, README ve dokümanlar tarandı, reklam iddiası kalmadı |
| Alt navigasyon: Ana Sayfa, Kur'an, Kıble, Dualar, Eğitim Merkezi, Profil | Geliştirildi ancak test bekliyor | 380 dp'den dar ekranlarda 10 sp, tek satır etiket; aktif sekme vurgulu |
| Kur'an Ayarları'nın Kur'an sekmesinin en üstüne taşınması | Geliştirildi ancak test bekliyor | Aynı ayar ekranı ve aynı ayar deposu kullanılıyor; tercihler yerinde kaldı, kaybolmaları mümkün değil |
| Ana sayfa sırası | Geliştirildi ancak test bekliyor | "Yaklaşan Mübarek Günler", "Günün Ayeti"nin hemen üstünde; "Dini Özlü Sözler" en altta |
| "Sistem" → Qıblio "Altın İşlemeli Pencere" teması | Geliştirildi ancak test bekliyor | Cihazın açık/koyu tercihini izler. Kemerli kartlar, altın kenarlık, pencere süslemeleri, süslemeli başlık ve alt çubuk. Açık ve Koyu temalar sade kalır |

### Aşama 3 — Kritik hata düzeltmeleri

| Özellik | Durum | Not |
|---|---|---|
| Namaz vakti hesaplama (Diyanet) | Tamamlandı ve test edildi | 54 yayımlanmış satır (324 vakit): 305 birebir. 19 sapma ±1 dakika ve güvenli yönde. Bağımsız NOAA algoritmasıyla 84 vakitte en büyük fark 32 saniye. Yaz saati testleri: Berlin, Los Angeles |
| Diğer hesaplama yöntemleri ve mezhep (ikindi) seçenekleri | Tamamlandı ve test edildi | Korundu; mevcut testler geçiyor |
| Namaz vakitleri ekranının bayat kalması | Geliştirildi ancak test bekliyor | Ekran 30 saniyede bir ve gece yarısında yenileniyor |
| Kıble açısı (büyük daire) ve Kâbe koordinatı | Tamamlandı ve test edildi | 12 şehir, bağımsız 3B vektör yöntemiyle karşılaştırıldı |
| Pusula: manyetik sapma, kalibrasyon, kararsız sensör ve manyetik parazit uyarıları | Geliştirildi ancak test bekliyor | Kararlılık ve parazit algoritmaları birim testli; farklı cihazlarda sahada denenmeli |
| Yakındaki camiler: veri kapsamı | Geliştirildi ancak test bekliyor | Overpass sorgusu genişletildi: bina etiketi, din etiketi olmayan ama adı cami/mescit olan kayıtlar. 3 sunucu sırayla deneniyor |
| Yinelenen cami kayıtları ve mesafe | Tamamlandı ve test edildi | 70 m içinde aynı caminin nokta ve alan kaydı birleşiyor; cemevi, türbe, tekke ve dergâh ayrı tutuluyor |
| Alternatif POI kaynağı (Google Places vb.) | Harici hizmet veya izin bekliyor | Ücretli API anahtarı, sunucu vekili ve kullanım koşulları gerekiyor (Places verisi Google haritası dışında gösterilemez ve saklanamaz). Bu yüzden eklenmedi |
| Bildirim gecikmesi (Android) | Geliştirildi ancak test bekliyor | Pil iyileştirme uyarısı, son bildirimin gecikme bilgisi, 20 dakikadan eski bildirimin atlanması, tekrar önleme. Yeniden başlatma ve saat/saat dilimi değişiminde yeniden planlama korundu. Gecikmesiz garanti verilmiyor ve bu kullanıcıya yazıyor |
| Bildirim başlıklarında Title Case | Tamamlandı ve test edildi | Latin alfabeli 8 dilde; Arapça, Farsça, Urduca ve Bengalcede büyük harf yok |
| iOS bildirimleri | Teknik kısıt nedeniyle uygulanamadı | Projede iOS uygulaması yok. Alternatif bölüm 10'da |
| Kelime kelime anlam | Harici hizmet veya izin bekliyor | Yanıltıcı "Kullanılamıyor" yerine nedeni yazıyor. Veri, Quran Foundation API'sinden sunucu vekiliyle geliyor (vekil testli). Sunucuya `QF_CLIENT_ID` ve `QF_CLIENT_SECRET` girilince çalışır |
| Kelime kökleri ve sözlük anlamları | Harici hizmet veya izin bekliyor | Bilinen açık veri (Quranic Arabic Corpus) GPL lisanslı ve ticari kapalı kaynak uygulamayla uyumsuz. Ticari kullanıma izin veren bir veri seti bulununca eklenebilir |
| Ayet açıklaması ve tefsir | Kısmen tamamlandı | Klasik Arapça tefsirler (kamu malı) gösteriliyor. Boş alan yerine açıklama var. Türkçe editör açıklaması panelden kaynak ve onayla girilir; içerik uydurulmadı |
| Nüzul sebebi | Kısmen tamamlandı | Alan boş kalmıyor: kaynaklarda bilgi yoksa açıkça yazıyor. Bilinen ayetler için panelde "biliniyor/tartışmalı" seçimi ve kaynak zorunlu; içerik editörlere bağlı |

### Aşama 4 — Yeni özellikler

| Özellik | Durum | Not |
|---|---|---|
| Günün Ayeti / Zikir widget'ı (4x2) | Geliştirildi ancak test bekliyor | Yerel saat başına hizalı, izin gerektirmeyen, cihazı uyandırmayan alarm; 1 saatlik Android güncellemesi yedek. Tamamen çevrimdışı. Saat hesabı birim testli (Hindistan, Nepal gibi yarım/çeyrek saatlik dilimler dahil) |
| Kilit ekranı widget'ı | Geliştirildi ancak test bekliyor | Yalnızca destekleyen cihazlarda (bazı Android 15+ cihazlar); telefonların çoğu kilit ekranı widget'ını desteklemez |
| iOS widget'ı | Teknik kısıt nedeniyle uygulanamadı | iOS projesi yok |
| Dini Özlü Sözler | Geliştirildi ancak test bekliyor | 45 ayetlik havuzdan her gün 5 kart, seçili mealden. Qıblio için çizilmiş özgün vektör arka planlar ve köşede filigran |
| Özlü söz fotoğrafları (at, kuş, doğa, dağ) | Harici hizmet veya izin bekliyor | Lisansı doğrulanamadığı için hiçbir fotoğraf gömülmedi. Panel; lisans, yazar ve lisans bağlantısı olmadan fotoğraf kabul etmiyor. At teması yalnızca fotoğrafla |
| Ramazan'da her gün farklı dua | Geliştirildi ancak test bekliyor | 30 farklı, kaynağı doğrulanmış dua (Kur'an ya da sahih/hasen hadis): Arapça, okunuş, anlam, kaynak ve derece. İftara özel tek rivayet (Ebû Dâvûd 2357, hasen) ayrıca gösteriliyor. Döngü birim testli |
| Mevlüt: sunucu tarafı Premium kontrolü ve imzalı ses bağlantısı | Tamamlandı ve test edildi | Premium yoksa 403 dönüyor; bağlantı 6 saat geçerli ve kurcalanırsa reddediliyor. Premium kapalıyken ücretsiz |
| Mevlüt: ana sayfa kartı, metin ve oynatıcı | Geliştirildi ancak test bekliyor | Oynat/duraklat, ilerleme çubuğu, ses seviyesi, arka planda oynatma (Media3) |
| Mevlüt metni ve ses kayıtları | Harici hizmet veya izin bekliyor | Hiçbir metin ya da kayıt eklenmedi. Panel; hak sahibi, lisans, kaynak ve atıf olmadan yayımlatmıyor |
| İbadet takibi "Son 1 Ay" | Geliştirildi ancak test bekliyor | Tamamlanma oranı, haftalık ve ibadet bazında istatistik, grafik ve günlük liste, yalnızca gerçek kayıtlardan. Hesaplar birim testli. "Son 7 Gün" korundu |
| Konulara göre dualar (12 konu) | Tamamlandı ve test edildi | 14 kategori; her konuda en az 2 dua. Her sünnet duasında Arapça, okunuş, anlam, kaynak ve derece var. Yeni 6 dua sunnah.com ile doğrulandı |
| Eğitim Merkezi çevrimdışı müfredatı | Kısmen tamamlandı | Yerel veritabanı ve kurulumla gelen, sürümlü 20 derslik paket. Çevrimdışı ve çevrimiçi bölümler ayrı. Dersler yalnızca Türkçe; diğer dillerde bu not edilerek Türkçe gösteriliyor |
| Bilgi yarışması: deneme sistemi | Geliştirildi ancak test bekliyor | 20 soru, 4 seçenek, tek doğru. Dengeli ve rastgele seçim, tekrar önleme, her cevaptan sonra doğru/yanlış, sonuç ekranı, son 10 denemenin soru bazlı tablosu. Seçim mantığı birim testli |
| Bilgi yarışması: soru havuzu | Kısmen tamamlandı | Türkçe 1.253 çevrimdışı soru: Kur'an 868, temel bilgiler 245, diğer 6 bölümde 21–25'er. İngilizce 1.078 (yalnızca Kur'an ve temel bilgiler). "Binlerce soru" için editör girişi gerekiyor; altyapı sınırsız |
| Geri bildirim | Geliştirildi ancak test bekliyor | Dilek, Öneri, Şikayet, Hata bildirimi. Başarı mesajı yalnızca sunucu onayından sonra; iletişim bilgisi isteğe bağlı. Sunucu tarafı testli |

### Aşama 5 — Yasal ve güvenlik

| Özellik | Durum | Not |
|---|---|---|
| Uygulamaya Katkıda Bulunanlar | Geliştirildi ancak test bekliyor | 31 kaynak, 6 grupta; her biri hizmet, lisans, atıf ve resmî site bilgisiyle. Katalog testlerle doğrulandı: gizli bilgi yok, lisans ve atıf zorunlu |
| Gizlilik politikası | Harici hizmet veya izin bekliyor | 16 bölümlük metin, 12 dilde. Her iddia `docs/GIZLILIK_VERI_AKISI.md` dosyasında koddaki karşılığıyla eşleştirildi. KVKK/GDPR uyumu hukukçu incelemesinden sonra ilan edilmeli |
| API güvenliği | Tamamlandı ve test edildi | Bölüm 6 |
| İçerik lisansları | Kısmen tamamlandı | Ticari kullanım engelleri bölüm 7'de; çözümleri sahibin kararına ve izinlere bağlı |

### Aşama 6 — Son test ve optimizasyon

| Özellik | Durum | Not |
|---|---|---|
| Birim, sunucu, dil ve statik testler | Tamamlandı ve test edildi | Bölüm 9 |
| Performans ve açılış süresi | Geliştirildi ancak test bekliyor | Mevcut istek sınırlaması korundu (panel verisi saatte bir, abonelik 6 saatte bir). Bu sürümde: eğitim paketi yalnızca sürümü değişince içe aktarılıyor, panel görselleri önbelleğe alınıyor, Overpass'ta tek bir sunucu yanıt vermezse bütün arama başarısız olmuyor. Açılış süresi cihaz olmadığı için ölçülmedi |
| Farklı ekran boyutları | Geliştirildi ancak test bekliyor | Dar ekran navigasyonu ve uzun metinlerde satır kırma; cihaz veya emülatörde denenmeli |

---

## 3. Düzeltilen hatalar

1. **Namaz vakitleri dakikalarca sapıyordu.** Kök neden: Diyanet, Güneş'in konumunu günde bir kez (00:00 UTC) hesaplayıp yuvarlama ve temkin uyguluyor; uygulama ise her vakit için ayrı hesaplıyordu. Diyanet modeli bu şekilde uygulandı; diğer yöntemlerin hesabı değişmedi.
2. **Test verisinde bir günlük kayma vardı.** İstanbul Eylül referans satırları bir haber kaynağından bir gün kaydırılmış alınmıştı. Üç bağımsız kaynakla düzeltildi.
3. **Namaz vakitleri ekranı bayat kalıyordu.** Ekran artık 30 saniyede bir ve gün değişiminde yenileniyor.
4. **Geç gelen bildirimler.** Android 14+ varsayılanda tam zamanlı alarma izin vermiyor ve pil yönetimi alarmları erteliyor. Kullanıcı izin ve pil ayarına yönlendiriliyor. Son bildirimin ne kadar geç geldiği gösteriliyor, eskimiş bildirimler atlanıyor ve tekrarlar önleniyor.
5. **Eksik camiler.** Sorgu yalnızca bir etiket türüne bakıyordu ve tek sunucu kullanıyordu. Etiketler genişletildi, iki yedek sunucu eklendi, yinelenenler birleştiriliyor.
6. **Kelime kelime anlamda "Kullanılamıyor" yanıltıcıydı.** Artık hizmetin neden kapalı olduğunu ve ne gerektiğini açıklıyor.
7. **Boş tefsir/açıklama ve nüzul alanları.** Boş kutu yerine durum açıklaması gösteriliyor; hiçbir içerik uydurulmuyor.
8. **Bilgi yarışması çevrimdışı çalışmıyordu.** Yalnızca panel sorularıyla çalışıyordu. Artık yerel soru havuzu ve yerel sonuç kaydı var.
9. **Satın alma jetonu loga sızabiliyordu (güvenlik).** Google Play'e bağlanırken ağ hatası olursa hata mesajındaki adres jetonu içeriyor ve hem sunucu loguna hem de panelde görünen hata tablosuna yazılıyordu. Ağ hataları artık jetonsuz bir mesajla dönüyor; regresyon testi eklendi.
10. **Erişim logunda istemci IP'si vardı (gizlilik).** Gunicorn'un logu, gizlilik metninin "IP saklanmaz" iddiasıyla çelişiyordu; sorgu kısmındaki imzalı bağlantılar da loga düşüyordu. Log biçimi IP'siz ve sorgusuz hale getirildi, Docker loglarına boyut sınırı kondu.
11. **Saklama süresi iddiası tutmuyordu.** "IP özeti en fazla iki gün" denirken temizlik rastgeleydi ve süre 4–5 güne çıkabiliyordu. "Geri bildirim işlem görene kadar" denirken silme yoktu. İkisi de saatlik, kesin bir temizliğe bağlandı; testli.
12. **Yıkıcı veritabanı geçişi riski.** `qiblio.db` (ibadet kayıtları, yer işaretleri) şema değişiminde sessizce silinebilecek şekilde açılıyordu. Bu seçenek kaldırıldı; şema hâlâ 1. sürümde olduğundan bugünkü kurulumlar etkilenmiyor.
13. **Widget saat başına hizalı değildi.** Güncelleme widget'ın eklendiği dakikaya bağlıydı; saat hesabı UTC'ye göre yapıldığı için yarım saatlik dilimlerde değişim :30'a kayıyordu. Yerel saat başına hizalandı.
14. **Eksik atıf.** Yerleşik ezan kaydı (CC BY-SA 4.0) Katkıda Bulunanlar listesinde yoktu; eklendi.
15. **README'de yanlış iddialar.** Konumun "hiçbir sunucuya gönderilmediği" yazıyordu; oysa cami araması ve harita OpenStreetMap hizmetlerine, şehir adı bulma ise Android'in coğrafi kodlama hizmetine gidiyor. Reklam ifadesi de vardı. İkisi de düzeltildi.
16. **Panelde 4 dua konusu eksikti.** Uygulama "Huzur ve sabır", "Anne ve baba", "Aile" ve "Bereket" konularını gösteriyordu, ama panelin kategori listesinde bunlar yoktu ve editörler bu konulara dua ekleyemiyordu. Eklendi; iki liste artık bir testle eşit tutuluyor.

---

## 4. Veritabanı yapısı, geçiş ve geri dönüş planı

### 4.1 Veri gruplarının yeri (§22)

| Veri grubu | Nerede |
|---|---|
| Kullanıcı bilgileri | Sunucu `app_users` (e-posta, scrypt parola özeti); cihazda yalnızca şifreli oturum jetonu |
| Kullanıcı tercihleri | Cihaz: DataStore |
| Namaz vakitleri | Kalıcı kayıt yok; her seferinde cihazda hesaplanıyor. Ülke/şehir kuralları sunucu `prayer_rules` |
| Konum verileri | Cihaz: DataStore (yalnızca seçili konum, geçmiş yok) |
| Eğitim Merkezi içerikleri | Cihaz: `qiblio_learning.db` → `lessons`, `pack_info`. Çevrimiçi içerik `qiblio_platform.db` önbelleğinde ayrı |
| Bilgi yarışması soruları | Cihaz: `qiblio_learning.db` → `quiz_questions` (paket). Panel soruları önbellekte ayrı |
| Deneme sonuçları | Cihaz: `qiblio_learning.db` → `quiz_attempts`, `quiz_answers` (son 30) |
| Dua içerikleri | Uygulama kataloğu (kodda, doğrulanmış), panel duaları sunucuda |
| Kur'an ve ayet inceleme verileri | Cihaz: `qiblio.db` (metin, meal, okunuş); önbellekler `qiblio_platform.db`; editör açıklamaları sunucuda |
| Mevlüt içerikleri | Sunucu `mevlid_sections` ve ses dosyaları |
| İbadet takip kayıtları | Cihaz: `qiblio.db` → `worship_log` (isteğe bağlı şifreli senkronizasyon) |

### 4.2 Değişiklikler

- **Yeni `qiblio_learning.db` (Room, sürüm 1).** İçerik tabloları paket sürümüne göre assets'ten yeniden yükleniyor. Kullanıcı verisi (denemeler) bu yüklemede silinmiyor.
- **`qiblio.db` ve `qiblio_platform.db`:** Şema değişmedi. `qiblio.db` için yıkıcı geçiş kaldırıldı.
- **Yeni SharedPreferences `qiblio_alarm_log`:** Yalnızca bildirim gecikme bilgisi tutuyor.
- **Sunucu şeması 1 → 2:** Yeni `mevlid_sections` tablosu `CREATE TABLE IF NOT EXISTS` ile ekleniyor. Mevcut tablolara dokunulmadı.
- **İçerik kuralları:** Yarışma sorusunda 4 farklı seçenek ve kaynak zorunlu; özlü söz fotoğrafında lisans zorunlu. Eski kural dışı sorular silinmedi; uygulama onları göstermiyor, panelde düzenlenince doğrulanıyor.

### 4.3 Geri dönüş

- **Uygulama:** Eski sürüm `qiblio_learning.db` dosyasını tanımaz ve kullanmaz; diğer veritabanları aynı kaldığı için veri kaybı olmaz. Play'de geri dönüş, eski kodla daha yüksek bir versionCode yayımlanarak yapılır.
- **Sunucu:** Önce `flask backup` ile yedek alınır. 2.0.0 imajına dönüldüğünde fazladan tablo görmezden gelinir, çünkü 2.0.0 şema numarasını düşürmez ve daha yeni şemayı reddetmez. Mevlüt uçları kaybolur ve uygulamanın Mevlüt ekranı bağlantı hatası gösterir; diğer özellikler etkilenmez.

---

## 5. API entegrasyonları

| Uç / hizmet | Açıklama |
|---|---|
| `GET /api/v1/mevlid` | Yayımlanmış bölümler. Premium gerekiyorsa ve kullanıcı Premium değilse metin gönderilmiyor |
| `GET /api/v1/mevlid/<id>/stream` | Oturum ve Premium kontrolünden sonra 6 saat geçerli HMAC imzalı ses bağlantısı |
| `GET /api/v1/mevlid/<id>/audio?exp&sig` | İmza ve süre doğrulanarak ses dosyası |
| `POST /api/v1/feedback` | Yeni kategoriler: `wish`, `idea`, `complaint`, `bug` (eskiler de geçerli) |
| Panel: Mevlid yönetimi, özlü söz içerik türü | Hak sahibi, lisans, kaynak, atıf ve fotoğraf lisansı zorunlu |
| Overpass API | Genişletilmiş sorgu; 3 kamu sunucusu sırayla deneniyor |

Kelime anlamları için Quran Foundation, sunucu vekili üzerinden zaten bağlıydı. Kimlik bilgileri yalnızca sunucuda tutuluyor.

---

## 6. Güvenlik iyileştirmeleri

- **Uygulamada gizli bilgi yok.** Kaynak kodda, kaynak dosyalarında ve içerik paketlerinde anahtar, jeton, özel anahtar ya da IP yok. Katkıda Bulunanlar ve 12 dilin metinleri de temiz; bunu `SecretsExposureTest` her derlemede denetliyor. Depo taramasında da sızıntı çıkmadı; `.env.example` dosyasındaki gizli alanlar boş.
- **Gizli anahtarlar yalnızca sunucuda.** Quran Foundation ve Google Play kimlik bilgileri `secrets/` altında tutuluyor; uygulama bu hizmetlere sunucu vekiliyle erişiyor. Mobil uygulamaya gömülen bir değerin çıkarılabileceği varsayımıyla uygulamada hiç gizli değer yok.
- **Satın alma jetonu sızıntısı kapatıldı** (bölüm 3, madde 9). Jeton yanıtlara, loglara ve hata tablosuna yazılmıyor.
- **Loglar:**
  - Uygulamada log çağrısı yok; HTTP logu yalnızca debug derlemede ve başlıklar olmadan açılıyor.
  - Sunucu erişim logunda IP, sorgu kısmı, referer ve tarayıcı bilgisi yok.
  - Docker logları 3 × 10 MB ile sınırlı; Caddy erişim logu tutmuyor.
- **Hız sınırı ve yetkilendirme:** Korundu. IP özetleri en fazla 2 gün tutuluyor ve temizlik saatlik, kesin.
- **Mevlüt sesi:** İmzalı ve süreli bağlantıyla korunuyor; abonelik kontrolü sunucuda.

---

## 7. İçerik kaynakları ve lisanslar

Uygulama Premium abonelik sattığı için **ticari** sayılır. Aşağıdaki "İzin gerekli" ve "Belirsiz" satırları yayından önce çözülmelidir.

| Kaynak | Kullanım | Lisans | Ticari kullanım |
|---|---|---|---|
| Tanzil Kur'an metni | Arapça metin | CC BY 3.0, değiştirilmeden | **Uygun** (atıf var) |
| Kur'an mealleri (Tanzil ve AlQuran.cloud dağıtımı) | Meal | Haklar çevirmen ve yayıncılarda; Tanzil dağıtımı ticari olmayan kullanım içindir | **İzin gerekli** |
| Çeviriyazı (Muhammet Abay) | Okunuş | Haklar sahibinde | **İzin gerekli** |
| Klasik Arapça tefsirler | Tefsir | Kamu malı | **Uygun** |
| Tilavet kayıtları (Islamic Network CDN) | Ses | Haklar kâri ve kayıt sahiplerinde | **Belirsiz**: yazılı izin önerilir |
| Hadith API (fawazahmed0) | Hadis | Derleme The Unlicense; kaynak eserlerin çevirileri ayrıca | Arapça metin uygun; **çeviriler belirsiz** |
| Open-Meteo Geocoding | Şehir arama | Veri CC BY 4.0; ücretsiz katman ticari değildir | **Ücretli plan gerekli** (veya GeoNames ile kendi sunucunuz) |
| GeoNames | Şehir verisi | CC BY 4.0 | **Uygun** (atıf var) |
| OpenStreetMap ve Overpass | Cami verisi | ODbL 1.0, adil kullanım | **Uygun** (atıf var); yoğun kullanımda kendi Overpass sunucunuz |
| OSM karo sunucusu | Harita görüntüsü | OSMF karo politikası | **Yayın için uygun değil**: ticari bir karo sağlayıcı veya kendi sunucu (`qiblio.mapTileUrl`) |
| PrayTimes.org | Hesaplama yöntemi | Yöntem açık; özgün kod LGPL v3 | Kodun port olup olmadığı kontrol edilmeli; port ise LGPL yükümlülükleri var |
| Quran Foundation API | Kelime anlamı | API kullanım koşulları | Başvuru sırasında ticari kullanım belirtilmeli |
| Amiri Quran yazı tipi | Arapça yazı | SIL OFL 1.1 | **Uygun** |
| Ezan: Aaqib Azeez (Wikimedia Commons) | Ezan sesi | CC BY-SA 4.0 | **Uygun** (atıf ve aynı lisansla paylaşım koşulu) |
| Diyanet İlmihal | Ders kaynağı | Telifli | Yalnızca kaynak olarak gösteriliyor, metin kopyalanmadı |
| Açık kaynak kütüphaneler | Uygulama ve sunucu | Apache 2.0, MIT, BSD, OFL | **Uygun** |
| Özlü söz arka planları | Görsel | Qıblio'nun özgün çizimleri | **Uygun** |

Filigran lisans yerine geçmez; panel lisanssız fotoğrafı kabul etmez. Lisansı doğrulanamayan hiçbir içerik eklenmedi.

---

## 8. Çevrimdışı çalışan modüller

İnternet olmadan çalışanlar (Kur'an metni bir kez indirildikten sonra):

- Namaz vakitleri, imsakiye, kıble, Hicri takvim ve mübarek günler
- Bildirimler ve widget
- Kur'an okuma ve indirilen mealler
- Dualar, zikirler, tesbih, Esmâ-ül Hüsnâ
- İbadet takibi, kaza, hatim ve hedefler
- Eğitim Merkezi dersleri, bilgi yarışması ve sonuç geçmişi
- Dini özlü sözler (özgün çizimlerle)
- Yedekleme

İnternet gerektirenler:

- Cami haritası
- Şehir arama
- Tilavet akışı
- Hadis indirme
- Kelime anlamları
- Panel içerikleri ve duyurular
- Mevlüt
- Hesap ve senkronizasyon
- Satın alma

---

## 9. Test sonuçları

### 9.1 Kotlin birim testleri: 73/73

Yeni test dosyaları:

- `PrayerReferenceTest`: 54 Diyanet satırı, 84 astronomik referans, yaz saati
- `QiblaReferenceTest`: 12 şehir, Kâbe koordinatı, kararlılık ve parazit
- `MosqueMergeTest`
- `LearningContentTest`: soru havuzu, dengeli seçim, Ramazan döngüsü, 12 dua konusu, özlü söz döngüsü
- `TrackerStatsTest`
- `WidgetScheduleTest`
- `SecretsExposureTest`

Mevcut testler (`PrayerTimeCalculatorTest`, `ContentCatalogTest`, `PlatformLogicTest`, `StringResourcesTest` vb.) güncellendi ve geçiyor.

Diyanet karşılaştırması (54 satır):

| Vakit | Birebir | 1 dk erken | 1 dk geç |
|---|---|---|---|
| İmsak | 53 | 1 | 0 |
| Güneş | 50 | 4 | 0 |
| Öğle | 51 | 0 | 3 |
| İkindi | 50 | 0 | 4 |
| Akşam | 51 | 0 | 3 |
| Yatsı | 50 | 0 | 4 |

Testler sapmaların yönünü de zorunlu tutuyor:

- İmsak ve güneş hiçbir zaman geç gösterilmez.
- Diğer vakitler hiçbir zaman erken gösterilmez.

Bu sonuç mutlak doğruluk iddiası değildir. Vakitler yerel otoritenin yöntemine, konuma ve rakıma göre değişebilir; uygulama bunu kullanıcıya belirtiyor.

### 9.2 Sunucu testleri: 81/81

Yeni testler:

- `test_round2026.py` (7): Mevlüt hak alanları, ücretsiz/Premium erişim, imzalı ve kurcalanmış bağlantı, özlü söz fotoğraf lisansı, yarışma kuralları, geri bildirim kategorileri, panel ile uygulamanın dua kategorilerinin aynı olması
- `test_secret_logging.py` (5): ağ hatasında jeton sızmaması (yanıt, log ve hata tablosu), IP özetlerinin 2 günde silinmesi, işlem görmüş geri bildirimin 30 günde silinmesi, sağlık denetiminin temizliği tetiklemesi
- `test_admin_pages.py` (1): başlangıç verisiyle panelin 51 sayfası (tüm listeler, formlar, düzenleme ve önizleme sayfaları; Mevlid ve özlü sözler dahil) hatasız açılıyor

### 9.3 Cihazda yapılması gereken testler

1. **Derleme:** GitHub Actions `build-apk.yml` veya Android Studio'da `./gradlew assembleDebug testDebugUnitTest`.
2. **Namaz:** İstanbul, Ankara ve yurt dışından bir şehirde vakitleri yerel otoritenin tablosuyla karşılaştırın. Saat dilimini değiştirin ve vakitlerin ve bildirimlerin güncellendiğini görün.
3. **Bildirim:** Ekran kapalıyken bir vakit bekleyin; pil iyileştirme açık ve kapalıyken ayrı deneyin. Cihazı yeniden başlatıp sonraki bildirimi kontrol edin. Ayarlar → Bildirimler'de son teslim bilgisine bakın.
4. **Kıble:** En az iki farklı cihazda, metal nesnelerden uzak ve yakın; parazit ve kalibrasyon uyarılarının çıktığını görün.
5. **Widget:** 4x2 ekleyin, bir saat başı geçince içeriğin değiştiğini görün; uçak modunda da çalıştığını doğrulayın.
6. **Tema:** "Qıblio" seçiliyken cihazı açık ve koyu moda alın; 360 dp gibi dar bir ekranda alt çubuğun taşmadığını görün.
7. **Mevlüt:** Premium olmayan hesapla kilitli, Premium hesapla oynatılabilir olduğunu; uygulamadan çıkınca sesin devam ettiğini doğrulayın.
8. **Çevrimdışı:** Uçak modunda Eğitim Merkezi, bilgi yarışması ve dualar.
9. **Diller:** Arapça, Farsça ve Urduca'da sağdan sola düzen; uzun Almanca ve Rusça metinlerde taşma.

---

## 10. Teknik kısıtlar

- **iOS:** Projede iOS uygulaması yok; iOS bildirim ve widget maddeleri uygulanamadı. Alternatif: alan katmanını (namaz, kıble, Hicri, yarışma; saf Kotlin) Kotlin Multiplatform ile paylaşıp SwiftUI ve WidgetKit istemcisi yazmak. iOS'ta en fazla 64 bekleyen yerel bildirim olabileceği hesaba katılmalı.
- **Android bildirimleri:** Tam zamanlı alarm kullanıcı iznine bağlı. Üretici pil yönetimi (Xiaomi, Huawei, Samsung vb.) bildirimi geciktirebilir; gecikmesiz garanti verilemez.
- **Widget:** Android güncellemeleri en sık 30 dakikada bir ve kendi zamanlamasıyla teslim eder; saat başı değişim hedeftir, garanti değildir. Kilit ekranı widget'ı çoğu telefonda yoktur.
- **Pusula doğruluğu:** Cihazın manyetometre kalitesine ve ortama bağlı; uygulama yalnızca uyarabilir.
- **Bu geliştirme ortamı:** Android derlemesi ve cihaz testi yapılamadı (bölüm 1).

---

## 11. Bekleyen işler ve dış bağımlılıklar

Öncelik sırasıyla:

1. **Derleme ve cihaz testi.** CI'da derleyin ve bölüm 9.3'ü uygulayın.
2. **Meal ve okunuş izinleri.** Ticari yayın öncesi kullanılan meallerin ve çeviriyazının hak sahiplerinden yazılı izin alın ya da ticari kullanıma izin veren mealler seçin. Diyanet meali telifli.
3. **Harita karoları ve şehir arama.** Ticari bir karo sağlayıcı veya kendi karo sunucunuz (`qiblio.mapTileUrl`) ve Open-Meteo ticari planı veya GeoNames tabanlı kendi aramanız.
4. **Quran Foundation erişimi.** `QF_CLIENT_ID` ve `QF_CLIENT_SECRET` sunucuya girilince kelime kelime anlam çalışır.
5. **Kelime kökleri ve sözlük.** Ticari kullanıma izin veren bir veri seti.
6. **Mevlüt içeriği.** Metin ve kayıt hak sahipleriyle sözleşme; panelden hak bilgileriyle yükleme.
7. **İçerik girişi (editörler).** Türkçe ayet açıklamaları ve nüzul sebepleri (kaynaklı); lisanslı özlü söz fotoğrafları; 6 bölümde yarışma sorularının artırılması ve derslerin diğer dillere çevrilmesi. Makine çevirisi doğrulanmış meal gibi sunulmaz.
8. **Hukuki inceleme.** KVKK/GDPR, yurt dışına aktarım ve özel nitelikli veri değerlendirmesi (`docs/GIZLILIK_VERI_AKISI.md`, bölüm 6).
9. **Lisans kontrolü.** PrayTimes kodunun port olup olmadığı ve tilavet kayıtlarının ticari kullanımı.
10. **Gelecek veritabanı değişiklikleri.** Her şema sürümü için Room Migration yazın. Şema dışa aktarımını (`room.schemaLocation`) açmanız ve geçiş testleri eklemeniz önerilir.
