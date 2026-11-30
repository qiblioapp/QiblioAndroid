# Qıblio — Kur'an, Kıble, Namaz, Dua (sürüm 2.2.0)

Qıblio; Kur'an-ı Kerim, kıble, namaz vakitleri, dualar, eğitim ve kişisel ibadet takibini bir araya getiren bir **İslami yaşam platformudur**. Proje iki parçadan oluşur:

| Klasör | İçerik |
|---|---|
| `app/` | **Android uygulaması** — Kotlin + Jetpack Compose (Material 3). Android Studio ile doğrudan açılıp derlenir. Temel özelliklerin hepsi sunucusuz, cihazda çalışır. |
| `server/` | **Qıblio sunucusu** — yönetim paneli (`/admin`) + uygulama API'si (`/api/v1`). Python/Flask, SQLite, Docker. İsteğe bağlıdır. |
| `docs/` | **Türkçe kılavuzlar** — geliştirme raporu, yönetici kılavuzu, kurulum, veritabanı/yedekleme, API ve servisler, güvenlik, veri akışı envanteri, sürüm notları, SSS, test sonuçları. |

- **Paket adı:** `com.qiblio.app` · **Sürüm:** 2.2.0 (versionCode 4)
- **Android:** 8.0 (API 26) ve üzeri · **Hedef SDK:** 35
- **Diller:** Türkçe, English, العربية, Deutsch, Français, Español, Русский, اردو, Bahasa Indonesia, Bahasa Melayu, فارسی, বাংলা (Arapça, Urduca, Farsça sağdan sola)
- **Uygulamanın içinde API anahtarı yoktur** (`SecretsExposureTest` her derlemede denetler). Sunucunun isteğe bağlı anahtarları (Google Play, Quran Foundation) yalnızca sunucudaki `.env` / `secrets/` içinde durur.

> 📋 2.2.0'da ne yapıldı, neyin durumu ne, neler bekliyor: **`docs/GELISTIRME_RAPORU_2_2.md`** (2.1.0 raporu: `docs/GELISTIRME_RAPORU.md`)
> 🎨 Görseller: 7 vakit başlık görseli (`tools/header/render_header.py`) ve 34 adet 3D özellik ikonu (`tools/icons/`, ayrıntılar `docs/IKON_ENVANTERI.md`).
> 📘 Yönetim panelinin her ekranı adım adım: **`docs/ADMIN_KULLANIM_KILAVUZU.txt`**
> 🛠 Kurulum: **`docs/UYGULAMA_KURULUM_KILAVUZU.txt`**

---

## 1. Projeyi Android Studio ile açma

1. **Android Studio'yu kurun:** <https://developer.android.com/studio> (*Ladybug 2024.2* veya daha yeni).
2. ZIP'i açın, Android Studio'da **File → Open** ile `QiblioAndroid` klasörünü seçin. "Trust project" sorulursa **Trust**.
3. **Gradle senkronizasyonunu bekleyin** (ilk seferde internetten kütüphaneler iner). JDK uyarısında: *Settings → Build Tools → Gradle → Gradle JDK* = Android Studio'nun JDK'sı (jbr-17/21).
4. Telefon (USB hata ayıklama açık) veya emülatör seçip **▶ Run**.

**Uygulamayı sunucunuza bağlamak için** `gradle.properties` dosyasında:

```properties
qiblio.serverUrl=https://panel.alanadiniz.com   # boş = sunucusuz çalışır
qiblio.mapTileUrl=                              # boş = OpenStreetMap karoları
```

## 2. APK dosyası üretme

- **Android Studio:** *Build → Build App Bundle(s) / APK(s) → Build APK(s)* → `app/build/outputs/apk/debug/Qiblio.apk`
- **Bilgisayara kurulum yapmadan (GitHub Actions):** Projeyi bir GitHub deposuna yükleyin → **Actions** → "Build Qiblio APK" → bitince **Artifacts → Qiblio-debug-apk**. Aynı akış uygulama birim testlerini ve sunucu testlerini de çalıştırır. Depo değişkenleri (*Settings → Secrets and variables → Actions → Variables*): `QIBLIO_SERVER_URL`, `QIBLIO_MAP_TILE_URL` (ikisi de isteğe bağlı).

> **Not:** Proje, Android SDK'sı ve internet erişimi olmayan bir ortamda hazırlandı; bu yüzden teslimatta derlenmiş APK yoktur. Yukarıdaki yollardan biriyle birkaç dakikada üretebilirsiniz.

