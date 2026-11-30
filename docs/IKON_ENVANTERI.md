# Qıblio — İkon Envanteri ve 3D İkon Seti Önerisi (§17)

**Durum: Üretildi ve uygulamaya bağlandı.** Kullanıcı 30 Kasım 2026'da envanterdeki bütün kararları tek seferde onayladı ve ikonların tek tek onay beklenmeden üretilmesini istedi. Bu karar, sonuçlar ve dosyalar bölüm 6 ve 7'de.

Envanter, kaynak koddan otomatik çıkarıldı (2.2 geliştirme dalı): uygulamada **91 farklı Material ikon referansı** var. Bunlar **34 özelliği veya kavramı** temsil ediyor; bazı kavramlar bugün aynı Material ikonunu paylaşıyor. 3D set bu 34 kavram için önerilir. Geri kalan ikonlar arayüz kontrolüdür (geri, kapat, oynat, sil gibi). Bu kontrol ikonlarının erişilebilirlik ve tanıdıklık açısından Material olarak kalması önerilir.

## 1. Ortak tasarım dili (34 özellik ikonu için)

| Özellik | Öneri |
|---|---|
| Stil | Yumuşak 3D, hafif kabartma (bevel), mat yüzey ve hafif cam/emaye parlaklığı. Abartılı parlama ve neon yok. |
| Renk | §27 paleti: sıcak altın `#C9A227` ve `#D8B655`, petrol `#0F5257`, lacivert `#0E1A2B`, bakır `#B87333`, krem `#FAF6EC`. |
| Motif | Sekiz köşeli yıldız, Osmanlı kemeri, çini deseni ayrıntısı. Logo (`ic_qiblio_mark`) ile aynı geometri. |
| Işık | Tüm sette sol üstten gelen tek ışık, aynı gölge açısı ve aynı perspektif (hafif 3/4 açı). |
| İçerik kuralı | İnsan yüzü veya figürü, hayvan figürü, yazı ve harf yok. Kutsal metin görsel öğe olarak kullanılmaz. |
| Teknik | 1024×1024 ana dosya, şeffaf arka plan. Uygulamaya 192/144/96/72/48 px WebP olarak girer. Kenar boşluğu %10. Küçük boyutta okunabilirlik testi yapılır. |
| Koyu tema | Koyu yüzeyde kontrast kontrolü yapılır; gerekirse ince açık kontur eklenir. |
| Erişilebilirlik | Mevcut `contentDescription` metinleri korunur. Dokunma alanı 48 dp kalır; görsel boyut değişse de bu alan küçülmez. |

## 2. Özellik ikonları (3D set önerisi)

Öncelik: **Y** yüksek (ana sekmeler ve ana ekran), **O** orta (özellik merkezi), **D** düşük (ayarlar).

