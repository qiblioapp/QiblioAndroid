"""Dört mezhebe göre ilmihal (§10, §12). Her mezhebin hükmü kendi kaynaklarına göre ayrı derste verilir;
ortak konular bir kez yazılır ve her sekmede gösterilir; karşılaştırmalar ayrı tablolardadır.
Eski "Abdest ve Namaz Rehberi", "Kavramlar" ve "Ahlak" dersleri buraya taşınmıştır (tekrar edilmeden)."""
import json, os

HERE = os.path.dirname(os.path.abspath(__file__))
OLD = {l["id"]: l for l in json.load(open(os.path.join(HERE, "legacy_lessons_v1.json"), encoding="utf-8"))["lessons"]}

DIYANET = {"title": "Diyanet İşleri Başkanlığı, İlmihal I: İman ve İbadetler", "note": ""}
SRC = {
    "hanafi": [{"title": "Merğînânî, el-Hidâye", "note": "Hanefî"}, {"title": "Mevsılî, el-İhtiyâr li-ta'lîli'l-Muhtâr", "note": "Hanefî"},
               {"title": "İbn Âbidîn, Reddü'l-muhtâr", "note": "Hanefî"}, DIYANET],
    "shafii": [{"title": "Nevevî, Minhâcü't-tâlibîn", "note": "Şâfiî"}, {"title": "Hatîb eş-Şirbînî, Muğni'l-muhtâc", "note": "Şâfiî"},
               {"title": "Ebû Şücâ', el-Gāye ve't-takrîb", "note": "Şâfiî"}],
    "maliki": [{"title": "Halîl b. İshâk, el-Muhtasar", "note": "Mâlikî"}, {"title": "Dirdîr, eş-Şerhu's-sağîr", "note": "Mâlikî"},
               {"title": "İbn Âşir, el-Mürşidü'l-muîn", "note": "Mâlikî"}],
    "hanbali": [{"title": "İbn Kudâme, el-Muğnî ve Umdetü'l-fıkh", "note": "Hanbelî"}, {"title": "Buhûtî, er-Ravzu'l-murbi'", "note": "Hanbelî"},
                {"title": "Hacâvî, Zâdü'l-müstakni'", "note": "Hanbelî"}],
}
COMPARE_SRC = [{"title": "Abdurrahman el-Cezîrî, el-Fıkh ale'l-mezâhibi'l-erbaa", "note": "karşılaştırmalı"},
               {"title": "Vehbe ez-Zuhaylî, el-Fıkhu'l-İslâmî ve edilletüh", "note": "karşılaştırmalı"},
               {"title": "İbn Rüşd, Bidâyetü'l-müctehid", "note": "karşılaştırmalı"}, DIYANET]
ORDER = {k: i + 1 for i, k in enumerate(["iman", "islam", "abdest", "abdest_farz", "abdest_bozan", "gusul", "gusul_farz", "teyemmum",
                                         "namaz", "rekat", "namaz_farz", "namaz_vacip", "namaz_bozan", "cemaat", "cuma", "bayram",
                                         "oruc", "oruc_bozan", "zekat", "zekat_hesap", "hac", "umre", "kurban"])}
TITLES = {"abdest": "Abdest", "abdest_farz": "Abdestin Farzları ve Sünnetleri", "abdest_bozan": "Abdesti Bozan Durumlar", "gusul": "Gusül",
          "gusul_farz": "Guslün Farzları ve Sünnetleri", "teyemmum": "Teyemmüm", "namaz": "Beş Vakit Namaz", "rekat": "Namazların Rekât Sayıları",
          "namaz_farz": "Namazın Farzları", "namaz_vacip": "Namazın Vacipleri ve Sünnetleri", "namaz_bozan": "Namazı Bozan Durumlar",
          "cemaat": "Cemaatle Namaz", "cuma": "Cuma Namazı", "bayram": "Bayram Namazları", "oruc": "Ramazan Orucu",
          "oruc_bozan": "Orucu Bozan ve Bozmayan Durumlar", "zekat": "Zekât", "zekat_hesap": "Zekâtın Şartları ve Hesaplanması", "hac": "Hac",
          "umre": "Umre", "kurban": "Kurban İbadeti ve Şartları"}
LABEL = {"hanafi": "Hanefî", "shafii": "Şâfiî", "maliki": "Mâlikî", "hanbali": "Hanbelî"}

L = []

def add(madhhab, topic, summary, body, note="", refs=(), extra=()):
    L.append({"id": f"ilm_{madhhab}_{topic}", "category": f"ilmihal_{madhhab}", "order": ORDER[topic],
              "title": f"{TITLES[topic]} ({LABEL[madhhab]})", "summary": summary, "body": body.strip(), "madhhab": note,
              "sources": list(extra) + SRC[madhhab], "quran_refs": list(refs)})

def common(key, order, title, old_id):
    o = OLD[old_id]
    L.append({"id": f"ilm_common_{key}", "category": "ilmihal_common", "order": order, "title": title, "summary": o["summary"],
              "body": o["body"], "madhhab": o["madhhab"], "sources": o["sources"], "quran_refs": o["quran_refs"]})