**Google Play sürümü:** *Build → Generate Signed App Bundle / APK* ile kendi anahtarınızı oluşturun ve `app/build.gradle.kts` içindeki `signingConfig = signingConfigs.getByName("debug")` satırını kendi imza ayarınızla değiştirin. `.jks` dosyasını asla paylaşmayın.

## 3. Sunucu ve yönetim paneli (özet)

Ubuntu bir sunucuda, ZIP'teki `server` klasörünün içinde tek komut:

```bash
sudo bash kurulum.sh
```

Betik alan adınızı sorar; Docker'ı kurar, gizli anahtarları üretir, sunucuyu ve **otomatik HTTPS'i (yerleşik Caddy)** başlatır, başlangıç verilerini yükler (hepsi "İncelemede"), ilk yöneticiyi oluşturur (varsayılan şifre yoktur) ve isterseniz gece yedeğini zamanlar. Ardından `https://panel.alanadiniz.com/admin` adresinden giriş yapın. Elle kurulum, Google Play abonelikleri ve Quran Foundation anahtarları: `docs/UYGULAMA_KURULUM_KILAVUZU.txt`.

**Panel menüleri:** Gösterge paneli · Onay kuyruğu · İbadet istatistikleri · Ayet açıklamaları · Tefsir · Hadisler · Dualar · Eğitim (peygamberler, siyer, ilmihal…) · Bilgi yarışması · Dini özlü sözler · Söz kartı fotoğrafları (lisanslı) · Mevlid-i Şerif (erişim modu: bölüm/ücretsiz/Premium/grup) · Dini günler · Hicri takvim düzeltmeleri · Namaz vakti kuralları · Ezan sesleri · Duyurular ve bildirimler · Geri bildirimler · Çeviri durumu · Diller · Kullanıcılar · Kullanıcı grupları · Yöneticiler ve roller · Premium ve abonelikler · Yedekleme ve dışa aktarma · Sistem ve hata kayıtları · Ayarlar

---

## 4. Özellikler

Alt gezinme çubuğu: **Ana Sayfa · Kur'an · Kıble · Dualar · Eğitim Merkezi · Profil** (dar ekranlarda küçültülmüş, tek satır etiketler).

