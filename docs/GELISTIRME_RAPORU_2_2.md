# Qıblio 2.2.0 — Geliştirme Raporu

**Tarih:** 30 Kasım 2026
**Sürümler:** Android uygulaması 2.2.0 (versionCode 4); sunucu ve yönetim paneli 2.2.0
**Temel:** Qıblio Platform 2.1.0. Değiştirilmemiş bir kopyası saklandı; bütün farklar bu kopyaya göre ölçüldü.

Bu rapor, master prompt'un 31. maddesinde istenen başlıkları sırasıyla içerir. Her özelliğin durumu 31. maddedeki altı etiketten biriyle verilmiştir.

## 1. Özet

| Konu | Durum |
|---|---|
| **Derleme** | **Bu ortamda derlenmedi.** Android SDK yok ve paket indirmek için internet erişimi yok. Teslim edilen ZIP **kaynak koddur, APK değildir.** İlk derleme GitHub Actions'ta yapılmalıdır (bölüm 21). |
| **Testler** | Son çalıştırmada başarısız test yok. Sunucu ve panel: 93/93. Android'in saf Kotlin mantığı: 99/99. 12 dilde 934 metin tam. Ders paketi geçerli. 152 Kotlin dosyasında sözdizimi hatası yok. 972 kaynak referansının hepsi mevcut. |
| **Görseller ve ikonlar** | Onayınızla (30 Kasım 2026) 7 başlık görselinin ve 34 adet 3D ikonun hepsi üretildi ve uygulamaya bağlandı (§16, §17). |
| **Kısmen kalan** | Eğitim içerikleri (§8–§11): yapı tam, ancak metinlerin bir kısmı yazılmadı. Yazılmayan başlıklar uygulamada "Hazırlanıyor" olarak görünür. |
| **Dış servis bekleyen** | Söz kartı fotoğrafları (§5): lisanslı fotoğrafların panelden eklenmesi gerekiyor. |

Hiçbir özellik çalıştığı doğrulanmadan "test edildi" olarak işaretlenmedi. Android arayüzü derlenmediği ve cihazda denenmediği için arayüz içeren maddeler en fazla **"Tamamlandı ancak test edilmedi"** durumundadır. Bu maddelerin saf mantığı (hesaplar, seçim kuralları, biçimler) birim testlidir.

## 2. Çalışma yöntemi (§1, §2, §30)

- Değişiklikten önce mevcut mimari incelendi: Kotlin, Compose / Material 3, Hilt, Room, DataStore, OkHttp, osmdroid, Play Billing; sunucuda Flask ve SQLite.
- Bütün değişiklikler mevcut desenlerle yapıldı. **Yeni kütüphane eklenmedi.** WorkManager, Coil ve FCM eklenmedi; nedenleri bölüm 11'de.
- Çalışan hiçbir özellik kaldırılmadı. §12'de menüden kaldırılan bölümlerin içerikleri silinmedi, İlmihal'e taşındı.
- Uydurma veri ve işe yaramayan düğme eklenmedi.
- Dini metinlerde ayet numaraları her derlemede otomatik denetleniyor. Kesin olmayan bilgiler "Kesinlik ve kaynak notu" ile işaretlendi. Mezhep hükümleri ayrı derslerde verildi, birbirine karıştırılmadı. Bütün içerik uygulamada "ilim heyeti incelemesi bekliyor" notuyla yer alıyor.
- §30'daki sıra izlendi: analiz, plan, altyapı, geliştirme ve görsel üretim. İmsak görselinden ve ikon envanterinden sonra durulup onayınız beklendi. Siz bütün onayları tek seferde verip kalan görsellerin ve ikonların tek tek onay beklenmeden üretilmesini isteyince, 6 başlık görseli ve 34 ikon üretilip uygulamaya bağlandı.

## 3. Tamamlanan geliştirmeler ve durumları