def section(old_id, heading):
    """Text of one '## heading' section of a v1 lesson (moved, not duplicated)."""
    body = OLD[old_id]["body"]
    parts = body.split("\n## ")
    for p in parts[1:]:
        if p.startswith(heading):
            return "## " + p.strip()
    raise KeyError(f"{old_id}: {heading}")

def intro(old_id):
    return OLD[old_id]["body"].split("\n## ")[0].strip()

# ---------------------------------------------------------------- ortak (tüm mezheplerde aynı)
common("iman", 1, "İmanın Altı Esası", "ilm_iman")
common("islam", 2, "İslam'ın Beş Şartı", "ilm_islam")
common("hukum", 3, "Dinî Hükümler: Farzdan Harama", "con_hukum")
common("kuran", 4, "Kur'an-ı Kerim'in Yapısı", "con_kuran")
common("hicri", 5, "Hicri Takvim ve Mübarek Gün ve Geceler", "con_hicri")
common("ahlak", 6, "Kur'an'da Güzel Ahlak", "ahl_kuran")

# ---------------------------------------------------------------- Hanefî (eski derslerden taşınan metinler + yeni konular)
add("hanafi", "abdest", "Abdestin tanımı, dayanağı ve hangi ibadetler için gerektiği.", intro("ilm_abdest") + """

## Hangi ibadetler için gerekir?
- Namaz kılmak (farz, vacip, sünnet, nafile; cenaze namazı dâhil) için abdest farzdır.
- Kâbe'yi tavaf etmek için abdestli olmak Hanefîlere göre vaciptir.
- Mushaf'a dokunmak için abdest gerekir; Kur'an'ı ezberden okumak için gerekmez.""", refs=["5:6"])
add("hanafi", "abdest_farz", "Hanefî mezhebine göre abdestin dört farzı ve başlıca sünnetleri.",
    section("ilm_abdest", "Farzları") + "\n\n" + section("ilm_abdest", "Başlıca sünnetleri"),
    note="Hanefîlerde niyet, sıraya uymak (tertip) ve ara vermeden yıkamak (muvâlât) farz değil sünnettir.", refs=["5:6"])
add("hanafi", "abdest_bozan", "Hanefî mezhebine göre abdesti bozan başlıca durumlar.", section("ilm_abdest", "Abdesti bozan başlıca durumlar") + """

## Bozmayan bazı durumlar
- Karşı cinse dokunmak (Hanefîlere göre abdesti bozmaz).
- Avret yerine dokunmak.
- Az miktarda kusmak; kanın çıkıp yerinden akmaması.""", note="Kan akması ve ağız dolusu kusmak Hanefîlere göre abdesti bozar; Şâfiî ve Mâlikîlere göre bozmaz.")
add("hanafi", "gusul", "Guslün tanımı ve gusül gerektiren hâller.", intro("ilm_gusul") + """

## Gusül gerektiren hâller
- Cünüplük (cinsel ilişki veya şehvetle meninin gelmesi)
- Kadınlarda hayız (adet) ve nifasın (lohusalık) sona ermesi""", refs=["5:6", "4:43"])
add("hanafi", "gusul_farz", "Hanefî mezhebine göre guslün üç farzı ve sünnete uygun gusül.",
    section("ilm_gusul", "Farzları") + "\n\n" + section("ilm_gusul", "Sünnete uygun gusül"), note=OLD["ilm_gusul"]["madhhab"])
add("hanafi", "teyemmum", "Suyun bulunmadığı veya kullanılamadığı durumda temizlik.", OLD["ilm_teyemmum"]["body"], refs=["4:43", "5:6"])
add("hanafi", "namaz", "Beş vakit namazın vakitleri ve kılınışına bir örnek (sabah namazının farzı).",
    "Namaz, belirli vakitlerde kılınması farz kılınmış bir ibadettir (Nisâ 4:103).\n\n" + section("ilm_vakitler", "Vakitler") + "\n\n"
    + intro("gui_sabah") + "\n\n" + section("gui_sabah", "Birinci rekat").replace("## Birinci rekat", "## Kılınışı: birinci rekât") + "\n\n"
    + section("gui_sabah", "İkinci rekat").replace("## İkinci rekat", "## Kılınışı: ikinci rekât"),
    note=OLD["gui_sabah"]["madhhab"], refs=["4:103"], extra=[{"title": "Buhârî, Sahîh, Ezân", "note": "namazı rükünlerine uyarak kılma hadisi"}])
add("hanafi", "rekat", "Hanefî mezhebine göre beş vakit namazın sünnet, farz ve vitir rekâtları.",
    section("ilm_vakitler", "Rekat sayıları").replace("## Rekat sayıları", "## Rekât sayıları") + "\n\nCuma günü öğle namazının yerine cuma namazı kılınır; farzı iki rekâttır.",
    note=OLD["ilm_vakitler"]["madhhab"], refs=["4:103"])