| # | Mevcut ikon | Nerede kullanılıyor | Anlamı | Öncelik | Önerilen 3D tasarım |
|---|---|---|---|---|---|
| 1 | Home | Alt gezinme | Ana sayfa | Y | Kubbeli küçük Osmanlı kapısı; altın kemer, petrol kapı |
| 2 | MenuBook | Alt gezinme, ana ekran, Kur'an | Kur'an-ı Kerim | Y | Rahle üzerinde kapalı, altın şemseli cilt (yazı yok) |
| 3 | Explore | Alt gezinme, ana ekran | Kıble | Y | Pirinç pusula; ibrenin ucunda küçük Kâbe silüeti (stilize küp) |
| 4 | VolunteerActivism | Alt gezinme, dua kategorileri | Dualar | Y | Dua için açılmış iki el yerine el içermeyen sembol: tespih tanesiyle çevrili hilal |
| 5 | School | Alt gezinme, Eğitim Merkezi | Eğitim | Y | Açık kitap ve üzerinde sekiz köşeli yıldız; yanında kalem (divit) |
| 6 | Person | Alt gezinme | Profil | Y | Yuvarlak madalyon içinde soyut yıldız (kişi silueti yok) |
| 7 | Fingerprint | Ana ekran, profil | Tesbih/zikirmatik | Y | 33 taneli kehribar tespih, altın imame |
| 8 | Schedule | Ana ekran, ayarlar, vakitler | Namaz vakitleri | Y | Osmanlı cep saati; kadranda hilal |
| 9 | AutoAwesome | Ana ekran, profil | Esmâ-ül Hüsnâ | Y | 99 noktadan oluşan altın halka (yazı yok) |
| 10 | CalendarMonth | Ana ekran, profil | Hicri takvim | Y | Takvim yaprağı; üst köşede hilal |
| 11 | NightsStay | Ana ekran, Ramazan | Ramazan | Y | Hilal ve fener (kandil) |
| 12 | TaskAlt | Ana ekran, takip | Namaz/ibadet takibi | Y | Seccade üzerinde altın onay işareti |
| 13–18 | NightsStay / WbSunny / Schedule / Star | Ana ekran vakit satırı | Altı vakit (İmsak, Güneş, Öğle, İkindi, Akşam, Yatsı) | Y | Altı ayrı küçük sahne: şafak, doğan güneş, tepe güneşi, alçalan güneş, gün batımı, hilal ve yıldız. **Not:** Bugün İmsak ve Akşam aynı ikonu, Güneş ve Öğle de aynı ikonu kullanıyor; ayırt edici ikonlar gerekli |
| 19 | Place | Profil, camiler | Yakındaki camiler | O | Kubbe ve minareli küçük cami pini |
| 20 | Celebration | Mübarek günler | Mübarek gün ve geceler | O | Yanan kandil, etrafında yıldızlar |
| 21 | Favorite | Profil, favoriler | Favoriler | O | Altın kalp yerine sekiz köşeli altın yıldız rozeti |
| 22 | EventRepeat | Profil | Kaza takibi | O | Ters dönen kum saati ve seccade köşesi |
| 23 | AutoStories | Profil | Hatim | O | Halka şeklinde dizilmiş 30 cüz cildi |
| 24 | Flag | Profil | Hedefler | O | Tepe üzerinde altın sancak (yazısız) |
| 25 | BarChart | Profil | İbadet istatistikleri | O | Çini sütunlardan grafik |
| 26 | Quiz | Profil, Eğitim | Bilgi yarışması | O | Soru işareti yerine üç seçenekli altın madalyon |
| 27 | Calculate | Profil | Zekât hesaplayıcı | O | Kese ve üzerinde %2,5 dilimli altın sikke (rakam yok, dilim gösterimi) |
| 28 | Campaign | Profil | Duyurular | O | Minare şerefesi ve ses dalgaları |
| 29 | Star | Profil | Premium | O | Taç yerine sekiz köşeli altın yıldız madalya |
| 30 | MusicNote / Headphones | Mevlid | Mevlid-i Şerif | O | Ney ve kitap (enstrüman sembolü; figür yok) |
| 31 | RecordVoiceOver | Profil | Ezan sesleri | O | Minare ve ses halkaları |
| 32 | Language / Translate | Ayarlar | Dil | D | Küre ve hilal |
| 33 | Notifications | Ayarlar | Bildirimler | D | Osmanlı kandil çanı |
| 34 | AccountBalance | Eğitim (Dört Halife) | İslam tarihi | D | Revaklı kemer dizisi |

## 3. Kontrol ikonları (Material olarak kalması önerilir)

Gezinme ve kontrol: ArrowBack, ArrowForward, KeyboardArrowLeft/Right, Close, Check, CheckCircle, Cancel, Add, Delete, DeleteOutline, Refresh, RestartAlt, Sync, Search, Tune, Settings, Info, Warning, Lock, PrivacyTip, VerifiedUser.

Medya: PlayArrow, Pause, Stop, SkipNext, SkipPrevious, VolumeUp, VolumeOff, Vibration, Alarm, NotificationsOff, Speed.

İçerik işlemleri: Share, ContentCopy, Download, DownloadDone, CloudDownload, CloudOff, Bookmark, BookmarkBorder, FavoriteBorder, FormatQuote, FormatSize, TextFields, History, HourglassEmpty, Timeline, TaskAlt (liste içinde), RadioButtonUnchecked.

Konum ve harita: LocationOn, MyLocation, GpsFixed, LocationCity, Public, Directions, ExploreOff.

Diğer: AccountCircle, Groups, Feedback, DarkMode, WbSunny, Translate (metin içi).

Gerekçe: Bu ikonlar ekranlarda küçük boyutta, sık ve hızlı tanınması gereken eylemleri gösterir. 3D çizim bu boyutta okunabilirliği düşürür ve Android'in bilinen kontrol dilinden uzaklaşır.

## 4. Üretim sırası

