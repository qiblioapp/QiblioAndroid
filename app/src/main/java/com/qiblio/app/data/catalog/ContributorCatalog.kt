package com.qiblio.app.data.catalog

/**
 * "Uygulamaya Katkıda Bulunanlar": the data, content, map, library, image and audio providers the
 * app really uses, with their licence and the attribution they ask for. Only public information is
 * listed here: no API keys, tokens, private endpoints or server details.
 */
enum class ContributorGroup { DATA, CONTENT, TAFSIR_TRANSLATION, MAP, LIBRARY, IMAGE_AUDIO }

data class Contributor(
    val group: ContributorGroup,
    val name: String,
    /** What the provider supplies: Turkish and English. */
    val serviceTr: String,
    val serviceEn: String,
    val license: String,
    val attribution: String,
    /** Public website of the provider; null for Qıblio's own content. */
    val website: String?,
)

object ContributorCatalog {
    private fun c(group: ContributorGroup, name: String, tr: String, en: String, license: String, attribution: String, website: String?) =
        Contributor(group, name, tr, en, license, attribution, website)

    val all: List<Contributor> = listOf(
        // ---- data
        c(ContributorGroup.DATA, "Tanzil Projesi", "Kur'an-ı Kerim Arapça metni ve sure/ayet/cüz verileri", "Arabic text of the Quran and surah/verse/juz data",
            "CC BY 3.0 (metin değiştirilmeden, kaynak gösterilerek)", "Kur'an metni: Tanzil Projesi, tanzil.net", "https://tanzil.net"),
        c(ContributorGroup.DATA, "AlQuran.cloud (Islamic Network)", "Kur'an metni, mealler, çeviriyazı ve klasik tefsirlerin indirildiği açık API", "Open API used to download Quran text, translations, transliteration and classical tafsir",
            "Ücretsiz API; içeriklerin lisansı her baskıya göre değişir", "Veri: AlQuran.cloud", "https://alquran.cloud"),
        c(ContributorGroup.DATA, "Hadith API (fawazahmed0)", "Günün hadisi ve hadis metinleri", "Hadith of the day and hadith texts",
            "The Unlicense (derleme); metinlerin kaynak eserleri ayrıca belirtilir", "Hadis verisi: fawazahmed0/hadith-api", "https://github.com/fawazahmed0/hadith-api"),
        c(ContributorGroup.DATA, "Open-Meteo Geocoding", "Şehir arama (koordinat ve saat dilimi)", "City search (coordinates and time zone)",
            "Veriler CC BY 4.0; ücretsiz kullanım ticari olmayan amaçlarla sınırlıdır", "Şehir verisi: Open-Meteo.com, GeoNames", "https://open-meteo.com"),
        c(ContributorGroup.DATA, "GeoNames", "Şehir adları ve koordinatları (Open-Meteo aracılığıyla)", "City names and coordinates (through Open-Meteo)",
            "CC BY 4.0", "GeoNames.org", "https://www.geonames.org"),
        c(ContributorGroup.DATA, "Diyanet İşleri Başkanlığı", "Türkiye için hicri ay başları ve dinî günler takvimi (resmî duyurular)", "Official Hijri month starts and religious days for Türkiye",
            "Kamuya açık resmî duyurular (olgusal bilgi)", "Kaynak: Diyanet İşleri Başkanlığı", "https://www.diyanet.gov.tr"),
        c(ContributorGroup.DATA, "PrayTimes.org (Hamid Zarrabi-Zadeh)", "Namaz vakti hesaplama yöntemi", "Prayer time calculation method",
            "Yöntem açık olarak yayımlanmıştır; orijinal kod GNU LGPL v3", "Yöntem: PrayTimes.org", "http://praytimes.org"),
        c(ContributorGroup.DATA, "Quran Foundation (Quran.com)", "Kelime kelime anlamlar (sunucu yöneticisi erişim tanımladığında)", "Word-by-word meanings (when the server operator has API access)",
            "Quran Foundation API kullanım koşulları", "Kelime anlamları: Quran Foundation", "https://quran.foundation"),
        // ---- content
        c(ContributorGroup.CONTENT, "Qıblio içerik ekibi", "Eğitim dersleri, bilgi yarışması soruları, dua kategorileri ve açıklamaları", "Lessons, quiz questions, supplication topics and notes",
            "Qıblio; kaynaklar her içerikte belirtilir", "Qıblio", null),
        c(ContributorGroup.CONTENT, "Diyanet İşleri Başkanlığı – İlmihal", "Eğitim derslerinde başvurulan kaynak (alıntı yapılmadan)", "Reference used for lessons (not quoted)",
            "Telifli eser; yalnızca kaynak olarak gösterilir", "Diyanet İşleri Başkanlığı Yayınları", "https://yayin.diyanet.gov.tr"),
        // ---- tafsir & translations
        c(ContributorGroup.TAFSIR_TRANSLATION, "Kur'an mealleri", "Diyanet İşleri, Diyanet Vakfı, Elmalılı Hamdi Yazır, Süleyman Ateş, A. Gölpınarlı, Suat Yıldırım ve diğer dillerdeki çevirmenler", "Diyanet, Diyanet Vakfı, Elmalılı Hamdi Yazır, Süleyman Ateş, A. Gölpınarlı, Suat Yıldırım and translators in other languages",
            "Haklar çevirmenlere ve yayıncılara aittir; Tanzil dağıtımı ticari olmayan kullanım içindir", "Meal adı her ayetin altında gösterilir", "https://tanzil.net/trans"),
        c(ContributorGroup.TAFSIR_TRANSLATION, "Klasik tefsirler", "Celâleyn, Kurtubî ve Begavî tefsirlerinin Arapça metni", "Arabic text of the tafsirs of al-Jalalayn, al-Qurtubi and al-Baghawi",
            "Kamu malı (müellifler 11.–16. yüzyılda vefat etti)", "Metin: AlQuran.cloud", "https://alquran.cloud"),
        c(ContributorGroup.TAFSIR_TRANSLATION, "Çeviriyazı (Muhammet Abay)", "Türkçe okunuş (çeviriyazı)", "Turkish transliteration",
            "Haklar sahibine aittir; Tanzil/AlQuran.cloud üzerinden dağıtılır", "Çeviriyazı: Muhammet Abay", "https://alquran.cloud"),
        // ---- maps
        c(ContributorGroup.MAP, "OpenStreetMap katkıda bulunanları", "Cami konumları ve harita verisi", "Mosque locations and map data",
            "ODbL 1.0", "© OpenStreetMap katkıda bulunanları", "https://www.openstreetmap.org/copyright"),
        c(ContributorGroup.MAP, "Overpass API (overpass-api.de, Kumi Systems, private.coffee)", "Yakındaki camilerin sorgulanması", "Querying nearby mosques",
            "Ücretsiz kamu hizmeti (adil kullanım kurallarıyla)", "Overpass API", "https://wiki.openstreetmap.org/wiki/Overpass_API"),
        c(ContributorGroup.MAP, "OpenStreetMap karo sunucusu", "Cami haritasındaki harita görüntüleri", "Map tiles on the mosque map",
            "OSMF karo kullanım politikası", "© OpenStreetMap katkıda bulunanları", "https://operations.osmfoundation.org/policies/tiles/"),
        // ---- libraries
        c(ContributorGroup.LIBRARY, "Kotlin, Jetpack Compose, AndroidX (Room, Navigation, DataStore, Media3)", "Uygulama altyapısı", "App framework",
            "Apache License 2.0", "The Android Open Source Project, JetBrains", "https://developer.android.com/jetpack"),
        c(ContributorGroup.LIBRARY, "Material Components ve Material Icons", "Arayüz bileşenleri ve simgeler", "UI components and icons",
            "Apache License 2.0", "Google", "https://m3.material.io"),
        c(ContributorGroup.LIBRARY, "Dagger Hilt", "Bağımlılık yönetimi", "Dependency injection",
            "Apache License 2.0", "Google", "https://dagger.dev/hilt"),
        c(ContributorGroup.LIBRARY, "Retrofit, OkHttp", "Ağ istekleri", "Networking",
            "Apache License 2.0", "Square, Inc.", "https://square.github.io/okhttp"),
        c(ContributorGroup.LIBRARY, "kotlinx.serialization, kotlinx.coroutines", "Veri dönüştürme ve eşzamanlılık", "Serialization and concurrency",
            "Apache License 2.0", "JetBrains", "https://github.com/Kotlin"),
        c(ContributorGroup.LIBRARY, "osmdroid", "Harita görüntüleme", "Map view",
            "Apache License 2.0", "osmdroid contributors", "https://github.com/osmdroid/osmdroid"),
        c(ContributorGroup.LIBRARY, "Google Play Billing Library", "Premium abonelik satın alma", "Premium subscription purchases",
            "Android Software Development Kit License", "Google", "https://developer.android.com/google/play/billing"),
        c(ContributorGroup.LIBRARY, "Sunucu: Flask, Werkzeug, Jinja2, itsdangerous", "Yönetim paneli ve API sunucusu", "Admin panel and API server",
            "BSD 3-Clause", "Pallets Projects", "https://palletsprojects.com"),
        c(ContributorGroup.LIBRARY, "Sunucu: pydantic, PyJWT, gunicorn, requests, cryptography", "Doğrulama, imza, şifreleme, HTTP", "Validation, signing, encryption, HTTP",
            "MIT / Apache 2.0 / BSD", "İlgili projelerin geliştiricileri", "https://pypi.org"),
        c(ContributorGroup.LIBRARY, "Sunucu: SQLite, Caddy", "Veritabanı ve HTTPS sunucusu", "Database and HTTPS server",
            "Kamu malı (SQLite), Apache 2.0 (Caddy)", "SQLite, Caddy", "https://caddyserver.com"),
        // ---- images & audio
        c(ContributorGroup.IMAGE_AUDIO, "Amiri Quran yazı tipi", "Kur'an metni için isteğe bağlı Arapça yazı tipi", "Optional Arabic font for the Quran text",
            "SIL Open Font License 1.1", "Khaled Hosny", "https://www.amirifont.org"),
        c(ContributorGroup.IMAGE_AUDIO, "Tilavet kayıtları (Islamic Network CDN)", "Ayet ayet Kur'an tilavetleri", "Verse-by-verse recitations",
            "Haklar kârilere / kayıt sahiplerine aittir; ücretsiz dağıtım", "Ses: cdn.islamic.network", "https://alquran.cloud/cdn"),
        c(ContributorGroup.IMAGE_AUDIO, "Ezan kaydı: Aaqib Azeez", "Uygulamanın indirilebilir yerleşik ezan sesi", "The app's downloadable built-in call to prayer",
            "CC BY-SA 4.0", "Aaqib Azeez — Wikimedia Commons (Atcovi)", "https://commons.wikimedia.org/wiki/File:The_Adhan_-_Muslim_Call_to_Prayer_-_Aaqib_Azeez.mp3"),
        c(ContributorGroup.IMAGE_AUDIO, "Ezan ve Mevlid kayıtları", "Panelden eklenen ses kayıtları", "Recordings added from the panel",
            "Her kaydın lisansı ve atfı kendi ekranında gösterilir", "Hak sahipleri", null),
        c(ContributorGroup.IMAGE_AUDIO, "Özlü söz arka planları", "Dağ, kuş, doğa, gece göğü ve deniz çizimleri", "Mountain, bird, meadow, night-sky and sea drawings",
            "Qıblio için çizilmiş özgün vektör görseller; panel fotoğraflarının lisansı kartta yazılır", "Qıblio", null),
    )
}