add("hanafi", "namaz_farz", "Hanefî mezhebine göre namazın altı şartı ve altı rüknü.", OLD["ilm_namaz_farz"]["body"], note=OLD["ilm_namaz_farz"]["madhhab"])
add("hanafi", "namaz_vacip", "Hanefî mezhebine özgü vacip kategorisi ve namazın başlıca sünnetleri.", """
Hanefî mezhebinde vacip, farz kadar kesin olmayan bir delille sabit olan ve terki namazı bozmayan, ancak yanılarak terk edildiğinde sehiv secdesi gerektiren fiildir.

## Namazın başlıca vacipleri
- Farzların ilk iki rekâtında; vitir, sünnet ve nafilelerin her rekâtında Fâtiha'yı okumak
- Fâtiha'dan sonra bir sure veya en az üç kısa ayet okumak (zamm-ı sûre)
- Fâtiha'yı zamm-ı sûreden önce okumak
- Rükû, secde ve aralarındaki doğrulmalarda bir süre durmak (ta'dîl-i erkân)
- Üç ve dört rekâtlı namazlarda ikinci rekâttan sonra oturmak (ilk oturuş) ve oturuşlarda Tahiyyât'ı okumak
- Namazı \"es-Selâmü aleyküm ve rahmetullah\" diyerek bitirmek
- Vitirde kunut tekbiri alıp kunut duasını okumak; bayram namazlarında zevâid tekbirlerini getirmek
- İmamın sesli okunacak namazlarda sesli, gizli okunacaklarda gizli okuması
- Secde ayetini okuyan veya işitenin tilâvet secdesi yapması

## Başlıca sünnetleri
- İftitah tekbirinde elleri kaldırmak; Sübhâneke okumak; eûzü-besmele çekmek
- Rükû ve secdelerde tesbihleri üçer kez söylemek
- Son oturuşta Salli-Bârik ve Rabbenâ dualarını okumak

## Unutulan vacip
Bir vacip yanılarak terk edilirse namazın sonunda sehiv secdesi yapılır; bilerek terk edilirse namazın iadesi gerekir.""",
    note="Ta'dîl-i erkân Ebû Hanîfe ve İmam Muhammed'e göre vacip, Ebû Yûsuf'a göre farzdır. Diğer üç mezhepte vacip ayrı bir kategori değildir; bu fiillerin bir kısmı farz (rükün), bir kısmı sünnettir.")
add("hanafi", "namaz_bozan", "Hanefî mezhebine göre namazı bozan başlıca durumlar.", """
## Namazı bozan başlıca durumlar
- Az veya çok, bilerek veya yanılarak konuşmak
- Yemek ve içmek
- Dışarıdan bakan kişiye namaz kılmıyormuş izlenimi veren çok hareket (amel-i kesîr)
- Göğsü kıbleden çevirmek
- Abdestin bozulması
- Örtülmesi gereken yerin bir rüknü eda edecek kadar açık kalması
- Sesli gülmek (kahkaha namazla birlikte abdesti de bozar)
- Kur'an'ı anlamı bozacak şekilde yanlış okumak
- Dünyevi bir acı veya musibet sebebiyle sesli ağlamak, inlemek

## Bozmayan bazı durumlar
- Allah korkusuyla ağlamak
- Az hareket (ör. elbiseyi düzeltmek)""", note="Yanılarak konuşmanın namazı bozması Hanefîlere özgü bir görüştür; Şâfiîlere göre unutarak söylenen az söz namazı bozmaz.")
add("hanafi", "cemaat", "Cemaatle namazın hükmü, imam ve cemaatle ilgili temel kurallar.", """
Hanefîlere göre beş vakit farz namazı cemaatle kılmak, erkekler için vacibe yakın kuvvetli bir sünnettir (sünnet-i müekkede). Hz. Peygamber cemaatle kılınan namazın tek başına kılınandan yirmi yedi derece daha faziletli olduğunu bildirmiştir (Buhârî, Ezân; Müslim, Mesâcid).

## İmamın şartları
- Müslüman, akıllı ve ergen olmak; erkeklere imamlık için erkek olmak
- Namazın sıhhatine yetecek kadar Kur'an bilmek; özürsüz olmak (özürlü kişi özürsüzlere imam olamaz)

## Cemaatle ilgili kurallar
- Cemaat imama uymaya niyet eder; imamdan önce hareket etmez.
- İmamın arkasında Fâtiha ve zamm-ı sûre okunmaz; cemaat Sübhâneke ve tesbihleri okur.
- Saflar düz ve sık tutulur; ilk saflar önce doldurulur.""", extra=[{"title": "Buhârî, Sahîh, Ezân", "note": "cemaatin fazileti"}, {"title": "Müslim, Sahîh, Mesâcid", "note": ""}])
add("hanafi", "cuma", "Cuma namazının hükmü, şartları ve kılınışı.", """
Cuma namazı, cuma günü öğle namazının yerine kılınan iki rekâtlık farz bir namazdır (Cuma 62:9).

## Kimlere farzdır? (vücûb şartları)
Hür, mukim (yolcu olmayan), sağlıklı, akıllı ve ergen erkeklere farzdır. Kadınlara, yolculara ve hastalara farz değildir; kılarlarsa öğle namazının yerine geçer.

## Sahih olmasının şartları
- Şehir veya şehir hükmünde bir yerleşim yerinde kılınması
- Devlet başkanının veya yetkilendirdiği kurumun izni
- Öğle vaktinde kılınması
- Namazdan önce hutbe okunması
- İmamdan başka en az üç erkekten oluşan cemaat
- Herkese açık olması (izn-i âm)

## Kılınışı
Dört rekât ilk sünnet, hutbe, iki rekât farz ve dört rekât son sünnet kılınır.""",
    note="Bazı Hanefî âlimlerinin ihtiyat için tavsiye ettiği \"son öğle\" (zuhr-i âhir) namazı tartışmalıdır; bu konuda yetkili din kurumunun görüşüne başvurulmalıdır. Cemaat sayısı için İmam Ebû Yûsuf'a göre imamla birlikte üç kişi yeterlidir.", refs=["62:9"])