Onay sonrası 34 ikonun hepsi tek seferde üretildi. Envanterde önerilen sıra (Kur'an, Kıble, vakitler, tesbih…) dosya numaralarında değil, bölüm 2'deki numaralarda korunmuştur.

## 5. Kararlar (onaylandı, 30 Kasım 2026)

- **Kapsam:** 34 ikonun hepsi üretildi.
- **Alt gezinme:** Öneri doğrultusunda alt gezinme çubuğu düz Material ikonlarla kaldı. Bu yüzden "Ana sayfa" ve "Profil" ikonları üretildi ama uygulamada şimdilik kullanılmıyor. 3D set ana ekranda, özellik merkezinde, eğitimde ve ilgili kartlarda kullanılıyor.
- **Üretim yöntemi:** 3D modelleme programı yerine projeye eklenen küçük bir 3D işleyici kullanıldı (`tools/icons/sdf3d.py`). Bu, gerçek 3D geometriyi ışın izleme yöntemiyle işler: sol üstten yumuşak stüdyo ışığı, yumuşak gölgeler, cilalı metal ve lake malzemeler. Bütün geometri özgündür; hazır model, doku veya fotoğraf kullanılmadı.

## 6. Üretim sonucu

**Ortak standart:**

- 1024×1024 ana dosya, iki sürüm: saf beyaz zeminli (§17) ve şeffaf (uygulama için).
- Nesne kadrajın %79–80'ini kaplıyor; hafif 3/4 kamera açısı.
- Işık ve malzeme bütün sette aynı. Çok hafif zemin gölgesi var; gölge çerçeveye varmadan sönüyor, kenarlar saf beyaz kalıyor.
- Renk paleti: cilalı ahşap, bakır, pirinç, kiremit, yanık turuncu, krem, yumuşak altın.
- Yazı, harf, çerçeve, insan, yüz veya el yok.

**Tasarımda envanterden farklı olanlar:**

- **28 Duyurular:** "Minare ve ses dalgaları" 31 Ezan sesleri ile aynı olacağı için ferman (rulo) ve mühür olarak çizildi.
- **9 Esmâ-ül Hüsnâ:** 99 boncuk, 33'erli üç halka olarak dizildi (tek halkada boncuklar küçük boyutta seçilemiyordu); ortada sekiz köşeli yıldız var.
- **12 İbadet takibi:** Seccade dik duruyor; düz yatan seccade 3/4 açıda ince bir şerit gibi görünüyordu.
- **13–18 Vakitler:** Altısı aynı kiremit renkli ufuk tepesini paylaşıyor:
  - İmsak: hilal, yıldız ve ufukta şafak ışığı
  - Güneş: yarısı doğmuş güneş
  - Öğle: tepe güneşi
  - İkindi: bulutla alçalan güneş
  - Akşam: batan güneş ve iki yıldız
  - Yatsı: hilal ve üç yıldız
- **22 Kaza takibi:** Seccade köşesi yerine kum saatinin çevresinde dönüş oku kullanıldı.

## 7. Dosyalar ve kullanım yerleri

- **Ana dosyalar:** `NN_ic3d_<ad>.png` (beyaz zemin) ve `NN_ic3d_<ad>_transparent.png`. Teslimdeki görsel paketinde yer alıyor.
- **Uygulama:** `res/drawable-{mdpi…xxxhdpi}/ic3d_<ad>.webp`, 48/72/96/144/192 px (48 dp taban).
- **Yeniden üretmek için:**
  - `python3 tools/icons/icon_set.py all <klasör> 1024 2`
  - `python3 tools/icons/export_android.py <klasör> app/src/main/res`

| Yer | İkonlar |
|---|---|
| Ana sayfa, hızlı erişim | Kıble, Tesbih, Kur'an, Namaz vakitleri, Esmâ, Hicrî takvim, Ramazan, İbadet takibi |
| Ana sayfa, bugünkü vakitler satırı ve Vakitler ekranı | Altı vakit ikonu |
| Ana sayfa kartları | Mübarek gün ve geceler (bölüm başlığı), Mevlid-i Şerif |
| Özellik merkezi (Profil) | İbadet takibi, Favoriler, Tesbih, Esmâ, Hicrî takvim, Ramazan, Kaza, Hatim, Hedefler, İstatistikler, Camiler, Dualar, Bilgi yarışması, Zekât, Duyurular, Premium, Ezan sesleri, Dil, Namaz vakti ayarları, Bildirimler |
| Eğitim Merkezi | Ders Kitabı başlığı (Eğitim). Modüller: Peygamberler (Eğitim), Siyer (Hicrî takvim), İlmihal (İbadet takibi), Dört Halife (İslam tarihi). Ayrıca Bilgi yarışması ve Zekât kartları |
| Kurulum (izinler) | Bildirimler |
| Kullanılmıyor | Ana sayfa, Profil (alt gezinme düz kaldı) |