| Modül | İçerik |
|---|---|
| **Ana sayfa** | Şehir, Hicri + Miladi tarih, sonraki namaz ve saniyeli geri sayım, günün vakitleri, bildirim sorunu uyarısı (izin yoksa), Ramazan modu, kısayollar, Kur'an'a devam, **Yaklaşan Mübarek Günler** (hemen ardından) günün ayeti, günün duası ve hadisi, **Mevlid-i Şerif (Premium)** kartı ve en altta **Dini Özlü Sözler** (günde 5 kart, özgün çizim arka planlar, filigran) |
| **Kur'an-ı Kerim** | En üstte **Kur'an Ayarları** (meal, okunuş, Arapça yazı, kâri, indirmeler); 114 sure, 6236 ayet, Arapça (Osmanî) metin, okunuş, 12 dilde meal, arama ("2:255" dahil), yer işareti, favori, son okunan, paylaşım, sesli dinleme (15 kâri), çevrimdışı indirme |
| **Ayet incelemesi** | Mekkî/Medenî, iniş sırası, cüz/sayfa, klasik tefsirler (Celâleyn, Kurtubî, Begavî), panelden editör açıklamaları ve tefsirler, kelime kelime anlamlar (sunucu üzerinden Quran Foundation). Bilgi yoksa boş kutu yerine **nedeni açıkça yazılır** (nüzul sebebi bilinmiyorsa uydurulmaz) |
| **Namaz vakitleri** | GPS veya şehir/ilçe araması, 16 yöntem (Diyanet dahil), Hanefi/standart ikindi, dakika düzeltmeleri, yüksek enlem, aylık takvim, çevrimdışı, yaz saati otomatik; panelden ülke/şehir kuralları |
| **Ezan ve bildirimler** | Açık lisanslı ezan kaydı ve panelden eklenen kayıtlar; her vakit için Ezan / Bildirim / Sessiz; vakit öncesi hatırlatma, Cuma, sahur, iftar. Pil iyileştirme uyarısı, **son bildirimin kaç dakika geç geldiği**, eskimiş bildirimi atlama, tekrar önleme; yeniden başlatma ve saat dilimi değişiminde yeniden planlama |
| **Kıble** | Büyük daire hesabı, manyetik sapma düzeltmesi, kalibrasyon yönergesi, **kararsız sensör ve manyetik parazit uyarıları**, hizalanınca titreşim, sensörsüz alternatif |
| **Yakındaki camiler** | OpenStreetMap haritası, genişletilmiş Overpass sorgusu (3 sunucu sırayla), **yinelenen kayıtların birleştirilmesi**, ad/adres/mesafe, liste ↔ harita, yol tarifi |
| **Dualar** | Kur'an ve Sünnet duaları (kaynak + derece), **14 konu**: sabah, akşam, yemek, yolculuk, şifa, korunma, huzur ve sabır, anne-baba, aile, bereket, uyku, namaz sonrası, peygamber duaları, günlük hayat + panel duaları |
| **Ramazan** | İmsakiye, sahur/iftar sayacı, iftara özel rivayet ve **her gün farklı, kaynağı doğrulanmış bir dua** (30 günlük döngü) |
| **Eğitim Merkezi** | **Ders kitabı** (uygulamayla gelir, çevrimdışı): 25 Peygamber, Siyer (Mekke 20 + Medine 18 konu), Dört Mezhebe Göre İlmihal (ortak konular, 4 mezhep sekmesi, karşılaştırma tabloları), Dört Büyük Halife — 118 ders, kaynak ve kesinlik notlarıyla, "ilim heyeti incelemesi bekliyor" işaretli; ayrı bölümde çevrimiçi panel içerikleri; **bilgi yarışması**: 20 soru, 4 seçenek, dengeli ve tekrarsız seçim, anında doğru/yanlış, sonuç ekranı, son 10 denemenin soru bazlı tablosu |
| **Kişisel takip** | Beş vakit ve ibadet takibi: **Son 7 Gün** (düzenleme) ve **Son 1 Ay** (tamamlanma oranı, haftalık ve ibadet bazında istatistik, grafik); kaza, hatim, hedefler |
| **Widget** | 4x2 **"Günün Ayeti / Zikir"**: yerel saat başında değişir, çevrimdışı; destekleyen cihazlarda kilit ekranında |
| **Mevlid-i Şerif (Premium)** | Metin, oynatıcı (oynat/duraklat, ilerleme, ses), arka planda oynatma; Premium kontrolü ve süreli imzalı ses bağlantısı sunucuda. İçerik ancak hak bilgileriyle yayımlanır |
| **Araçlar** | Zekât ve fitre hesaplayıcı, Esmâ-ül Hüsnâ, genel arama, tesbih (istatistik ve geçmiş), Hicri takvim |
| **Hesap ve premium** | İsteğe bağlı hesap, şifreli bulut eşitleme, dosyaya yedekleme/geri yükleme, hesabı silme; Google Play abonelikleri (sunucuda doğrulanır); temel özellikler her zaman ücretsiz |
| **Diğer** | Geri bildirim (Dilek, Öneri, Şikayet, Hata bildirimi; başarı yalnızca sunucu onayından sonra), **Uygulamaya Katkıda Bulunanlar** (kaynak, lisans, atıf), duyurular, yazı boyutu, gizlilik politikası |

**Tasarım:** Zümrüt yeşili, altın, lacivert ve krem. Tema seçenekleri: **Açık**, **Koyu** ve **Qıblio** ("Altın İşlemeli Pencere": cihazın açık/koyu tercihini izler; kemerli kartlar, altın kenarlıklar, pencere süslemeleri). Telefon ve tabletlere uyumlu; arayüz vektörel çizildiği için her çözünürlükte keskindir.

---

## 5. İçerik kaynakları ve dini doğruluk