add("hanafi", "bayram", "Ramazan ve Kurban bayramı namazlarının hükmü ve kılınışı.", """
Hanefîlere göre bayram namazları, cuma namazı kılmakla yükümlü olanlara vaciptir. İki rekâttır; ezan ve kamet yoktur; hutbe namazdan sonra okunur.

## Vakti
Güneş doğup kerahat vakti çıktıktan sonra başlar, öğle vaktine (zevale) kadar devam eder.

## Kılınışı
- Niyet edilip iftitah tekbiri alınır ve Sübhâneke okunur.
- Birinci rekâtta Sübhâneke'den sonra eller kaldırılarak üç kez (zevâid) tekbir alınır; sonra Fâtiha ve zamm-ı sûre okunur.
- İkinci rekâtta Fâtiha ve zamm-ı sûreden sonra üç zevâid tekbiri alınır; dördüncü tekbirle rükûa gidilir.

## Teşrik tekbirleri
Kurban Bayramı'nın arefe günü sabah namazından bayramın dördüncü günü ikindi namazına kadar, farz namazlardan sonra teşrik tekbiri getirmek vaciptir.""",
    note="Bayram namazı Şâfiî ve Mâlikîlerde sünnet-i müekkede, Hanbelîlerde farz-ı kifâyedir; zevâid tekbirlerinin sayısı ve yeri de mezheplere göre farklıdır.")
add("hanafi", "oruc", "Ramazan orucunun hükmü, kimlere farz olduğu ve ruhsatlar.", OLD["ilm_oruc"]["body"], refs=["2:183", "2:187"])
add("hanafi", "oruc_bozan", "Hanefî mezhebine göre orucu bozan ve bozmayan durumlar.", """
## Kaza ve kefaret gerektirenler
Ramazan orucunu, özürsüz ve bilerek; yiyerek, içerek veya cinsel ilişkiyle bozmak hem kaza hem kefaret gerektirir. Kefaret, peş peşe altmış gün oruç tutmaktır; buna gücü yetmeyen altmış fakiri doyurur.

## Yalnız kaza gerektirenler
- Hata ile (ör. ağzı çalkalarken boğaza su kaçması) veya zorlama ile yemek, içmek
- Normalde yenmeyen bir şeyi yutmak
- Ağız dolusu kasten kusmak
- İmsak vakti geçtiği hâlde geçmedi sanarak yemek; güneş batmadığı hâlde battı sanarak orucu açmak

## Orucu bozmayanlar
- Unutarak yemek, içmek veya cinsel ilişki
- Elde olmadan kusmak; ihtilam olmak
- Misvak kullanmak, yıkanmak, göze damla damlatmak
- Kan vermek veya aldırmak""", note="Enjeksiyon, sprey, damla gibi günümüz tıbbi uygulamalarıyla ilgili hükümler için yetkili din kurumunun güncel fetvalarına başvurulmalıdır. Hacamat Hanbelîlere göre orucu bozar.", refs=["2:187"])
add("hanafi", "zekat", "Zekâtın tanımı, kimlere farz olduğu ve verileceği yerler.", intro("ilm_zekat") + "\n\n" + section("ilm_zekat", "Verileceği yerler"), refs=["9:60"])
add("hanafi", "zekat_hesap", "Zekâtın oranı, nisap ve hesaplama.", section("ilm_zekat", "Oran") + "\n\n" + section("ilm_zekat", "Nisap") + """

## Hesaplama örneği
Nisap miktarını aşan ve üzerinden bir kamerî yıl geçen 40.000 birimlik birikimin zekâtı 40.000 ÷ 40 = 1.000 birimdir.

Uygulamadaki zekât hesaplayıcı yalnızca yaklaşık bir hesap sunar.""", note=OLD["ilm_zekat"]["madhhab"])
add("hanafi", "hac", "Haccın hükmü ve Hanefî mezhebine göre farzları.", intro("ilm_hac") + "\n\n" + section("ilm_hac", "Haccın farzları"), refs=["3:97"])
add("hanafi", "umre", "Umrenin hükmü ve yapılışı.", section("ilm_hac", "Umre").replace("## Umre\n", "") + """

## Hükmü
Hanefîlere göre ömürde bir kez umre yapmak sünnet-i müekkededir.""", note="Umre Şâfiî ve Hanbelîlere göre ömürde bir kez farz, Hanefî ve Mâlikîlere göre sünnet-i müekkededir.", refs=["2:196"])
add("hanafi", "kurban", "Kurbanın hükmü, zamanı ve kurbanlık hayvanların şartları.", OLD["ilm_kurban"]["body"], note=OLD["ilm_kurban"]["madhhab"], refs=["108:2", "22:36"])