| § | Konu | Durum | Yapılanlar | Test |
|---|---|---|---|---|
| 3 | Konum ve saat | Tamamlandı ancak test edilmedi | Saat dilimi "GMT+3 (UTC+3)" biçiminde gösteriliyor; yaz saati durumu ve sonraki saat değişikliği de yazıyor. Sabit offset yok; kayıtlı konumun IANA saat dilimi kullanılıyor. Sınır bölgesi uyarısı ve yolculuk uyarısı var. Dünya saatleri ekranı eklendi. Ayrıntılar bölüm 12'de. | ZoneDisplayTest ✓ |
| 4 | Mübarek günler | Tamamlandı ancak test edilmedi | Türkçe adlar ve başlık düzeni düzeltildi (ör. "Aşure Günü", "Arife Günü", "Mübarek Gün ve Geceler"). Kartın altında Hicrî hesap yöntemi yazıyor: Ümmü'l-Kurâ takvimi ya da bölgenin resmî ilanı (Türkiye'de Diyanet). | Çeviri üreteci ✓ |
| 5 | Dini söz kartları | Tamamlandı ancak test edilmedi · **Fotoğraflar: Dış servis bekliyor** | Söze dokununca 2160×2700 JPG hazırlanıyor. 4 şablon var ve metin otomatik sığdırılıyor. Ayetler hiç kısaltılmıyor; karta sığmayan metin yazı olarak paylaşılabiliyor. Orijinal logo her görselde sağ üstte, aynı yer ve oranda, %30 opaklıkla. Galeriye kayıt Resimler/Qiblio klasörüne yapılıyor. Android 10 ve üzerinde izin gerekmiyor; Android 8–9'da kayıt sırasında depolama izni isteniyor. Paylaşım FileProvider ile yapılıyor. Başarı ve hata mesajları gösteriliyor. Panelde lisanslı fotoğraf havuzu var. Her fotoğraf için kaynak, lisans, hak sahibi, kanıt sayfası ve çözünürlük zorunlu; 4K olanlar işaretleniyor. CC BY-SA kabul edilmiyor. **Havuz şu an boş.** Fotoğraflar panelden eklenene kadar özgün çizimler kullanılıyor. | QuoteImageSpecTest ✓, test_round22 ✓ |
| 6 | Tesbih | Tamamlandı ancak test edilmedi | Sol ve sağ ok eklendi; kaydırma korundu. Etkin zikir vurgulanıyor ve görünür alana kaydırılıyor. Uzun adlar taşmıyor. Sayaç, uygulama arka plana alınınca hemen kaydediliyor. | — |
| 7 | Aylık vakitler | Tamamlandı ancak test edilmedi | Takvim görünümü eklendi; tablo görünümü de duruyor. Bugün altın halkayla, geçmiş günler soluk gösteriliyor. Hicrî gün ve mübarek gün işareti var. Haftanın ilk günü yerel ayara göre belirleniyor. Ay değişiminde kayma animasyonu var. Geniş ekranda (≥600 dp) takvim ve gün ayrıntısı yan yana. Vakit hesapları değişmedi. | — |
| 8 | 25 Peygamber | **Kısmen tamamlandı** | 25 sayfanın hepsi var. İstenen 17 başlığın sayfa başına 6–7'si hazır; toplam 159/425 (her sayfadaki kaynakça listesi dahil). Bütün sayfalarda şunlar var: adı ve diğer isimleri, yaşadığı dönem, Kur'an'da geçtiği ayetler, hayatından çıkarılacak dersler ve kaynakça. Ayrıca 19 sayfada tebliğ ettiği mesajlar, 8 sayfada önemli hayat olayları, 7 sayfada mucizeler var. 21 sayfada kesinlik notu var (ör. Hz. İdrîs'in yaşadığı yer ve dönem, Zülkifl'in kimliği, kurban kıssasındaki oğul). Kapaklarda Arapça ad, sıra numarası ve sekiz köşeli yıldız motifi var; insan figürü ve yüz yok. **Eksik:** 9 başlık hiçbir sayfada yok (bölüm 19), kısmen yazılan başlıkların kalanı ve haritalar. | CurriculumOutlineTest ✓, içerik doğrulayıcı ✓ |
| 9 | Siyer | **Kısmen tamamlandı** | 38 konunun hepsi var (Mekke 20, Medine 18); kronolojik sekmeler ve zaman çizelgesi var. İstenen 8 anlatım boyutundan konu başına 1–4'ü ayrı başlık olarak yazıldı; toplam 110/304: "Olayın gelişimi" 34, "Sonuçları" 35, "İlgili ayetler" 27, "Tarihsel bağlam" 6, "Olayın nedenleri" 4, "Önemli şahsiyetler" 4 konuda. Her konuda ilgili ayetler ayrı kartta, kaynakça listede gösteriliyor. 28 konuda hadis kaynağı kitap ve bölüm adıyla veriliyor (ör. Buhârî, Megâzî); ancak "Sahih hadisler" henüz ayrı bir başlık değil. 31 konuda tartışmalı tarih ve rivayetler için kesinlik notu var. Hz. Peygamber'in tasviri hiçbir yerde yok. **Eksik:** kalan boyutlar, haritalar ve tarihsel mekân görselleri. | içerik doğrulayıcı ✓ |
| 10 | Dört mezhep ilmihali | **Kısmen tamamlandı** | 4 bağımsız mezhep sekmesi, ayrıca "Ortak" ve "Karşılaştırma" sekmeleri var. Hanefî: **23/23 konu**. Şâfiî, Mâlikî ve Hanbelî: her biri **7/23 konu**. Bu 7 konu: abdestin farzları, abdesti bozan durumlar, guslün farzları, rekât sayıları, namazın farzları ve iki ortak konu (imanın esasları, İslam'ın şartları). 5 karşılaştırma tablosu var. Her mezhebin hükmü kendi temel kaynaklarına dayanıyor ve ayrı derste veriliyor. | içerik doğrulayıcı ✓ |
| 11 | Dört halife | **Kısmen tamamlandı** | 4 sekme var. 64 başlığın 39'u yazıldı (Hz. Ebûbekir 10, Hz. Ömer 10, Hz. Osman 10, Hz. Ali 9). Anlatım tarafsız; tartışmalı olaylar için kesinlik notu var. Her sayfada hangi başlıkların yazıldığı gösteriliyor. | içerik doğrulayıcı ✓ |
| 12 | Eğitim menüsü | Tamamlandı ancak test edilmedi | "Abdest ve Namaz Rehberi", "Ahlak" ve "Kavramlar" menüden kaldırıldı. İçerikleri İlmihal'e taşındı: abdest ve namaz Hanefî sekmesine, kavramlar ve ahlak Ortak sekmesine. Doğrulayıcı, aynı paragrafın iki derste yer almasına izin vermiyor. Panelde bu eski kategorilerle kaydedilmiş makaleler İlmihal altında görünüyor. | test_content_pack ✓ |
| 13 | Ana sayfa | Tamamlandı ancak test edilmedi | Mevlid-i Şerif kartı, Yaklaşan Mübarek Günler kartının hemen üstüne taşındı. | — |
| 14 | Duyarlı tasarım | **Kısmen tamamlandı** | Tablette ve büyük pencerede (≥600×480 dp) yan gezinme çubuğu var. Peygamber kapakları ekran genişliğine göre 3–6 sütuna diziliyor. Camiler ve aylık takvim geniş ekranda iki sütun. Söz kartı penceresi yatay ekrana uyuyor. Mevcut içerik genişliği sınırı korundu. **Eksik:** katlanabilir ekran, yatay mod ve küçük ekranın gerçek cihazlarda denenmesi. minSdk analizi bölüm 15'te. | — |
| 15 / 22 | Diller | Tamamlandı ancak test edilmedi | Merkezî bir dil kaydı var (ISO 639-1/2/3, ISO 15924, ISO 3166-1). Arama yerel ada, Türkçe ada ve koda göre yapılıyor; aksan ve ı/i farkı aramayı etkilemiyor. Bayraklar ve bölge seçenekleri var (ör. fr-MA, ar-EG, en-GB); bölge tarih, saat ve sayı biçimini değiştiriyor. Rakamlar yerelleştirildi (ör. Arapça, Farsça, Bengalce). Sağdan sola dillerde yerleşim korundu. Üreteç eksik çeviriye izin vermiyor. **12 dilin arayüz çevirisi tam, ancak Türkçe ve İngilizce dışındakileri anadili konuşan biri gözden geçirmedi.** Uygulama bunu dil listesinde açıkça yazıyor. | LanguageRegistryTest ✓, üreteç ✓ |
| 16 | Başlık görselleri | Tamamlandı ancak test edilmedi · Fotogerçekçi 3D render: **Teknik engel nedeniyle tamamlanamadı** | 7 görselin hepsi üretildi (4000×2400, 5:3; `tools/header/render_header.py`). Sahne, kamera ve bütün nesneler aynı; yalnız ışık, gökyüzü, atmosfer ve renkler değişiyor. Onaylanan İmsak görseli piksel piksel aynı kaldı. Ağaç ve sarmaşık geometrisinin yedi görselde birebir aynı olduğu ölçüldü. Yazı, logo, insan ve kuş yok; dört minare tam, kubbe kesilmiyor. Sol-orta yazı alanında beyaz yazının en kötü noktadaki kontrastı: gece görsellerinde en az 14:1, gündüz görsellerinde en az 5,0:1. **Uygulama:** 2000×1200 WebP (yedisi toplam 415 KB). Aktif vakte göre otomatik değişiyor ve 0,9 sn'lik geçişle yer değiştiriyor. Gündüz görsellerinde hafif karartma, sonraki namaz kartında koyu cam panel var. Bu sayede beyaz yazı kartın %98'inde en az 4,8:1 kontrastta (ölçüldü). Bu ortamda fotogerçekçi 3D render aracı olmadığı için görseller kodla üretilmiş özgün illüstrasyonlardır. | HeaderPeriodTest ✓, kontrast ölçümü ✓ |
| 17 | 3D ikon seti | Tamamlandı ancak test edilmedi | 34 ikonun hepsi üretildi (`docs/IKON_ENVANTERI.md`, bölüm 5–7). Her ikonun 1024×1024 iki ana dosyası var: saf beyaz zeminli ve şeffaf. Hepsinde aynı ışık (sol üstten yumuşak stüdyo ışığı), aynı malzemeler, sıcak toprak tonları ve hafif 3/4 açı kullanıldı. Nesne kadrajın %79–80'ini kaplıyor; çok hafif zemin gölgesi var. Yazı, çerçeve, insan veya el yok. İkonlar projeye eklenen bir 3D ışın izleme işleyicisiyle üretildi (`tools/icons/`); model, doku veya fotoğraf hazır alınmadı. **Uygulama:** 48 dp tabanlı 5 yoğunlukta WebP. Ana sayfa hızlı erişim, vakit satırı, Vakitler ekranı, özellik merkezi, Eğitim Merkezi, Mübarek günler ve Mevlid kartlarında kullanılıyor. Onaylanan öneri doğrultusunda alt gezinme düz ikonlarla kaldı. | çıktı denetimi ✓ (kenarlar saf beyaz, kaplama oranı) |
| 18 | Camiler | Tamamlandı ancak test edilmedi | Sonsuz yükleme giderildi; kök neden bölüm 4'te. Arama artık kendi kısa zaman aşımlarını kullanıyor, en fazla 45 sn sürüyor ve ekrandan çıkınca iptal ediliyor. Mevcut üç Overpass sunucusu sırayla deneniyor. Hiçbiri yanıt vermezse aynı bölgenin en fazla 7 günlük gerçek sonuçları tarihiyle gösteriliyor. Çevrimdışı, zaman aşımı ve izin reddi için ayrı mesaj ve yeniden deneme var; izin yoksa şehir araması kullanılabiliyor. Sonuçlar mesafeye göre sıralı; harita ve yol tarifi var. Sağ üstteki üç çizgili ikon kaldırıldı; harita ve liste artık birlikte gösteriliyor. Uydurma veri yok. | MosqueFetchPolicyTest ✓ |
| 19 | Saat başı ayet | Tamamlandı ancak test edilmedi | Ana sayfa kartı, widget ve isteğe bağlı sessiz bildirim aynı ayeti gösteriyor. Havuzda bir veya iki ayet uzunluğunda 72 kayıt var. Seçim deterministik; bir döngü içinde ayet tekrarlanmıyor. Favori ve son 24 saatin listesi var. Arapça metin ve meal, kullanıcının indirdiği Tanzil tabanlı veritabanından geliyor. Bildirim kilit ekranında görünüyor; **kilit ekranının kendisi değiştirilmiyor**. | HourlyAndSpecialDayTest ✓ |
| 20 | Geri sayım | Tamamlandı ancak test edilmedi | İsteğe bağlı kalıcı bildirim, "İkindi Vaktine Kalan Süre: 01:24:36" biçiminde. Sayacı sistem kronometresi yürütüyor; **saniyelik arka plan işi yok**. Bildirim her vakitte yenileniyor; vakit geçerse kendiliğinden kalkıyor. | — |
| 21 | Bildirim sesi | Tamamlandı ancak test edilmedi | Özgün 4 sn ses üretildi (`res/raw/qiblio_chime.ogg`; tepe seviyesi yaklaşık −3 dBFS). Ses seçilebiliyor, önizlenebiliyor ve kapatılabiliyor. Üretim betiği projede (`tools/sound/make_chime.py`). | dosya ölçümü ✓ |
| 23 | Bildirim güvenilirliği | Tamamlandı ancak test edilmedi | Kandil ve bayram hatırlatmaları eklendi. Her planlama sonucu kaydediliyor ve ayarlarda görünüyor; planlama başarısız olursa ana sayfada uyarı çıkıyor. **%100 teslim garantisi verilmiyor;** bu bilgi uygulamada da yazıyor. Ayrıntılar bölüm 11'de. | HourlyAndSpecialDayTest ✓ |
| 24 | Başlık taşmaları | **Kısmen tamamlandı** | Kontrollü küçültme yapan AutoSizeText eklendi. Kelime ortasından bölmüyor; önce yazıyı küçültüyor, sonra iki satıra geçiyor. Üst çubuklarda, bölüm başlıklarında, ana sayfa kutucuklarında, vakit satırında ve ders kitabı ekranlarında kullanılıyor. **Eksik:** bütün ekranların cihazda tek tek gözden geçirilmesi. | — |
| 25 | Mevlid erişim yönetimi | **Tamamlandı ve test edildi** (sunucu) · Uygulama tarafı: Tamamlandı ancak test edilmedi | Panelde 4 erişim modu ve kullanıcı grupları var. Kararı sunucu veriyor; hata olursa içerik kilitli kalıyor. Ayrıntılar bölüm 10'da. | test_round22 ✓ (11 test) |
| 26 | Logo | Tamamlandı ancak test edilmedi | Mevcut logo (`ic_qiblio_mark`) söz kartı filigranında aynen kullanılıyor; yeni logo çizilmedi. Uygulama ikonu değişmedi. | — |
| 27 | Tasarım sistemi | Tamamlandı ancak test edilmedi | Osmanlı premium paleti: lacivert, petrol yeşili, sıcak altın, bakır/bronz, krem/bej. Açık ve koyu temada ölçülen 30 metin/zemin çiftinin hepsi WCAG AA düzeyinde (en düşük 4,54:1). Kartlarda yumuşak gölge, motiflerde sekiz köşeli yıldız var. Açılış ekranı, widget ve bildirim renkleri güncellendi. | kontrast ölçümü ✓ |
| 28 | Güvenlik | Tamamlandı ve test edildi (sunucu) | Ayrıntılar bölüm 17'de. | pytest ✓ |
| 29 | Performans | Tamamlandı ancak test edilmedi | Ayrıntılar bölüm 16'da. | — |

## 4. Düzeltilen hatalar

1. **Yakındaki Camiler sürekli yükleniyordu.**
   - **Kök neden:** Cami araması, Kur'an indirmeleri için ayarlanmış ortak HTTP istemcisini kullanıyordu (okuma süresi 90 sn, tek istek için üst sınır 180 sn). Üç sunucu sırayla denendiğinde bir arama dakikalarca sürebiliyordu ve istek iptal edilemiyordu. Ayrıca 5 saniye içinde yapılan ikinci arama hata veriyordu.
   - **Çözüm:** Kısa zaman aşımları (bağlantı 8 sn, okuma 20 sn, istek 25 sn), toplam 45 sn sınırı ve iptal edilebilir istekler. İkinci arama artık hata vermek yerine kısa bir süre bekliyor.
2. **Mübarek gün adları ve başlık düzeni düzeltildi:**
   - "Âşûrâ Günü" → "Aşure Günü"
   - "Arefe Günü" → "Arife Günü"
   - "Mübarek gün ve geceler" → "Mübarek Gün ve Geceler"
   - "Tavsiye edilen ibadetler" → "Tavsiye Edilen İbadetler"
3. **Uzun başlıklarda harfler alt satıra tek tek düşüyordu (§24).** AutoSizeText ile giderildi; kalan ekranlar cihazda kontrol edilmeli.
4. **Bildirim planlaması başarısız olduğunda kullanıcı bunu göremiyordu.** Artık her planlama sonucu kaydediliyor; başarısızlıkta ana sayfada uyarı çıkıyor.
5. **Tesbih sayımları kaybolabiliyordu.** Sayaç 0,4–1,5 sn gecikmeyle kaydediliyordu; bu sırada uygulama kapatılırsa son sayımlar kaybolabiliyordu. Artık uygulama arka plana alınınca hemen kaydediliyor.
6. **Vakit satırında iki vakit çifti aynı ikonu kullanıyordu.** İmsak ile Akşam, Güneş ile Öğle aynı ikonu paylaşıyordu. Artık her vaktin ayrı bir 3D ikonu var.
7. **Söz fotoğraflarında lisans riski vardı.** Panelden söze eklenen fotoğraflarda CC BY-SA lisansı artık reddediliyor. Bu sürümde fotoğraflar paylaşılan JPG'ye işlendiği için bu lisansın "aynı lisansla paylaşım" şartı ihlal edilebilirdi.

## 5. Eklenen ekranlar

**Uygulama**

- Söz kartı önizleme, kaydetme ve paylaşma penceresi
- Dünya saatleri ekranı ve şehir seçme penceresi
- Konum ekranında saat dilimi kartı
- Ana sayfada saat dilimi değişikliği uyarısı
- Aylık vakitlerde takvim görünümü
- Saat Başı Ayet kartı ve son 24 saatin listesi
- Ders Kitabı ekranları:
  - Peygamberler: kapak ızgarası
  - Siyer: Mekke ve Medine sekmeleri, zaman çizelgesi
  - İlmihal: Ortak, 4 mezhep ve Karşılaştırma sekmeleri
  - Dört Halife: sekmeler ve başlık durumu
- Ayarlarda yeni bölümler: kandil ve bayram hatırlatmaları, geri sayım, saat başı ayet bildirimi, Qıblio sesi, son planlama durumu
- Dil seçimi ekranı: arama, bayraklar ve bölge seçimi eklendi
- Kalıcı geri sayım bildirimi (`notification_countdown.xml`)

**Yönetim paneli**

- Kullanıcı grupları listesi ve grup ayrıntısı sayfası
- Mevlid sayfasında "Erişim" kartı
- Kullanıcı ayrıntısında gruplar bölümü
- Yeni içerik türü: Söz kartı fotoğrafları

## 6. Güncellenen bileşenler

- **Ortak bileşenler** (`Components.kt`):
  - AutoSizeText ve yumuşak kart gölgesi.
  - Başlık bandında arka plan görseli katmanı; görsel varken yıldız deseni gizleniyor.
  - `SettingRow` ve `SectionTitle` artık 3D ikonu renklendirmeden gösterebiliyor (`art` parametresi).
- **Ana ekran başlığı** (`HeaderBackdrop.kt`, `HomeScreen.kt`):
  - Yedi vakit görseli otomatik değişiyor; geçiş yumuşak.
  - Gündüz görsellerinde hafif karartma var.
  - Görsel varken konum etiketi ve sonraki namaz kartı koyu cam görünümünde.
- **Gezinme** (`QiblioRoot.kt`): geniş ekranda yan gezinme çubuğu; dünya saatleri rotası.
- **Tema** (`Theme.kt`, `colors.xml`, `themes.xml`, widget arka planı): yeni palet.
- **Biçimlendirme** (`Formatters`, `LocaleHelper`): yerel tarih, saat ve sayı biçimleri; bölge desteği.
- **Panel görsel önbelleği** (`PanelImageCache.kt`): dışa aktarma için yüksek çözünürlüklü yükleme; bayt sınırlı bellek önbelleği; disk sınırı.
- **Cami servisi** (`ExternalServices.kt` içindeki `MosqueRepository`).
- **Bildirimler:** `PrayerAlarmScheduler`, `AlarmDeliveryLog`, `NotificationHelper`, `AdhanService`, `Receivers`.
- **Widget** (`DailyWidgetProvider.kt`): ana sayfadaki saat başı ayetle aynı ayeti gösteriyor.
- **Ekranlar:** ana sayfa, söz bölümü, tesbih, vakitler, eğitim ve ders ekranları, Mevlid, ayarlar ve ilk kurulum ekranı. 3D ikonlar ayrıca özellik merkezine (Profil) eklendi.
- **Sunucu:** `api.py`, `admin.py`, `admin_ops.py`, `db.py`, `content_types.py`, `services.py` ve panel şablonları.

## 7. Kullanılan yeni API'ler

**Android.** Hepsi Android SDK'da veya projede zaten bulunan kütüphanelerde var; yeni bağımlılık eklenmedi.

- `MediaStore` (`RELATIVE_PATH`, `IS_PENDING`): galeriye kayıt. Android 8–9 için `WRITE_EXTERNAL_STORAGE` izni (yalnız `maxSdkVersion 28`).
- `FileProvider` ve `ClipData`: paylaşım.
- `StaticLayout.Builder` ve `TextDirectionHeuristics`: JPG'ye metin yerleştirme (sağdan sola diller dahil).
- Compose: `CanvasDrawScope`, `TextMeasurer`, `LineBreak.Heading`, `Hyphens.None`, `NavigationRail`, `AnimatedContent`, `ScrollableTabRow`, `FlowRow` ile `fillMaxRowHeight`.
- Bildirim: `RemoteViews` kronometresi (`setChronometer`, `setChronometerCountDown`) ve `setTimeoutAfter`.
- `AlarmManager.setWindow` (`RTC`): saat başı ayet için; cihazı uyandırmaz.
- `java.time`: `ZoneRules` (yaz saati, sonraki geçiş), `DecimalStyle`, `WeekFields`; ayrıca `DateFormat.getBestDateTimePattern`.
- `ConnectivityManager` ve `NetworkCapabilities`: çevrimdışı durumu zaman aşımından ayırmak için.

**Sunucu – mobil API**

- Mevlid listesinde yeni alanlar: `lock_reason` (`premium`, `group`, `unavailable`) ve `access_mode`.
- Mevlid oynatmada yeni hata kodları: `group_required` (403) ve `access_unavailable` (503).
- İçerik akışında yeni tür: `quote_photo`.

**Sunucu – yönetim paneli**

- `POST /admin/mevlid/access` (yetki: `mevlid.manage`)
- `GET` ve `POST /admin/user-groups`, `GET /admin/user-groups/<id>`, `POST /admin/user-groups/<id>/action` (yetki: `users.view` / `users.manage`)

**Dış servisler:** Yeni dış servis eklenmedi. Cami verisi, mevcut OpenStreetMap Overpass sunucularından geliyor.

## 8. Güncellenen veri kaynakları

- **Ders paketi** (`assets/learning/lessons_tr.json`): sürüm 1 → 2; 118 ders, yaklaşık 11.150 kelime. Kaynak modüller `tools/content/` klasöründe; `build_lessons.py` paketi üretiyor ve denetliyor.
- **Arayüz metinleri:** 12 dilin her birinde 814 → 934 metin. Kaynak: `tools/i18n` (yeni v4 katmanı).
- **Saat başı ayet havuzu** (`HourlyVerses.kt`): günün ayeti ve söz havuzlarından seçilmiş, bir veya iki ayet uzunluğunda 72 kayıt. Yalnız ayet numaraları saklanıyor; metin ve meal Tanzil tabanlı veritabanından geliyor.
- **Söz kartı fotoğraf havuzu:** panelde yeni içerik türü; şu an boş.
- **Mübarek gün hatırlatmaları:** mevcut Hicrî takvim hesabını kullanıyor (Ümmü'l-Kurâ ya da resmî ilan).

## 9. Veritabanı değişiklikleri

- **Sunucu (SQLite):** şema sürümü 2 → 3.
  - Yeni tablolar: `app_user_groups` ve `app_user_group_members` (dizinli).
  - Mevlid erişim ayarı mevcut ayarlar düzeninde üç anahtarla tutuluyor: `mevlid_access_mode`, `mevlid_access_groups`, `mevlid_groups_include_premium`.
  - Şema, sunucu açılırken ve yedekten geri yüklemeden sonra otomatik yükseltiliyor.
- **Uygulama (Room):** değişiklik yok; göç gerekmiyor. Yeni dersler mevcut ders tablolarını kullanıyor.
- **Uygulama ayarları (DataStore):** yeni anahtarlar `notif_special_days`, `notif_countdown`, `notif_hourly_verse`, `world_cities` ve `region`. Ses seçeneklerine `QIBLIO` eklendi.
- **Önbellekler:** cami sonuçları `cache/mosques` klasöründe tutuluyor (en fazla 20 arama, en fazla 7 gün). Paylaşılan görseller `cache/shared` klasöründe 24 saat sonra temizleniyor.

## 10. Premium yönetiminin çalışma şekli (Mevlid-i Şerif)

1. Yönetici, panelde Mevlid sayfasındaki **Erişim** kartından dört moddan birini seçer:
   - **Bölüm ayarına göre:** her bölümün kendi "ücretsiz / Premium" ayarı geçerli (önceki davranış).
   - **Herkese ücretsiz.**
   - **Yalnız Premium.**
   - **Seçili kullanıcı grupları:** yalnız seçilen grupların üyeleri; istenirse Premium aboneler de.
2. Seçim sunucuda saklanır ve denetim kaydına önceki ve yeni değeriyle yazılır.
3. Uygulama Mevlid listesini istediğinde **kararı sunucu verir.** Kilitli bölümler için neden de gönderilir: `premium`, `group` veya `unavailable`. Uygulama nedene göre uyarı gösterir: Premium'a geçiş, grup yetkisi gerekli ya da "şu an doğrulanamadı" ve yenile düğmesi.
4. Ses dosyası istendiğinde aynı karar yeniden uygulanır. Liste atlanarak içeriğe ulaşılamaz.
5. Premium veya grup bilgisi okunamazsa içerik **kilitli kalır**. Ayar bozuksa sunucu güvenli moda ("bölüm ayarına göre") döner.
6. Mod değişikliği için uygulama güncellemesi gerekmez.
7. Kullanıcı grupları panelin **Kullanıcı grupları** sayfasından yönetilir: grup oluşturma, üye ekleme ve çıkarma, yeniden adlandırma, silme. Bu işlemler de denetim kaydına yazılır. Editör rolü erişim modunu ve grupları değiştiremez.

## 11. Bildirim sisteminin çalışma şekli

- **Vakit bildirimleri:** `AlarmManager` ile kuruluyor. Kesin alarm izni varsa `setExactAndAllowWhileIdle` kullanılıyor. İzin yoksa `setAndAllowWhileIdle` kullanılıyor; bu durumda Android bildirimi birkaç dakika geciktirebilir.
- **Planlama günlüğü:** Her planlamanın sonucu kaydediliyor: kesin, yaklaşık, başarısız ya da "planlanacak bir şey yok". Ayarlarda son durum görünüyor; başarısızlıkta ana sayfada uyarı çıkıyor.
- **Kandil ve bayram hatırlatmaları:** Kandil gecelerinde sabah; Ramazan başlangıcında ve bayramlarda bir akşam önce. Varsayılan olarak açık; ayarlardan kapatılabiliyor.
- **Kalıcı geri sayım:** İsteğe bağlı, varsayılan olarak kapalı. Her vakit girişinde sessiz bir alarm, bildirimi bir sonraki vakte taşıyor. Aradaki saniyeleri sistem kronometresi sayıyor.
- **Saat başı ayet:** İsteğe bağlı, varsayılan olarak kapalı. Cihazı uyandırmayan bir alarmla gösterilen, sessiz ve kilit ekranında görünen bir bildirim.
- **Ses:** Qıblio sesi ayrı bir bildirim kanalında (`prayer_qiblio_tone`).
- **WorkManager neden eklenmedi:** Kesin saat garantisi vermez; namaz vakti bildirimi için uygun değildir.
- **FCM neden eklenmedi:** Sunucudan push ve Google servisleri gerektirir. Vakitler cihazda hesaplandığı için gereksizdir; gizlilik açısından da tercih edilmedi.
- **Sınır:** Bazı üreticilerin pil tasarrufu ayarları alarmları geciktirebilir. Bu yüzden %100 teslim garantisi verilemez.

## 12. Konum ve GMT sisteminin çalışma şekli

- **Hesap:** Vakitler kayıtlı konumun **IANA saat diliminde** hesaplanıyor (ör. Europe/Istanbul). Offset ve yaz saati kuralları `java.time` veritabanından geliyor; sabit "+3" gibi değerler kullanılmıyor.
- **Gösterim:** "GMT+3 (UTC+3)" ve "GMT+5:30 (UTC+5:30)" biçiminde. Bu bilgi vakitler ekranının alt başlığında ve konum ekranındaki saat dilimi kartında yer alıyor. Kartta ayrıca yerel saat, tarih, yaz saati durumu ve sonraki saat değişikliği var.
- **Sınır bölgeleri:** GPS konumu 60 km içinde başka saat dilimindeki bir katalog kentine yakınsa uyarı çıkıyor. O kentin saat dilimine tek dokunuşla geçilebiliyor. Değişiklik kullanıcı onayı olmadan yapılmıyor.
- **Yolculuk:** Cihaz saati kayıtlı konumdan farklı bir dilime geçerse ana sayfada uyarı çıkıyor. Kullanıcı konumu güncelleyene kadar vakitler kayıtlı yere göre hesaplanıyor. Arka planda konum alınmıyor.
- **Dünya saatleri:** Varsayılan şehir Mekke. Katalogdaki herhangi bir şehir eklenebiliyor; her şehrin kayıtlı konumla saat farkı ("+2" gibi) gösteriliyor.
- **Konum izni yoksa:** Şehir araması kullanılabiliyor.

## 13. Eğitim içeriklerinin kaynakları

Dersler aşağıdaki kaynaklara dayanılarak yazıldı. Her dersin kaynakları uygulamada dersin altında listeleniyor.

- **Kur'an:** Kur'an-ı Kerim; Diyanet İşleri Başkanlığı, *Kur'an Yolu Türkçe Meal ve Tefsir*. Arapça metin ve ayet doğrulaması: Tanzil Projesi.
- **Hadis:** Buhârî, *Sahîh*; Müslim, *Sahîh*; Ahmed b. Hanbel, *el-Müsned*. Hadisler kitap ve bölüm adıyla veriliyor.
- **Siyer ve tarih:** İbn Hişâm, *es-Sîretü'n-nebeviyye*; İbn Sa'd, *et-Tabakātü'l-kübrâ*; Taberî, *Târîhu'r-rusül ve'l-mülûk*.
- **Ansiklopedi:** Türkiye Diyanet Vakfı İslâm Ansiklopedisi (TDV İA), ilgili maddeler.
- **Hanefî fıkhı:** Merğînânî, *el-Hidâye*; Mevsılî, *el-İhtiyâr li-ta'lîli'l-Muhtâr*; İbn Âbidîn, *Reddü'l-muhtâr*; Diyanet İşleri Başkanlığı, *İlmihal I: İman ve İbadetler*.
- **Şâfiî fıkhı:** Nevevî, *Minhâcü't-tâlibîn*; Hatîb eş-Şirbînî, *Muğni'l-muhtâc*; Ebû Şücâ', *el-Gāye ve't-takrîb*.
- **Mâlikî fıkhı:** Halîl b. İshâk, *el-Muhtasar*; Dirdîr, *eş-Şerhu's-sağîr*; İbn Âşir, *el-Mürşidü'l-muîn*.
- **Hanbelî fıkhı:** İbn Kudâme, *el-Muğnî* ve *Umdetü'l-fıkh*; Buhûtî, *er-Ravzu'l-murbi'*; Hacâvî, *Zâdü'l-müstakni'*.
- **Karşılaştırmalı fıkıh:** İbn Rüşd, *Bidâyetü'l-müctehid*; Abdurrahman el-Cezîrî, *el-Fıkh ale'l-mezâhibi'l-erbaa*; Vehbe ez-Zuhaylî, *el-Fıkhu'l-İslâmî ve edilletüh*.
- **Dinî günler:** Diyanet İşleri Başkanlığı, *Dinî Günler Takvimi*.

**Önemli:** İçerikler yayından önce bir ilim heyeti tarafından incelenmelidir. Uygulama ders kitabında bunu açıkça belirtiyor.

## 14. Görsel ve ikon dosyaları

| Dosya | Durum |
|---|---|
| 7 başlık görseli: `01_imsak` … `07_yatsi` (4000×2400 PNG ve JPG) | Üretildi. Görsel paketinde ve gönderilen dosyalarda yer alıyor. Uygulamada `res/drawable-nodpi/header_*.webp` olarak 2000×1200 boyutunda kullanılıyor. Yeniden üretmek için: `python3 tools/header/render_header.py all <klasör> 4000` |
| 34 adet 3D ikon: `NN_ic3d_<ad>.png` ve `NN_ic3d_<ad>_transparent.png` (1024×1024) | Üretildi. Görsel paketinde yer alıyor. Uygulamada `res/drawable-{mdpi…xxxhdpi}/ic3d_<ad>.webp` olarak 48–192 px boyutlarında. Ayrıntılar: `docs/IKON_ENVANTERI.md` |
| Söz kartı çizimleri | Mevcut 4 tema çizimi kodla çiziliyor; JPG için ölçeklenebilir hale getirildi. Ayrı dosya yok. |
| Peygamber kapakları | Kodla çiziliyor; ayrı dosya yok. |
| Logo | Mevcut `ic_qiblio_mark.xml`; değişmedi. |
| Bildirim sesi | `res/raw/qiblio_chime.ogg`: 4,0 sn, Vorbis, 44,1 kHz mono, tepe −2,9 dBFS. |

## 15. Android uyumluluğu

- **Sürüm sınırları korundu:** minSdk 26 (Android 8.0), targetSdk 35 (Android 15).
- **minSdk analizi:**
  - API 26 ve üzeri cihazlar toplamın %99,0'ı (Google'ın Android Studio dağılım verisi, 1 Ekim 2026).
  - API 21'e inmek yaklaşık 0,9 puan kazandırır. Ancak bu, `java.time` için desugaring ve onlarca sürüm kontrolü gerektirir.
  - Kazanç küçük, risk yüksek olduğu için **minSdk 26 korundu.**
- **Sürüme bağlı kod yolları:**
  - Depolama izni yalnız Android 8–9'da isteniyor.
  - Kesin alarm izni Android 12 ve üzerinde gerekiyor.
  - Bildirim izni Android 13 ve üzerinde gerekiyor.
  - Geri sayımda kullanılan kronometre API'si Android 7'den beri var; minSdk'nın altında kaldığı için sorun yok.
- **Cihaz ve emülatör testi yapılmadı.** İlk derlemeden sonra denenmesi gerekenler bölüm 21'de.

## 16. Performans

Cihazda ölçüm yapılmadı; açılış süresi, bellek ve pil ölçümleri gerçek cihaz gerektirir. Tasarımda alınan önlemler:

- **Fotoğraflar:** Alt örneklenerek çözülüyor. Bellek önbelleği 24 MB, disk önbelleği 80 MB ile sınırlı; tek dosya en fazla 12 MB.
- **Söz kartı önizlemesi:** Ekranda 2160×2700 yerine 1080×1350 önizleme gösteriliyor.
- **Arka plan işleri:** Geri sayım için saniyelik iş yok; saat başı ayet cihazı uyandırmıyor.
- **Cami araması:** En fazla 45 sn bekleniyor. Sonuçlar 30 dakika taze kabul ediliyor; diskte 7 güne kadar saklanıyor.
- **Ders paketi:** Uygulamayla geliyor ve çevrimdışı çalışıyor.
- **Başlık görselleri:** 2000×1200 WebP, yedisi toplam 415 KB. `drawable-nodpi` klasöründeler, bu yüzden Android onları büyütmüyor. Bellekte bir görsel yaklaşık 9 MB yer kaplıyor; yalnız 0,9 sn'lik geçiş sırasında iki görsel birden bellekte oluyor.
- **3D ikonlar:** Her yoğunluk için ayrı WebP var (48 dp taban; 34 ikon × 5 yoğunluk toplam 773 KB). Cihaz kendi yoğunluğundakini yüklüyor. Bir ikon en fazla 192×192 px, yani bellekte yaklaşık 144 KB.
- **Sunucu:** Premium ve grup bilgisi istek başına bir kez okunuyor (test edildi).

## 17. Güvenlik testleri

- **Sunucu test paketi (93 test)** güvenlikle ilgili şu dosyaları içeriyor:
  - Panel girişi ve oturumlar (`test_admin_auth`)
  - Rol yetkileri (`test_rbac`)
  - Genel güvenlik (`test_security`)
  - Gizli bilgilerin kayıtlara yazılmaması (`test_secret_logging`)
  - Satın alma doğrulaması (`test_purchases`)
  - Yedekler ve yüklemeler (`test_backup_and_uploads`)
- **Bu sürümde eklenen testler:**
  - Mevlid erişiminin sunucuda karar verilmesi
  - Hata durumunda içeriğin kilitli kalması
  - Editörlerin erişim modunu ve grupları değiştirememesi
  - Söz kartı fotoğraf lisans kuralları
- **Gizli bilgi taraması temiz:** Kodda API anahtarı, şifre veya özel anahtar yok. Yalnız `.env.example` dosyaları var ve gizli değerleri boş.
- **Debug imza anahtarı:** `app/signing/debug.keystore`, standart şifreli Android debug anahtarıdır; 2.1'de de vardı ve belgelidir. Yalnız test içindir. Google Play'e yüklemeden önce kendi imza anahtarınızı oluşturmanız gerekir (README).
- **Uygulama izinleri:** Yeni izin yalnız Android 8–9'daki depolama izni; kayıt sırasında isteniyor. FileProvider yalnız önbellekteki `shared` klasörünü açıyor.
- **Panel:** İşlemler yetki kontrollü, CSRF korumalı ve denetim kayıtlı.
- **Belge:** Veri akışı belgesi (`docs/GIZLILIK_VERI_AKISI.md`) güncellendi.
- **Yapılmadı:** Uygulamanın cihazda güvenlik denetimi (ör. ağ trafiği incelemesi) ve sızma testi.

## 18. Başarısız testler

Son çalıştırmada (30 Kasım 2026) başarısız test yok:

| Kontrol | Sonuç |
|---|---|
| Sunucu ve panel testleri (pytest) | 93/93 geçti |
| Android birim testleri (saf Kotlin, Kotlin 2.0.21 derleyicisiyle) | 99/99 geçti |
| Çeviri üreteci (12 dil) | 934 metin, eksik yok |
| Ders paketi doğrulayıcısı | 118 ders geçerli ve güncel |
| Kotlin sözdizimi (gerçek Kotlin ayrıştırıcısı) | 152 dosya, 0 hata |
| Kaynak referansları (`R.*`) | 972 referans, eksik yok |
| Görsel çıktılar | 7 başlık görseli ve 34 ikon: ölçüler, kenarların saf beyazlığı, kaplama oranı ve koyu/açık temada görünüm kontrol edildi |
| Gizli bilgi taraması | Temiz |

**Çalıştırılamayan testler**

- `PlatformDataTest` (2 test): Android sınıflarına bağlı; yalnız CI'da Gradle ile çalışır.
- Android derlemesi, arayüz testleri ve cihaz testleri: SDK ve emülatör yok.

**Geliştirme sırasında yakalanıp düzeltilen hatalar**

- Fotoğraf lisansı denetiminde bir mantık hatası.
- Deneysel bir Compose API'sinin kullanılması.
- Bazı dillerde yerel rakam üretebilecek bir biçimlendirme.
- Başlık görselinde yüksek çözünürlükte açılan boşluklar.
- Kontrolde yakalanan bilgi hataları. Örneğin Zekeriyyâ kıssasındaki "üç gün" (Âl-i İmrân 3:41) ve "üç gece" (Meryem 19:10) ayrımı düzeltildi; Bedir esirlerinin okuma yazma öğreterek fidye ödemesi "rivayet" olarak işaretlendi.

## 19. Eksik kalan özellikler

- **Eğitim (§8–§11):**
  - **Peygamberler:** 9 başlık hiçbir sayfada yok: tarihsel ve coğrafi bağlam, soyu ve ailesi, yaşadığı toplum, peygamberlik görevi, kavmine gönderiliş amacı, karşılaştığı zorluklar, sabır ve mücadelesi, hadislerdeki yeri, İslam kaynaklarındaki önemi. Kısmen yazılan başlıkların eksikleri: "Önemli hayat olayları" 17, "Mucizeleri" 18, "Tebliğ ettiği mesajlar" 6 sayfada yok. Haritalar yok.
  - **Siyer:** 304 anlatım başlığından 194'ü yazılmadı. Haritalar ve tarihsel mekân görselleri yok.
  - **İlmihal:** Şâfiî, Mâlikî ve Hanbelî için 16'şar konu (toplam 48) yazılmadı.
  - **Dört Halife:** 25 başlık yazılmadı.
- **§17:** "Ana sayfa" ve "Profil" 3D ikonları üretildi ama kullanılmıyor, çünkü onaylanan öneri gereği alt gezinme düz ikonlarla kaldı. Bazı küçük başlık ikonları ve bilgi kutuları da (ör. günün ayeti kartı başlığı) Material ikon olarak kaldı.
- **§14, §24:** Ekranların cihazda tek tek kontrolü (katlanabilir, yatay, küçük ekran).
- **§29:** Cihazda performans ve pil ölçümleri.
- **İnsan incelemesi:** Çevirilerin anadili konuşanlarca, dini içeriğin ilim heyetince incelenmesi.

## 20. Dış servis veya lisans gerektiren özellikler

- **Söz kartı fotoğrafları:** Ticari kullanıma ve dağıtıma uygun lisanslı fotoğraflar gerekiyor (Unsplash, Pexels, Pixabay, kendi çekiminiz veya yazılı izin). Panel lisans kurallarını denetler. Ancak fotoğrafın içeriğini (tanınabilir kişi, marka, uygunsuz öğe) bir insanın kontrol etmesi gerekir.
- **Cami ve harita verisi:** OpenStreetMap verisi ODbL lisanslıdır; uygulamada atıf gösteriliyor.
- **Premium:** Google Play Faturalandırma (mevcut).
- **Fotogerçekçi 3D başlık görselleri:** Bu ortamda olmayan bir 3D render aracı ya da bir tasarımcı gerekiyor. Teslim edilen görseller kodla üretilmiş illüstrasyonlardır. `tools/header/render_header.py` içindeki sahne ve ışık tanımları tasarımcıya brif olarak verilebilir. 3D ikonlar ise burada gerçek 3D geometriyle işlendi; dış servis gerekmedi.
- **İnsan incelemesi:** İlim heyeti ve anadili konuşan çevirmenler.

## 21. Derleme durumu

- **Derlenmedi.** Bu ortamda Android SDK yok; internet erişimi de kapalı olduğu için Gradle bağımlılıkları indirilemiyor. Bu yüzden **APK üretilmedi.**
- **Yapılan denetimler:**
  - Saf Kotlin kodu, Kotlin 2.0.21 derleyicisiyle derlendi ve test edildi.
  - Bütün Kotlin dosyaları gerçek ayrıştırıcıyla denetlendi.
  - Kaynak referanslarının hepsi kontrol edildi.
- **Nasıl derlenir:**
  1. ZIP'i bir GitHub deposuna yükleyin.
  2. **Actions → "Build Qiblio APK"** iş akışı sırasıyla şunları çalıştırır:
     - Android birim testleri
     - `assembleDebug`
     - Sunucu testleri (ders paketi denetimi dahil)
     - Yeni eklenen dil denetimi
  3. Debug APK iş akışının çıktılarında (artifacts) yer alır.
- **İlk derlemede özellikle izlenecek Compose API'leri:** `CanvasDrawScope.draw`, `ScrollableTabRow`, `FlowRowScope.fillMaxRowHeight`, `NavigationRail`, `VerticalDivider`, `TextMeasurer`, `LineBreak.Heading` ve `Hyphens.None`. Hepsi kullanılan Compose BOM'unda (2024.12.01) bulunuyor.
- **İlk derlemeden sonra cihazda denenmesi gerekenler:**
  - Söz kartı: kaydetme (Android 9 ve 14) ve paylaşma
  - Geri sayım bildirimi ve saat başı ayet
  - Kandil hatırlatması (cihaz tarihi değiştirilerek)
  - Tablette yan gezinme çubuğu
  - Arapça ve Urduca'da sağdan sola yerleşim; Arapça ve Farsça rakamlar
  - Camiler: çevrimdışı, zaman aşımı ve izin reddi durumları
  - Başlık görselinin vakit değişince yumuşak geçişle değişmesi; gündüz görsellerinde başlık yazılarının okunurluğu
  - 3D ikonların açık ve koyu temada, küçük ve büyük ekranda görünümü

## 22. Son sürümün teslim durumu

- **`Qiblio_Platform_v2.2.zip`:** Projenin tam kaynak kodu (uygulama, sunucu, panel, araçlar ve belgeler). **APK içermez.** Gizli bilgi yok; yalnız `.env.example` dosyaları var.
- **`Qiblio_Gorseller_v2.2.zip`:** 7 başlık görselinin 4000×2400 PNG ana dosyaları ve 34 ikonun 1024×1024 ana dosyaları (beyaz zeminli ve şeffaf). Her biri ayrı dosyadır; kolaj yok.
- **Ayrıca gönderilenler:** Bu rapor, `docs/IKON_ENVANTERI.md`, `qiblio_chime.ogg` ve başlık görsellerinin JPG kopyaları.
- **Diğer belgeler:** Sürüm notları `docs/SURUM_NOTLARI.txt`; test ayrıntıları `docs/TEST_SONUCLARI.txt`.
- **Sürüm yayına hazır değildir.** Önce derlenmeli, cihazda denenmeli ve dini içerik incelenmelidir.

## 23. Onay durumu

Onay bekleyen iş yok. 30 Kasım 2026'da bütün onayları tek seferde verdiniz. Bu doğrultuda:

- §16 başlık görsellerinin kalan altısı üretildi.
- §17 ikon envanterindeki öneriler aynen uygulandı:
  - 34 ikonun hepsi üretildi.
  - Alt gezinme düz kaldı.
  - İkonlar kodla 3D olarak işlendi.

Görseller ya da ikonlar için değişiklik isterseniz, üretim betikleri projede olduğu için aynı standartla yeniden üretilebilir.

## 24. Yeni ve değişen dosyalar

**Android – yeni dosyalar**

- `domain/share/QuoteImageSpec.kt`, `ui/home/QuoteImageExport.kt`
- `domain/i18n/LanguageRegistry.kt`
- `domain/learning/CurriculumOutline.kt`, `ui/platform/TextbookScreens.kt`
- `domain/time/HeaderPeriod.kt`, `ui/home/HeaderBackdrop.kt`
- `domain/time/ZoneDisplay.kt`, `ui/settings/TimeZoneScreens.kt`
- `domain/places/MosqueFetchPolicy.kt`
- `notifications/PrayerCountdownNotifier.kt`, `res/layout/notification_countdown.xml`
- `notifications/HourlyContent.kt`, `ui/home/HourlyVerseCard.kt`, `domain/quran/HourlyVersePlan.kt`, `data/catalog/HourlyVerses.kt`
- `domain/hijri/SpecialDayReminders.kt`
- `ui/prayer/MonthlyCalendar.kt`
- `res/raw/qiblio_chime.ogg`, `res/xml/file_paths.xml`
- `res/drawable-nodpi/header_{imsak,sabah,gunes,ogle,ikindi,aksam,yatsi}.webp` (7 başlık görseli)
- `res/drawable-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic3d_*.webp` (34 ikon × 5 yoğunluk)
- 7 yeni birim testi: `CurriculumOutlineTest`, `HeaderPeriodTest`, `HourlyAndSpecialDayTest`, `LanguageRegistryTest`, `MosqueFetchPolicyTest`, `QuoteImageSpecTest`, `ZoneDisplayTest`

**Android – değişen dosyalar**

- Ana sayfa (`HomeScreen`, `HomeExtras`, `HomeViewModel`, `QuotesSection`, `HeaderBackdrop`), özellik merkezi (`ProfileScreen`)
- Eğitim ve ders ekranları (`LearnScreens`, `LessonScreens`, `PlatformUi`), Mevlid (`MevlidScreen`), camiler (`ToolScreens`)
- Vakitler (`PrayerTimesScreen`), tesbih (`TesbihScreen`)
- Ayarlar, dil listesi ve ilk kurulum (`SettingsScreens`, `SettingsViewModels`, `OnboardingScreen`, `MainViewModel`, `LocaleHelper`)
- Gezinme (`QiblioRoot`, `Routes`), bileşenler (`Components`), tema (`Theme`), ortak yardımcılar (`Ui`, `Labels`)
- Bildirimler (`PrayerAlarmScheduler`, `AlarmDeliveryLog`, `NotificationHelper`, `AdhanService`, `Receivers`), widget (`DailyWidgetProvider`)
- Veri (`SettingsRepository`, `Settings`, `PlatformApi`, `ExternalServices`, `PanelImageCache`)
- Kaynaklar (`AndroidManifest.xml`, `colors.xml`, `themes.xml`, `widget_background.xml`, 12 dilin `strings.xml` dosyası)
- `lessons_tr.json` (v2, 118 ders), `app/build.gradle.kts` (2.2.0)

**Sunucu**

- Yeni: `access.py`, `templates/admin/user_groups.html`, `templates/admin/user_group_detail.html`, `tests/test_round22.py`, `tests/test_content_pack.py`
- Değişen: `api.py`, `admin.py`, `admin_ops.py`, `db.py` (şema v3), `content_types.py`, `services.py`, `__init__.py` (2.2.0), `templates/admin/mevlid.html`, `templates/admin/user_detail.html`

**Araçlar**

- Yeni:
  - `tools/i18n/v4/*` (12 dil)
  - `tools/content/*` (içerik kaynakları ve doğrulayıcı)
  - `tools/header/render_header.py` (7 ışık ayarı)
  - `tools/icons/sdf3d.py`, `tools/icons/icon_set.py`, `tools/icons/export_android.py` (3D ikon işleyici, 34 sahne, Android dışa aktarımı)
  - `tools/sound/make_chime.py`
- Değişen: `tools/i18n/gen.py` ve mevcut çeviri katmanlarındaki düzeltmeler

**Belgeler ve CI**

- Yeni: bu rapor, `docs/IKON_ENVANTERI.md`
- Güncellenen: `README.md`, `docs/SURUM_NOTLARI.txt`, `docs/TEST_SONUCLARI.txt`, `docs/API_VE_SERVISLER.txt`, `docs/ADMIN_KULLANIM_KILAVUZU.txt`, `docs/GIZLILIK_VERI_AKISI.md`
- `.github/workflows/build-apk.yml`: 12 dilin eksiksiz ve string dosyalarının güncel olduğunu denetleyen adım eklendi.

## Kaynaklar

- Android sürüm dağılımı (Google'ın Android Studio verisi, 1 Ekim 2026): composables.com/android-distribution-chart
- Pixabay İçerik Lisansı: pixabay.com/service/license-summary
- Unsplash Lisansı: unsplash.com/license
- Pexels Lisansı: pexels.com/license
- OpenStreetMap telif ve lisans bilgisi (ODbL): openstreetmap.org/copyright