| İçerik | Kaynak | Lisans / koşul |
|---|---|---|
| Arapça Kur'an metni | Tanzil.net Osmanî metni, AlQuran.cloud ile | CC BY 3.0 — **değiştirilmeden** gösterilir |
| Mealler, okunuş | Tanzil çeviri koleksiyonu, AlQuran.cloud ile | **Yalnızca ticari olmayan kullanım**; başka kullanım için mütercim/yayıncı izni gerekir (bkz. not) |
| Klasik tefsirler | AlQuran.cloud (ar.jalalayn, ar.qurtubi, ar.baghawi) | Kamu malı klasik eserler |
| Kelime anlamları | Quran Foundation API (sunucu üzerinden) | Quran Foundation koşulları; anahtar sunucuda |
| Kıraat sesleri | cdn.islamic.network (EveryAyah) | Kişisel/eğitim amaçlı; ticari kullanımdan önce izin kontrolü |
| Hadisler | fawazahmed0/hadith-api (jsDelivr) | The Unlicense |
| Ezan | Wikimedia Commons, okuyan Aaqib Azeez | CC BY-SA 4.0 (atıf uygulamada) |
| Cami haritası | OpenStreetMap karoları + Overpass API | ODbL; karo/Overpass kullanım politikaları |
| Şehir arama | Open-Meteo Geocoding | Ticari olmayan kullanımda ücretsiz (CC BY 4.0) |
| Yazı tipi (isteğe bağlı) | Amiri Quran (CTAN) | SIL OFL 1.1 |
| Panel içerikleri | Editörlerin girdiği, kaynağı belirtilen içerikler | Her içerikte kaynak listesi |

**Güvenceler**
- Kur'an metni kaynak koda yazılmamıştır ve yapay zekâ ile üretilmez; indirilirken 114 sure / 6236 ayet ve ayet sayıları doğrulanır. Panelden Kur'an metni değiştirilemez.
- Panelde nüzul sebebi / hadisin söyleniş sebebi "Bilinmiyor" seçiliyken metin girilemez; uygulama bilinmediğini açıkça yazar. Hadislerde derece ve dereceyi veren kaynak zorunludur; zayıf, mevzu ve tartışmalı rivayetler uyarıyla gösterilir.
- Dini içerikler kaynaksız kaydedilemez ve **editör onayı olmadan yayınlanmaz**; içe aktarılan içerikler de onay kuyruğuna düşer.
- Tefsir ile meal ayrı tutulur; mezhep görüşleri ayrı bölümde, mezhep adıyla yazılır.
- Makine çevirileri işaretlenir ve "doğrulanmadı" uyarısıyla gösterilir; içerik seçilen dilde yoksa sessizce çevrilmez, özgün diliyle uyarı gösterilir.

> ⚠️ **Ticari yayın notu:** Uygulama Premium abonelik sattığı için ticari sayılır. Mealler (ör. Diyanet meali), çeviriyazı ve kıraat sesleri için yayından önce ticari kullanım izni alın ya da kamu malı / açık lisanslı kaynaklar seçin; harita karoları ve şehir arama için ticari koşullu bir hizmet kullanın. Kaynak kaynak tablo: `docs/GELISTIRME_RAPORU.md`, bölüm 7.

---

## 6. Namaz vakitleri, Hicri takvim ve ezan

- Vakitler cihazda astronomik olarak hesaplanır; saat dilimi ve yaz saati konumun zaman dilimine göre uygulanır. Diyanet yöntemi, Diyanet'in kendi hesap modeline (Güneş konumu günde bir kez, yuvarlama ve temkin) göre uygulanır: yayımlanmış 54 satırla (324 vakit) karşılaştırmada **305 vakit birebir**, kalanlar 1 dakika ve güvenli yönde. Bu bir mutlak doğruluk iddiası değildir; her vakte dakika düzeltmesi yapılabilir, panelden şehir kuralı tanımlanabilir.
- **Hicri takvim:** Türkiye'de 1447-1449 için Diyanet'in ay başları yerleşiktir (ör. 1 Ramazan 1447 = 19 Şubat 2026, 1 Ramazan 1448 = 8 Şubat 2027). Diğer yıllar/ülkeler panelden girilir; kullanıcı ayrıca **Profil → Namaz vakti ayarları → Hicri tarih düzeltmesi** ile kaydırabilir.
- **Ezan:** *Profil → Ezan ve uyarı sesi* ekranından açık lisanslı kayıt indirilir; her vakit için Ezan / Bildirim / Sessiz seçilir. Ezan alarm ses kanalında çalar; sessiz saatlerde yalnızca sessiz bildirim gelir.
- Bildirimler geç geliyorsa Qıblio'yu **pil optimizasyonu dışında** bırakın ve Android 12+ cihazlarda **"Alarm ve hatırlatıcılar"** iznini açın. *Profil → Bildirimler* ekranı son bildirimin zamanında mı geldiğini gösterir. Android'in pil yönetimi nedeniyle gecikmesiz bildirim garanti edilemez.