# ---------------------------------------------------------------- Şâfiî
add("shafii", "abdest_farz", "Şâfiî mezhebine göre abdestin altı farzı ve başlıca sünnetleri.", """
## Farzları (Şâfiî mezhebine göre altı)
- Niyet (yüzü yıkamaya başlarken)
- Yüzü yıkamak
- Kolları dirseklerle birlikte yıkamak
- Başın bir kısmını, az da olsa, meshetmek
- Ayakları topuklarla birlikte yıkamak
- Bu sırayı gözetmek (tertip)

## Başlıca sünnetleri
- Besmele ile başlamak, misvak kullanmak, önce elleri yıkamak
- Ağza ve burna su vermek
- Başın tamamını ve kulakları meshetmek
- Uzuvları üçer kez yıkamak, sağdan başlamak, el ve ayak parmaklarının arasını hilâllemek
- Ara vermeden (muvâlât) yıkamak""", note="Şâfiîlerde niyet ve tertip farzdır; Hanefîlerde ikisi de sünnettir. Başın meshi için az bir kısım yeterlidir; Mâlikî ve Hanbelîlerde başın tamamının meshi farzdır.", refs=["5:6"])
add("shafii", "abdest_bozan", "Şâfiî mezhebine göre abdesti bozan durumlar.", """
## Abdesti bozan durumlar
- Önden veya arkadan herhangi bir şeyin çıkması (meni hariç; meni gusül gerektirir)
- Aklın gitmesi: bayılma, sarhoşluk, delilik ve oturağı yere yerleşmeden uyumak
- Mahrem olmayan karşı cinsten birinin tenine perdesiz dokunmak
- Avuç içiyle insanın ön veya arka avret mahalline perdesiz dokunmak

## Bozmayan bazı durumlar
- Vücuttan kan, irin çıkması ve kusmak
- Namazda gülmek (namazı bozar, abdesti bozmaz)
- Oturağı yere iyice yerleşmiş olarak oturarak uyumak""", note="Kan akması ve kusmak Hanefîlere göre abdesti bozar, Şâfiîlere göre bozmaz. Karşı cinse dokunmak Şâfiîlere göre şehvet şartı aranmadan abdesti bozar.", refs=["4:43"])
add("shafii", "gusul_farz", "Şâfiî mezhebine göre guslün farzları ve sünnetleri.", """
## Farzları
- Niyet
- Bütün bedeni, deri ve kılların diplerine kadar yıkamak

## Başlıca sünnetleri
- Besmele, önce elleri yıkamak ve bedendeki necaseti gidermek
- Gusülden önce abdest almak
- Ağza ve burna su vermek
- Bütün bedeni üçer kez yıkamak ve ovmak, sağdan başlamak""", note="Ağza ve burna su vermek Şâfiîlerde sünnet, Hanefîlerde farzdır.")
add("shafii", "rekat", "Şâfiî mezhebine göre farz, râtibe sünnet ve vitir rekâtları.", """
## Farz namazlar
Sabah 2, öğle 4, ikindi 4, akşam 3, yatsı 4 rekâttır; cuma 2 rekâttır. Farz rekât sayıları dört mezhepte aynıdır.

## Râtibe (farzlara bağlı) sünnetler
- Kuvvetli (müekked) râtibeler: sabahtan önce 2; öğleden önce 2 ve sonra 2; akşamdan sonra 2; yatsıdan sonra 2 rekât.
- Daha az kuvvetli olanlar: öğleden önce ve sonra ikişer rekât daha; ikindiden önce 2 veya 4; akşamdan önce 2; yatsıdan önce 2 rekât.

## Vitir
Sünnet-i müekkededir. En azı bir rekât, en çoğu on bir rekâttır; kemalin en azı üç rekâttır.""", note="Vitir Hanefîlere göre vacip ve üç rekâttır; Şâfiî ve Hanbelîlere göre sünnettir ve bir rekât olarak da kılınabilir.", refs=["4:103"],
    extra=[{"title": "Buhârî, Sahîh, Teheccüd", "note": "İbn Ömer'in on rekât râtibe rivayeti"}])
add("shafii", "namaz_farz", "Şâfiî mezhebine göre namazın şartları ve rükünleri.", """
## Namazın şartları
Hadesten ve necasetten temizlik, avret yerlerini örtmek, kıbleye yönelmek ve vaktin girdiğini bilmek.

## Namazın rükünleri
- Niyet ve iftitah tekbiri
- Gücü yetenin farz namazda ayakta durması (kıyam)
- Her rekâtta Fâtiha'yı okumak (imamın arkasında da)
- Rükû ve rükûdan doğrulup durmak (i'tidâl)
- İki secde ve aralarında oturmak
- Bu hareketlerde bir süre hareketsiz kalmak (tuma'nîne)
- Son oturuş, son teşehhüd ve teşehhüdden sonra Hz. Peygamber'e salavat
- İlk selam ve rükünler arasındaki sıra (tertip)""",
    note="Rükünlerin sayısı Şâfiî kaynaklarında 13 ile 18 arasında farklı sayılır; fark, tuma'nînenin ayrı sayılıp sayılmamasından gelir. Fâtiha'nın imamın arkasında da okunması Şâfiîlere özgüdür; Hanefîlere göre imamın arkasında okunmaz.")

# ---------------------------------------------------------------- Mâlikî
add("maliki", "abdest_farz", "Mâlikî mezhebine göre abdestin yedi farzı ve başlıca sünnetleri.", """
## Farzları (Mâlikî mezhebine göre yedi)
- Niyet
- Yüzü yıkamak
- Kolları dirseklerle birlikte yıkamak
- Başın tamamını meshetmek
- Ayakları topuklarla birlikte yıkamak
- Uzuvları elle ovmak (delk)
- Ara vermeden yıkamak (muvâlât / fevr)

## Başlıca sünnetleri
- Elleri bileklere kadar yıkamak; ağza ve burna su vermek, burnu sümkürmek
- Başın meshinde elleri geri getirmek; kulakları meshetmek
- Uzuvları sırasıyla (tertip) yıkamak""", note="Delk ve muvâlât Mâlikîlerde farzdır. Tertip Mâlikîlerde sünnet, Şâfiî ve Hanbelîlerde farzdır. Muvâlât unutularak terk edilirse abdest geçerli kabul edilir.", refs=["5:6"])
add("maliki", "abdest_bozan", "Mâlikî mezhebine göre abdesti bozan durumlar.", """
## Abdesti bozan durumlar
- İki yoldan alışılmış şekilde çıkan şeyler (idrar, dışkı, yel, mezi, vedi)
- Aklın gitmesi: derin uyku, bayılma, sarhoşluk
- Lezzet kastıyla veya lezzet duyarak karşı cinse dokunmak
- Erkeğin kendi tenasül uzvuna avuç içi veya parmaklarla doğrudan dokunması
- Abdestli olup olmadığından şüphe etmek (namaz dışında)

## Bozmayan bazı durumlar
- Kan akması ve kusmak
- Lezzet kastı ve duyma olmaksızın karşı cinse dokunmak""", note="Abdestten şüphe edildiğinde yeniden abdest almak Mâlikîlerin meşhur görüşüdür; diğer mezheplerde kesin olan abdest şüpheyle bozulmaz.")
add("maliki", "gusul_farz", "Mâlikî mezhebine göre guslün farzları ve sünnetleri.", """
## Farzları
- Niyet
- Bütün bedeni yıkamak
- Bedeni elle ovmak (delk)
- Ara vermeden yıkamak (muvâlât)
- Saç ve sakalın arasına suyu ulaştırmak

## Başlıca sünnetleri
- Önce elleri yıkamak; ağza ve burna su vermek; kulak deliklerini meshetmek""", note="Delk ve muvâlât gusülde de Mâlikîlerde farzdır; ağza ve burna su vermek sünnettir.")
add("maliki", "rekat", "Mâlikî mezhebine göre farz rekâtlar, fecir namazı, şef' ve vitir.", """
## Farz namazlar
Sabah 2, öğle 4, ikindi 4, akşam 3, yatsı 4 rekâttır; cuma 2 rekâttır.

## Sünnet ve nafileler
- Sabah namazından önceki iki rekât (fecir namazı / rağîbe) kuvvetle tavsiye edilir.
- Öğleden önce ve sonra, ikindiden önce, akşamdan sonra nafile kılmak menduptur; belirli bir sayı şart değildir.

## Vitir
Sünnet-i müekkededir ve bir rekâttır; ondan önce iki rekât \"şef'\" kılınır.""", note="Mâlikîlerde Hanefî ve Şâfiîlerdeki gibi sayısı belirlenmiş kuvvetli râtibe sünnetler bulunmaz; fecir namazı ve vitir öne çıkar.", refs=["4:103"])
add("maliki", "namaz_farz", "Mâlikî mezhebine göre namazın farzları.", """
## Namazın şartları
Hadesten ve necasetten temizlik, avret yerlerini örtmek, kıbleye yönelmek ve vakit.

## Namazın farzları
- Niyet ve \"Allâhu ekber\" lafzıyla iftitah tekbiri
- Farz namazlarda tekbir ve Fâtiha için ayakta durmak
- İmam ve tek başına kılan için her rekâtta Fâtiha'yı okumak
- Rükû ve rükûdan doğrulmak
- Secde ve secdeden doğrulup iki secde arasında oturmak
- Selam verecek kadar son oturuş ve \"es-Selâmü aleyküm\" lafzıyla selam
- Tuma'nîne, i'tidâl ve tertip""",
    note="Mâlikîlerde imamın arkasındaki kişi sesli okunan namazlarda Fâtiha'yı okumaz, sessiz okunanlarda okuması menduptur. Farzların sayımı kaynaklarda farklıdır.")