## 7. Gizlilik ve güvenlik (özet)

- Analiz, izleme veya çökme raporlama SDK'sı **yoktur**; uygulama log yazmaz.
- Konum yalnızca kullanıcı istediğinde, amacı açıklandıktan sonra istenir, cihazda tutulur ve **Qıblio sunucusuna gönderilmez**. Kullanıcının başlattığı işlemlerde: şehir adını bulmak için koordinat Android'in coğrafi kodlama hizmetine, cami araması için arama merkezi OpenStreetMap Overpass'a gider; harita karoları görüntülenen bölge için istenir.
- Sunucu IP adresi saklamaz (erişim logunda IP ve sorgu dizesi yoktur; hız sınırı için anahtarlı özet en fazla 2 gün tutulur); işlem görmüş geri bildirimler 30 gün sonra silinir.
- Veri akışının tam envanteri: `docs/GIZLILIK_VERI_AKISI.md`. KVKK/GDPR uyumu hukuki incelemeden sonra ilan edilmelidir.
- İbadet kayıtları cihazdadır; hesap açılıp eşitlenirse sunucuda **şifreli** saklanır ve panelde gösterilmez. Anonim istatistik varsayılan olarak kapalıdır.
- Sunucu: scrypt şifreler, TOTP 2FA, sunucu taraflı oturumlar, CSRF, CSP, hız sınırları, parametreli SQL, içerik imzası denetlenen yüklemeler, rol tabanlı yetki ve silinemeyen işlem kaydı.
- Ayrıntı: `docs/GUVENLIK_KILAVUZU.txt`.

## 8. Çoklu dil sistemi

- Arayüz metinleri `tools/i18n/<dil>.py` (sürüm 1), `tools/i18n/v2/<dil>.py` (sürüm 2) ve `tools/i18n/v3/<dil>.py` (sürüm 2.1) dosyalarındadır; `app/src/main/res/values-*/strings.xml` dosyaları **otomatik üretilir**: `python3 tools/i18n/gen.py`.
- Üreteç her dilde eksik/fazla anahtar, boş metin ve uyumsuz biçim parametresini denetler; hata varsa hiçbir dosya yazılmaz. `StringResourcesTest` aynı denetimi her derlemede yapar.
- Panel içerikleri çeviri gruplarıyla çok dillidir; *Diller → Çeviri durumu* eksik çevirileri gösterir.
- **Yeni arayüz dili:** `tools/i18n/en.py`, `tools/i18n/v2/en.py` ve `tools/i18n/v3/en.py` dosyalarını `xx.py` olarak kopyalayıp çevirin, `gen.py` içindeki `LANGS` listesine, `AppLanguage.kt` ve `res/xml/locales_config.xml` dosyalarına ekleyin, `gen.py` **OK** diyene kadar düzeltin.

## 9. Testler

| Test | Kapsam |
|---|---|
| `server/tests/` (81 test, pytest) | Panel girişi, 2FA, CSRF, roller, içerik iş akışı, dini içerik kuralları, XSS, API, eşitleme, satın alma doğrulama, yedekleme, yüklemeler, komutlar, panelin 51 sayfasının açılması; Mevlid Premium erişimi ve imzalı bağlantı, özlü söz lisansı, yarışma kuralları; **jeton sızıntısı ve saklama süreleri** |
| `PrayerTimeCalculatorTest`, `PrayerReferenceTest` | Yöntemler, düzeltmeler, yüksek enlem; **54 Diyanet satırı**, bağımsız astronomik referans (84 vakit), yaz saati |
| `QiblaAndHijriTest`, `QiblaReferenceTest` | Kıble açısı/mesafesi (12 şehir), pusula kararlılığı ve manyetik parazit, Ümmü'l-Kurâ tarihleri, özel günler |
| `MosqueMergeTest` | Yinelenen cami kayıtlarının birleştirilmesi, hariç tutulan yapı türleri |
| `LearningContentTest` | Soru havuzu (dil başına 1000+ üretilmiş soru), dengeli 20 soruluk seçim, tekrar önleme, Ramazan dua döngüsü, 12 dua konusu, özlü söz döngüsü |
| `TrackerStatsTest`, `WidgetScheduleTest` | Son 1 Ay istatistikleri; widget'ın yerel saat başı hesabı |
| `SecretsExposureTest` | Katkıda Bulunanlar, 12 dilin metinleri ve uygulama kaynaklarında gizli bilgi olmaması |
| `PlatformLogicTest`, `RamadanAndDaysTest`, `ContentCatalogTest`, `StringResourcesTest`, `PlatformDataTest` | Diyanet takvimi, namaz kuralları, zekât, yedek birleştirme, sahur/iftar sayacı, katalog bütünlüğü, 12 dilin tutarlılığı |
| `AppLaunchTest` (cihaz) | Uygulamanın çökmeden açılması |