# ---------------------------------------------------------------- Hanbelî
add("hanbali", "abdest_farz", "Hanbelî mezhebine göre abdestin farzları ve başlıca sünnetleri.", """
## Farzları (Hanbelî mezhebine göre altı)
- Ağza ve burna su vermek dâhil yüzü yıkamak
- Kolları dirseklerle birlikte yıkamak
- Kulaklar dâhil başın tamamını meshetmek
- Ayakları topuklarla birlikte yıkamak
- Tertip
- Ara vermeden yıkamak (muvâlât)

## Şartı ve vacibi
Niyet abdestin şartıdır. Hatırlayan için besmele ile başlamak vaciptir; unutulursa abdest geçerlidir.

## Başlıca sünnetleri
- Misvak kullanmak, önce elleri yıkamak (gece uykusundan kalkınca üç kez yıkamak vaciptir)
- Sağdan başlamak, uzuvları üçer kez yıkamak, sakalı ve parmak aralarını hilâllemek""",
    note="Ağız ve burna su vermek Hanbelîlerde yüzün yıkanmasına dâhil olarak farzdır. Besmele, mezhebin meşhur görüşüne göre hatırlayana vaciptir.", refs=["5:6"])
add("hanbali", "abdest_bozan", "Hanbelî mezhebine göre abdesti bozan durumlar.", """
## Abdesti bozan durumlar
- İki yoldan herhangi bir şeyin çıkması
- Vücudun başka bir yerinden çok miktarda kan, irin veya kusmuk çıkması
- Aklın gitmesi (hafif uyuklama hariç)
- Şehvetle karşı cinse dokunmak
- Avret mahalline elle perdesiz dokunmak
- Deve eti yemek
- Ölü yıkamak
- İslam'dan çıkmak (irtidat)

## Bozmayan bazı durumlar
- Az miktarda kan veya kusmuk
- Şehvetsiz dokunmak""", note="Deve eti yemenin abdesti bozması Hanbelîlere özgüdür ve Müslim'deki bir hadise dayanır; diğer üç mezhebe göre bozmaz. Ölü yıkamanın abdesti bozması mezhebin meşhur görüşüdür.",
    extra=[{"title": "Müslim, Sahîh, Hayız", "note": "deve eti yedikten sonra abdest hadisi"}])
add("hanbali", "gusul_farz", "Hanbelî mezhebine göre guslün farzları ve sünnetleri.", """
## Farzı
Ağza ve burna su vermek dâhil bütün bedeni yıkamak. Niyet guslün şartıdır; hatırlayan için besmele vaciptir.

## Başlıca sünnetleri
- Önce elleri yıkamak ve bedendeki necaseti gidermek
- Gusülden önce abdest almak
- Başa üç kez su dökmek, sağdan başlamak, bedeni ovmak""", note="Ağız ve burna su vermek Hanbelî ve Hanefîlerde guslün farzındandır; Şâfiî ve Mâlikîlerde sünnettir.")
add("hanbali", "rekat", "Hanbelî mezhebine göre farz, râtibe sünnet ve vitir rekâtları.", """
## Farz namazlar
Sabah 2, öğle 4, ikindi 4, akşam 3, yatsı 4 rekâttır; cuma 2 rekâttır.

## Râtibe sünnetler (on rekât)
Sabahtan önce 2; öğleden önce 2 ve sonra 2; akşamdan sonra 2; yatsıdan sonra 2 rekât. Bunların en kuvvetlisi sabah namazının sünnetidir.

## Vitir
Sünnet-i müekkededir. En azı bir rekât, en çoğu on bir rekâttır; kemalin en azı üç rekâttır.""", note="Hanbelîlerin on rekât râtibe görüşü İbn Ömer'in rivayetine dayanır.", refs=["4:103"],
    extra=[{"title": "Buhârî, Sahîh, Teheccüd", "note": "İbn Ömer'in on rekât rivayeti"}])
add("hanbali", "namaz_farz", "Hanbelî mezhebine göre namazın şartları ve rükünleri.", """
## Namazın şartları
Müslüman, akıllı ve temyiz çağında olmak; vakit; hadesten ve necasetten temizlik; avret yerlerini örtmek; kıbleye yönelmek ve niyet.

## Namazın rükünleri
- Farz namazda gücü yetenin ayakta durması (kıyam) ve iftitah tekbiri
- Fâtiha'yı okumak
- Rükû, rükûdan doğrulmak ve doğrulunca durmak (i'tidâl)
- Yedi uzuv üzerine secde, secdeden doğrulmak ve iki secde arasında oturmak
- Bu hareketlerde tuma'nîne
- Son teşehhüd (Hz. Peygamber'e salavat dâhil) ve onun için oturmak
- Selam ve rükünler arasındaki sıra (tertip)""",
    note="Hanbelîlerde imam okuduğunda arkasındaki kişiye Fâtiha'yı okumak gerekmez; sessiz namazlarda okuması müstehaptır. Rükünlerin sayımı kaynaklarda farklıdır (mezhepte 14 rükün yaygın sayımdır).")