Çalıştırma: `./gradlew testDebugUnitTest` · `cd server && python -m pytest -q`. Sonuçlar: `docs/TEST_SONUCLARI.txt`.

## 10. Proje yapısı

```
QiblioAndroid/
├── app/src/main/java/com/qiblio/app/
│   ├── domain/        Namaz vakti, kıble, Hicri, Ramazan sayacı, zekât, yarışma (learning), widget saati, modeller
│   ├── data/          Room, DataStore, Retrofit, depolar, doğrulanmış kataloglar
│   │   └── platform/  Sunucu API'si, ikinci veritabanı, şifreli jeton, faturalandırma, cami/tefsir/ezan servisleri
│   │   └── learning/  Çevrimdışı eğitim veritabanı (qiblio_learning.db) ve yarışma deposu
│   ├── audio/         Media3 oynatıcı
│   ├── notifications/ Alarm zamanlayıcı, ezan hizmeti, bildirim kanalları
│   ├── widget/        Günün Ayeti / Zikir widget'ı
│   └── ui/            Compose ekranları (home, quran, qibla, duas, prayer, tesbih, esma, calendar,
│                      tracker, profile, settings, platform/…), tema, navigasyon
├── app/src/main/assets/learning/       Kurulumla gelen dersler ve yarışma soruları (sürümlü)
├── app/src/test, app/src/androidTest   Birim ve cihaz testleri
├── server/            Flask paneli + API (qiblio_server/), testler, Dockerfile, docker-compose.yml, .env.example
├── docs/              Türkçe kılavuzlar ve raporlar
├── tools/i18n/        Çeviri kaynakları + doğrulayan üreteç
├── store/             Google Play ikonu
└── .github/workflows/ APK derleme + sunucu testleri
```

**Sürümler:** AGP 8.7.3 · Kotlin 2.0.21 · Compose BOM 2024.12.01 · Hilt 2.52 · Room 2.6.1 · Media3 1.5 · Play Billing 8.0.0 · osmdroid 6.1.20 · Flask 3.1 · Python 3.12+

## 11. Sık karşılaşılan sorunlar

| Sorun | Çözüm |
|---|---|
| Gradle senkronizasyonu başarısız | İnternet bağlantısını kontrol edin; *File → Sync Project with Gradle Files*; Gradle JDK 17/21 |
| "SDK location not found" | Android Studio'yu bir kez *SDK Manager* ile açın; `local.properties` oluşur |
| İlk açılışta Kur'an yüklenmiyor | Bir kerelik internet gerekir (~7 MB); ana sayfada **Tekrar dene** |
| Bildirim/ezan gelmiyor | Bildirim ve "Alarm ve hatırlatıcılar" izinleri, pil optimizasyonu, ezan dosyasının indirilmiş olması |
| Kıble oynak | Metal ve mıknatıslardan uzaklaşın, 8 çizerek kalibre edin |
| Panel içerikleri uygulamada yok | `qiblio.serverUrl` ile derlendi mi? İçerik "Yayında" mı? (SSS: `docs/SIK_SORULAN_SORULAR.txt`) |

## 12. Lisans notları

- Uygulama ve sunucu kodu size aittir.
- Kur'an metni, mealler, tefsirler, kıraat kayıtları, hadis verisi, ezan kaydı, harita verileri, Open-Meteo ve yazı tipi kendi lisanslarına tabidir (bölüm 5). Bu bilgiler uygulamada **Profil → Uygulamaya Katkıda Bulunanlar** ekranında lisans, atıf ve resmî site bilgileriyle gösterilir.
- **Ticari yayından önce** meal, çeviriyazı, kıraat sesi, Open-Meteo ve harita karo kullanım koşullarını kontrol edin (`docs/GELISTIRME_RAPORU.md`, bölüm 7 ve 11).