# ---------------------------------------------------------------- karşılaştırma tabloları
def compare(topic, title, summary, rows, note):
    header = "| Konu | Hanefî | Şâfiî | Mâlikî | Hanbelî |"
    body = "\n".join([header] + ["| " + " | ".join(r) + " |" for r in rows])
    L.append({"id": f"cmp_{topic}", "category": "ilmihal_compare", "order": ORDER[topic], "title": title, "summary": summary,
              "body": "## Karşılaştırma\n" + body, "madhhab": note, "sources": COMPARE_SRC, "quran_refs": []})

compare("abdest_farz", "Abdestin Farzları: Karşılaştırma", "Dört mezhepte abdestin farzlarının karşılaştırması.", [
    ["Niyet", "Sünnet", "Farz", "Farz", "Şart"],
    ["Başın meshi", "Dörtte biri", "Bir kısmı", "Tamamı", "Tamamı (kulaklar dâhil)"],
    ["Tertip (sıra)", "Sünnet", "Farz", "Sünnet", "Farz"],
    ["Muvâlât (ara vermemek)", "Sünnet", "Sünnet", "Farz", "Farz"],
    ["Delk (ovmak)", "Sünnet", "Sünnet", "Farz", "Sünnet"],
    ["Ağız ve burna su", "Sünnet", "Sünnet", "Sünnet", "Farz (yüze dâhil)"],
], "Tablo yalnızca mezheplerin meşhur görüşlerini özetler; her mezhebin ayrıntısı kendi sekmesindedir.")
compare("abdest_bozan", "Abdesti Bozanlar: Karşılaştırma", "Tartışmalı durumların dört mezhepteki hükmü.", [
    ["Kan ve irin akması", "Bozar", "Bozmaz", "Bozmaz", "Çoksa bozar"],
    ["Ağız dolusu kusmak", "Bozar", "Bozmaz", "Bozmaz", "Çoksa bozar"],
    ["Karşı cinse dokunmak", "Bozmaz", "Bozar (perdesiz)", "Lezzetle bozar", "Şehvetle bozar"],
    ["Avret yerine dokunmak", "Bozmaz", "Avuç içiyle bozar", "Bozar (kendi uzvuna)", "Bozar"],
    ["Namazda kahkaha", "Bozar", "Bozmaz", "Bozmaz", "Bozmaz"],
    ["Deve eti yemek", "Bozmaz", "Bozmaz", "Bozmaz", "Bozar"],
], "Bütün mezheplerde iki yoldan çıkan idrar, dışkı ve yel ile aklın gitmesi abdesti bozar.")
compare("gusul_farz", "Guslün Farzları: Karşılaştırma", "Dört mezhepte guslün farzlarının karşılaştırması.", [
    ["Niyet", "Sünnet", "Farz", "Farz", "Şart"],
    ["Ağız ve burna su", "Farz", "Sünnet", "Sünnet", "Farz"],
    ["Bütün bedeni yıkamak", "Farz", "Farz", "Farz", "Farz"],
    ["Delk ve muvâlât", "Sünnet", "Sünnet", "Farz", "Sünnet"],
], "Bütün bedenin kuru yer kalmadan yıkanması dört mezhepte de farzdır.")
compare("rekat", "Vitir ve Sünnetler: Karşılaştırma", "Vitir namazı ve râtibe sünnetler konusunda mezheplerin görüşleri.", [
    ["Vitrin hükmü", "Vacip", "Sünnet-i müekkede", "Sünnet-i müekkede", "Sünnet-i müekkede"],
    ["Vitrin rekâtı", "Üç (tek selam)", "1–11 (en azı 1)", "1 (öncesinde 2 şef')", "1–11 (en azı 1)"],
    ["Öğlenin ilk sünneti", "4 rekât (müekked)", "2 müekked + 2", "Belirli sayı yok (mendup)", "2 rekât"],
    ["İkindinin sünneti", "4 (gayr-i müekked)", "2 veya 4 (gayr-i müekked)", "Mendup", "Râtibe değil"],
], "Farz rekât sayıları dört mezhepte aynıdır.")
compare("namaz_farz", "Namazın Farzları: Karşılaştırma", "Namazın bazı unsurlarının mezheplere göre hükmü.", [
    ["İftitah tekbiri", "Şart", "Rükün", "Farz", "Rükün"],
    ["Fâtiha", "Vacip (zamm-ı sûre de vacip)", "Her rekâtta rükün", "Her rekâtta farz", "Her rekâtta rükün"],
    ["İmamın arkasında Fâtiha", "Okunmaz", "Okunur (farz)", "Sesli namazda okunmaz", "Gerekmez (müstehap)"],
    ["Tuma'nîne (ta'dîl-i erkân)", "Vacip", "Rükün", "Farz", "Rükün"],
    ["Salavat (son oturuş)", "Sünnet", "Rükün", "Sünnet", "Rükün"],
    ["Selam", "Vacip", "İlk selam rükün", "Farz", "Rükün"],
], "Ayrıntılar ve istisnalar her mezhebin kendi sekmesinde anlatılır.")
