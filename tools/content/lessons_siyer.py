"""Siyer (§9): Mekke (20) ve Medine (18) dönemleri, kronolojik. Tarihler yaygın kabule göredir;
kesin olmayanlar notta belirtilir. Hadisler kitap ve bab adıyla verilir."""

BASE = [
    {"title": "İbn Hişâm, es-Sîretü'n-nebeviyye", "note": "İbn İshâk rivayeti"},
    {"title": "İbn Sa'd, et-Tabakātü'l-kübrâ", "note": ""},
    {"title": "Türkiye Diyanet Vakfı İslâm Ansiklopedisi (TDV İA)", "note": "MUHAMMED maddesi"},
]

def topic(period, order, key, title, summary, sections, refs, note="", extra_sources=()):
    body = "\n\n".join(f"## {h}\n{t}" for h, t in sections)
    return {"id": f"siy_{period}_{key}", "category": f"siyer_{period}", "order": order, "title": title, "summary": summary,
            "body": body, "madhhab": note, "sources": list(extra_sources) + BASE, "quran_refs": refs}

def B(book, note=""):
    return {"title": f"Buhârî, Sahîh, {book}", "note": note}

def M(book, note=""):
    return {"title": f"Müslim, Sahîh, {book}", "note": note}

S = []
m = "mekke"
S.append(topic(m, 1, "oncesi", "İslam Öncesi Mekke", "Kureyş'in yönettiği, Kâbe ve ticaret merkezli bir şehir (6. yüzyıl).", [
    ("Tarihsel bağlam", "Mekke, verimsiz bir vadide Kâbe'nin çevresinde kurulmuş bir şehirdi. Kureyş kabilesi, Kâbe'nin hizmetlerini (hacılara su ve yemek verme, anahtarların korunması) üstlenmişti ve bu ona Araplar arasında saygınlık kazandırıyordu."),
    ("Sosyal, siyasi ve dinî yapı", "Merkezî bir devlet yoktu; düzeni kabile bağları ve ileri gelenlerin meclisi (Dârünnedve) sağlıyordu. Kâbe'nin çevresinde putlar bulunuyordu; bununla birlikte Hz. İbrâhîm'in tevhid inancını sürdürmeye çalışan \"hanîf\"ler de vardı. Kureyş'in kış ve yaz ticaret yolculukları Kur'an'da anılır (Kureyş 106:1–4)."),
    ("Önemli şahsiyetler", "Kureyş'in Hâşimoğulları, Ümeyyeoğulları ve Mahzûmoğulları gibi kolları; Hz. Peygamber'in dedesi Abdülmuttalib."),
    ("İlgili ayetler", "- Kureyş 106:1–4\n- Fîl 105:1–5"),
], ["106:1", "105:1"], "Cahiliye dönemine dair bilgilerin önemli bir kısmı sonraki dönem tarih ve edebiyat kaynaklarına dayanır.", ))

S.append(topic(m, 2, "dogum", "Hz. Muhammed'in Doğumu", "Fil Yılı'nda Mekke'de doğdu; yaygın kabule göre 571.", [
    ("Tarihsel bağlam", "Doğumu, Habeş valisi Ebrehe'nin Kâbe'yi yıkmak için Mekke'ye yürüdüğü ve başarısız olduğu Fil Yılı'na denk gelir (Fîl 105). Babası Abdullah, o doğmadan önce vefat etmişti."),
    ("Olayın gelişimi", "Annesi Âmine bint Vehb'dir; adını dedesi Abdülmuttalib koydu. Hz. Peygamber, pazartesi günü doğduğunu bizzat bildirmiştir (Müslim, Sıyâm)."),
    ("Sonuçları", "Kureyş'in Hâşimoğulları kolunda, yetim olarak dünyaya geldi; bu durum Kur'an'da da hatırlatılır (Duhâ 93:6)."),
    ("İlgili ayetler", "- Fîl 105:1–5\n- Duhâ 93:6"),
], ["105:1", "93:6"], "Doğum yılı için 570 ve 571 gibi farklı hesaplar vardır; 12 Rebîülevvel tarihi yaygın bir kabuldür, ancak kaynaklarda başka günler de nakledilir.", [M("Sıyâm", "pazartesi orucuyla ilgili hadis")]))

S.append(topic(m, 3, "cocukluk", "Çocukluk ve Gençlik Yılları", "Süt anne yanında, annesini ve dedesini kaybederek, amcası Ebû Tâlib'in himayesinde büyüdü.", [
    ("Olayın gelişimi", "Mekke geleneğine göre süt annesi Halîme'nin yanında Benî Sa'd yurdunda büyüdü. Altı yaşında annesini Ebvâ'da, sekiz yaşında dedesi Abdülmuttalib'i kaybetti; amcası Ebû Tâlib onu himayesine aldı. Gençliğinde çobanlık yaptığını kendisi bildirmiştir (Buhârî, İcâre)."),
    ("Önemli şahsiyetler", "Halîme es-Sa'diyye, Ümmü Eymen, Abdülmuttalib, Ebû Tâlib."),
    ("Sonuçları", "Dürüstlüğüyle tanındı ve \"el-Emîn\" (güvenilir) diye anıldı. Haksızlığa uğrayanları korumak için kurulan Hılfü'l-fudûl antlaşmasında bulundu."),
    ("İlgili ayetler", "- Duhâ 93:6–8"),
], ["93:6"], "Amcasıyla Şam'a yaptığı yolculukta rahip Bahîrâ ile karşılaştığına dair rivayetin sıhhati tartışmalıdır.", [B("İcâre", "peygamberlerin çobanlık yaptığına dair hadis")]))

S.append(topic(m, 4, "aile", "Ailesi ve Soyu", "Kureyş kabilesinin Hâşimoğulları kolundan; soyu Hz. İsmâil'e dayanır.", [
    ("Soyu", "Muhammed b. Abdullah b. Abdülmuttalib b. Hâşim b. Abdümenâf şeklinde Kureyş'e ulaşır. Annesi Âmine, Kureyş'in Zühreoğulları kolundandır."),
    ("Ailesi", "Hz. Hatice'den Kāsım, Zeyneb, Rukıyye, Ümmü Külsûm, Fâtıma ve Abdullah; Mâriye'den İbrâhîm adında çocukları oldu. Fâtıma dışındaki çocukları kendisinden önce vefat etti."),
    ("Sonuçları", "Ehl-i beyt kavramı ve Hz. Fâtıma'nın soyu İslam tarihinde özel bir yere sahiptir."),
], [], "Erkek çocuklarının sayısı ve isimleri (Abdullah'ın Tayyib ve Tâhir lakapları gibi) konusunda rivayetler farklıdır."))

S.append(topic(m, 5, "hatice", "Hz. Hatice ile Evliliği", "25 yaşında, ticaretini yürüttüğü Hz. Hatice ile evlendi (yaklaşık 595).", [
    ("Tarihsel bağlam", "Hz. Hatice, Mekke'nin saygın ve varlıklı bir tüccarıydı. Hz. Muhammed onun ticaret kervanını Şam'a götürdü; dürüstlüğü Hatice'nin evlilik teklifine vesile oldu."),
    ("Olayın gelişimi", "Evlilik amcası Ebû Tâlib'in de bulunduğu bir törenle gerçekleşti. Hz. Hatice hayatta olduğu sürece başka bir hanımla evlenmedi."),
    ("Sonuçları", "Hz. Hatice ilk vahiyde onu teselli etti ve ilk iman eden kişi oldu. Cebrâil'in Hatice'ye Allah'ın selamını getirdiği sahih kaynaklarda nakledilir (Buhârî, Menâkıbü'l-ensâr; Müslim, Fezâilü's-sahâbe)."),
], [], "Hz. Hatice'nin evlilik sırasındaki yaşı için yaygın rivayet 40'tır; 28 olduğunu bildiren rivayetler de vardır.", [B("Menâkıbü'l-ensâr", "Hz. Hatice'nin faziletleri")]))

S.append(topic(m, 6, "ilk_vahiy", "İlk Vahiy", "610 yılı Ramazan ayında Hira mağarasında Alak suresinin ilk ayetleri indi.", [
    ("Tarihsel bağlam", "Peygamberlikten önce zaman zaman Hira mağarasına çekilip ibadet ediyordu (tehannüs)."),
    ("Olayın gelişimi", "Melek gelip \"Oku!\" dedi; Alak suresinin ilk beş ayeti indi (Alak 96:1–5). Korku içinde eve dönünce Hz. Hatice onu teselli etti ve amcasının oğlu Varaka b. Nevfel'e götürdü. Olay Hz. Âişe'nin rivayetiyle Buhârî'nin ilk bölümünde anlatılır (Bed'ü'l-vahy)."),
    ("Sonuçları", "Kur'an'ın inişi başladı; nüzul yaklaşık 23 yıl sürdü."),
    ("İlgili ayetler", "- Alak 96:1–5\n- Kadr 97:1\n- Bakara 2:185"),
], ["96:1", "97:1", "2:185"], "İlk vahyin Ramazan ayında olduğu Kur'an'a dayanır (Bakara 2:185); ayın hangi gecesi olduğu kesin değildir.", [B("Bed'ü'l-vahy", "Hz. Âişe'nin rivayeti")]))

S.append(topic(m, 7, "nubuvvet", "Peygamberliğin Başlangıcı", "Vahyin bir süre kesilmesinin ardından Müddessir suresiyle tebliğ görevi başladı.", [
    ("Olayın gelişimi", "İlk vahiyden sonra vahiy bir süre kesildi (fetretü'l-vahy). Ardından Müddessir suresinin ilk ayetleri indi: \"Kalk ve uyar!\" (Müddessir 74:1–2). Bu ayetler davet görevinin başlangıcı kabul edilir (Buhârî, Bed'ü'l-vahy)."),
    ("Sonuçları", "Tebliğ önce yakın çevreye yöneldi; tevhid, ahiret ve ahlak ilk ayetlerin ana konularıdır."),
    ("İlgili ayetler", "- Müddessir 74:1–7\n- Duhâ 93:1–11"),
], ["74:1", "93:1"], "Fetret döneminin süresi rivayetlerde farklıdır.", [B("Bed'ü'l-vahy", "Câbir b. Abdullah'ın rivayeti")]))

S.append(topic(m, 8, "ilk_muslumanlar", "İlk Müslümanlar", "Hz. Hatice, Hz. Ali, Zeyd b. Hârise ve Hz. Ebûbekir ilk iman edenlerdendir.", [
    ("Olayın gelişimi", "İlk iman edenler Hz. Peygamber'in en yakınlarıydı. Hz. Ebûbekir'in davetiyle Osman b. Affân, Zübeyr b. Avvâm, Abdurrahman b. Avf, Sa'd b. Ebû Vakkās ve Talha b. Ubeydullah Müslüman oldu."),
    ("Önemli şahsiyetler", "Hz. Hatice, Hz. Ali, Zeyd b. Hârise, Hz. Ebûbekir, Bilâl-i Habeşî."),
    ("Sonuçları", "Toplumun farklı kesimlerinden — zengin tüccarlardan kölelere kadar — insanların iman etmesi, İslam'ın kabile ve sınıf ayrımını aşan karakterini gösterdi."),
], [], "\"İlk Müslüman\" konusunda farklı rivayetler vardır; kaynaklar bunları kadınlardan Hatice, çocuklardan Ali, hür erkeklerden Ebûbekir, azatlılardan Zeyd şeklinde uzlaştırır."))

S.append(topic(m, 9, "gizli_davet", "Gizli Davet Dönemi", "Yaklaşık üç yıl süren, yakın çevreye yönelik davet (610–613).", [
    ("Olayın gelişimi", "Davet güvenilir kişilerle sınırlı tutuldu. Müslümanlar, Safâ tepesi yakınındaki Erkam b. Ebü'l-Erkam'ın evinde (Dârü'l-Erkam) toplanarak Kur'an öğrendi ve ibadet etti."),
    ("Sonuçları", "Küçük ama sağlam bir topluluk oluştu; açık davete geçildiğinde bu çekirdek kadro baskılara direnç gösterdi."),
], [], "Gizli davet döneminin süresi için üç yıl yaygın bir kabuldür; kaynaklarda farklılık vardır."))

S.append(topic(m, 10, "acik_davet", "Açık Davet Dönemi", "\"En yakın akrabanı uyar\" emriyle davet açıkça yapılmaya başlandı (yaklaşık 613).", [
    ("Olayın gelişimi", "Şuarâ 26:214 ayetinin inmesiyle Hz. Peygamber Safâ tepesine çıkıp Kureyş kollarını çağırdı ve onları uyardı; amcası Ebû Leheb ona sert tepki gösterdi ve Tebbet suresi indi (Buhârî, Tefsîr). \"Sana emrolunanı açıkça ilan et\" ayeti de bu dönemle ilişkilidir (Hicr 15:94)."),
    ("Sonuçları", "Davetin açık hâle gelmesiyle Kureyş'in muhalefeti örgütlü bir düşmanlığa dönüştü."),
    ("İlgili ayetler", "- Şuarâ 26:214\n- Hicr 15:94\n- Tebbet 111:1–5"),
], ["26:214", "15:94", "111:1"], "", [B("Tefsîr", "Şuarâ ve Tebbet surelerinin tefsiri")]))

S.append(topic(m, 11, "baskilar", "Müşriklerin Baskıları", "Alay, iftira, uzlaşma teklifleri ve Ebû Tâlib üzerinde baskı.", [
    ("Olayın gelişimi", "Müşrikler önce alay ve iftiraya başvurdu; Hz. Peygamber'i sihirbaz, kâhin, şair veya mecnun diye nitelediler (Zâriyât 51:52; Tûr 52:29–30). Davetten vazgeçmesi için mal ve makam teklif ettiler ve Ebû Tâlib'in himayesini kaldırmasını istediler."),
    ("Sonuçları", "Hz. Peygamber davetten vazgeçmedi. Kâfirûn suresi dinde uzlaşma tekliflerine verilmiş kesin bir cevap olarak anlaşılır."),
    ("İlgili ayetler", "- Zâriyât 51:52\n- Tûr 52:29–30\n- Kâfirûn 109:1–6"),
], ["51:52", "52:29", "109:1"], "Kâfirûn suresinin belirli bir uzlaşma teklifi üzerine indiğine dair nüzul rivayeti vardır; rivayetin ayrıntıları kaynaklarda farklıdır."))

S.append(topic(m, 12, "eziyetler", "Müslümanlara Yapılan Eziyetler", "Özellikle himayesiz Müslümanlar ağır işkencelere maruz kaldı.", [
    ("Olayın gelişimi", "Bilâl-i Habeşî, Habbâb b. Eret, Ammâr b. Yâsir ve anne babası ağır işkence gördü; Sümeyye İslam'ın ilk şehidi oldu. Hz. Peygamber de eziyetlere uğradı; Kâbe'de secdedeyken üzerine işkembe atıldığı sahih kaynaklarda anlatılır (Buhârî, Vudû')."),
    ("Önemli şahsiyetler", "Bilâl, Ammâr, Yâsir, Sümeyye, Habbâb; köleleri satın alıp azat eden Hz. Ebûbekir."),
    ("Sonuçları", "Eziyetler, Habeşistan'a hicretin başlıca sebeplerinden oldu."),
    ("İlgili ayetler", "- Nahl 16:106"),
], ["16:106"], "Nahl 16:106'nın Ammâr b. Yâsir hakkında indiği nüzul rivayeti olarak nakledilir.", [B("Vudû'", "secdedeki Peygamber'e eziyet")]))

S.append(topic(m, 13, "habesistan", "Habeşistan Hicretleri", "615 ve sonrasında Müslümanların bir kısmı adil hükümdar Necâşî'ye sığındı.", [
    ("Tarihsel bağlam", "Baskılar artınca Hz. Peygamber, Müslümanlara \"kimseye zulmedilmeyen\" bir hükümdarın ülkesi olan Habeşistan'a gitmelerini tavsiye etti."),
    ("Olayın gelişimi", "Peygamberliğin beşinci yılında, aralarında Hz. Osman ve Rukıyye'nin de bulunduğu küçük bir grup gitti; daha sonra Ca'fer b. Ebû Tâlib'in de bulunduğu daha büyük bir grup ikinci hicreti yaptı. Kureyş elçileri onları geri istedi; Ca'fer'in Necâşî'nin huzurunda yaptığı konuşma ve Meryem suresinden okuduğu ayetler üzerine Necâşî Müslümanları teslim etmedi."),
    ("Sonuçları", "Müslümanlar güvenli bir sığınak buldu; bu, İslam tarihinin ilk hicretidir."),
    ("İlgili ayetler", "- Meryem 19:16–36 (Necâşî'nin huzurunda okunduğu rivayet edilir)"),
], ["19:16"], "Hicret edenlerin sayıları rivayetlerde farklıdır. Ca'fer'in konuşmasını Ümmü Seleme'den nakleden rivayet Ahmed b. Hanbel'in Müsned'inde yer alır.", [{"title": "Ahmed b. Hanbel, el-Müsned", "note": "Ümmü Seleme rivayeti"}]))

S.append(topic(m, 14, "boykot", "Boykot Yılları", "Hâşimoğulları ve Muttaliboğulları yaklaşık üç yıl boykot edildi (616/617–619).", [
    ("Olayın gelişimi", "Kureyş, Hz. Peygamber'i korumaktan vazgeçmeyen Hâşimoğulları ve Muttaliboğulları ile alışverişi ve evlenmeyi yasaklayan bir antlaşma yaptı ve bunu Kâbe'ye astı. Boykot edilenler Ebû Tâlib mahallesinde (Şi'b-i Ebî Tâlib) ağır yoksulluk içinde yaşadı."),
    ("Sonuçları", "Kureyş içinden bazı vicdan sahiplerinin girişimiyle boykot sona erdi; ancak bu yıllar Hz. Hatice ve Ebû Tâlib'i çok yıprattı."),
], [], "Boykotun başlangıç yılı ve süresi rivayetlerde farklıdır; boykot belgesini güvelerin yediğine dair anlatım rivayete dayanır."))

S.append(topic(m, 15, "huzun", "Hüzün Yılı", "619'da amcası Ebû Tâlib ve eşi Hz. Hatice kısa arayla vefat etti.", [
    ("Olayın gelişimi", "Boykotun bitiminden kısa süre sonra önce Ebû Tâlib, ardından Hz. Hatice vefat etti."),
    ("Sonuçları", "Hz. Peygamber hem en büyük destekçisini hem de kabile içindeki koruyucusunu kaybetti; müşriklerin baskısı arttı. Bu yıl sonraki kaynaklarda \"hüzün yılı\" (âmü'l-hüzn) diye anılır."),
], [], "İki vefat arasındaki süre için farklı rivayetler vardır; \"hüzün yılı\" adlandırması sonraki siyer kaynaklarına aittir."))

S.append(topic(m, 16, "taif", "Taif Yolculuğu", "619'da Sakîf kabilesini davet etti; reddedildi ve taşlandı.", [
    ("Olayın gelişimi", "Zeyd b. Hârise ile Taif'e giderek Sakîf'in ileri gelenlerini İslam'a ve kendisine destek olmaya çağırdı; reddedildi ve şehrin çocukları ve köleleri tarafından taşlandı. Dönüşte dağlar meleğinin onları cezalandırma teklifine \"Ben Allah'ın onların soyundan yalnız O'na ibadet eden kimseler çıkarmasını umarım\" diye karşılık verdiği sahih kaynaklarda nakledilir (Buhârî, Bed'ü'l-halk; Müslim, Cihâd)."),
    ("Sonuçları", "Mekke'ye Mut'im b. Adî'nin himayesiyle girebildi. Taif halkı daha sonra 9. yılda Müslüman oldu."),
], [], "Yolculuğun ayrıntıları ve dönüşte cinlerin Kur'an dinlediği olayın (Ahkâf 46:29) bu yolculukla ilişkisi kaynaklarda farklı değerlendirilir.", [B("Bed'ü'l-halk"), M("Cihâd ve's-siyer")]))

S.append(topic(m, 17, "isra_mirac", "İsra ve Miraç", "Hicretten önce Mescid-i Haram'dan Mescid-i Aksâ'ya ve oradan göklere yapılan yolculuk; beş vakit namaz farz kılındı.", [
    ("Olayın gelişimi", "İsrâ, Mescid-i Haram'dan Mescid-i Aksâ'ya gece yolculuğudur (İsrâ 17:1). Miraç ise oradan semaya yükseliştir; Necm suresinin 13–18. ayetleri bununla ilişkilendirilir. Bu yolculukta beş vakit namaz farz kılındı (Buhârî, Salât; Müslim, Îmân)."),
    ("Sonuçları", "Müşrikler olayı alay konusu yaptı; Hz. Ebûbekir'in tereddütsüz tasdiki ona \"Sıddîk\" lakabının verilmesine vesile oldu."),
    ("İlgili ayetler", "- İsrâ 17:1\n- Necm 53:1–18"),
], ["17:1", "53:13"], "Tarihi kesin değildir; Recep ayının 27. gecesi yaygın bir kabuldür. Âlimlerin çoğunluğu yolculuğun ruh ve bedenle, uyanıkken gerçekleştiği görüşündedir; farklı görüşler de vardır.", [B("Salât", "namazın farz kılınışı"), M("Îmân", "İsrâ hadisi")]))

S.append(topic(m, 18, "akabe", "Akabe Biatları", "621 ve 622'de Medineli Müslümanlar Mina'daki Akabe'de Hz. Peygamber'e biat etti.", [
    ("Olayın gelişimi", "Birinci Akabe'de (621) on iki Medineli; şirk koşmama, hırsızlık ve zina yapmama, çocuklarını öldürmeme ve iftira etmeme üzerine biat etti (Buhârî, Îmân). Mus'ab b. Umeyr onlara Kur'an öğretmek üzere Medine'ye gönderildi. İkinci Akabe'de (622) yetmişi aşkın Medineli, Hz. Peygamber'i kendi canlarını korudukları gibi korumaya söz verdi."),
    ("Sonuçları", "Medine'ye hicretin yolu açıldı."),
], [], "İkinci Akabe'deki katılımcı sayısı için yaygın rivayet 73 erkek ve 2 kadındır.", [B("Îmân", "Ubâde b. Sâmit'in rivayeti")]))

S.append(topic(m, 19, "hicret_hazirlik", "Hicret Hazırlıkları", "Müslümanlar gruplar hâlinde Medine'ye göç etti; Kureyş Hz. Peygamber'i öldürmeyi kararlaştırdı.", [
    ("Olayın gelişimi", "Müslümanlar gizlice ve küçük gruplar hâlinde Medine'ye gitti. Kureyş, Dârünnedve'de Hz. Peygamber'i öldürmeye karar verdi (Enfâl 8:30). Hz. Peygamber, Hz. Ebûbekir ile yol hazırlığı yaptı; Hz. Ali onun yatağında yattı ve emanetleri sahiplerine iade etmek için Mekke'de kaldı."),
    ("Sonuçları", "Plan, Hz. Peygamber'in evden fark edilmeden çıkmasıyla boşa çıktı."),
    ("İlgili ayetler", "- Enfâl 8:30"),
], ["8:30"], "", [B("Menâkıbü'l-ensâr", "Hz. Âişe'nin hicret rivayeti")]))

S.append(topic(m, 20, "hicret", "Medine'ye Hicret", "622'de Hz. Ebûbekir ile Sevr mağarası üzerinden Medine'ye hicret etti.", [
    ("Olayın gelişimi", "Sevr mağarasında üç gün kaldılar; takipçiler mağaranın ağzına kadar geldiğinde Hz. Peygamber \"Üzülme, Allah bizimle beraberdir\" dedi (Tevbe 9:40). Ardından sahil yolunu izleyerek Kubâ'ya ulaştılar."),
    ("Sonuçları", "Hicret, İslam toplumunun ve devletinin kuruluşunun başlangıcı oldu. Hz. Ömer döneminde hicret yılı, Hicri takvimin başlangıcı olarak kabul edildi."),
    ("İlgili ayetler", "- Tevbe 9:40"),
], ["9:40"], "Kubâ'ya varış tarihi için Rebîülevvel ayının farklı günleri (ör. 8 veya 12) nakledilir; Eylül 622 yaygın kabuldür.", [B("Menâkıbü'l-ensâr", "Hz. Âişe'nin hicret rivayeti")]))

d = "medine"
S.append(topic(d, 1, "varis", "Medine'ye Varış", "Kubâ'da kaldıktan sonra Medine'ye girdi; Ebû Eyyûb el-Ensârî'nin evinde misafir oldu (622).", [
    ("Olayın gelişimi", "Kubâ'da birkaç gün kalarak Kubâ Mescidi'nin temelini attı. Ardından Medine'ye geçti; şehir halkı onu sevinçle karşıladı. Devesinin çöktüğü yerin yakınındaki Ebû Eyyûb el-Ensârî'nin evinde, mescit ve odaları tamamlanana kadar kaldı."),
    ("Sonuçları", "Şehrin adı Yesrib'den zamanla \"Medînetü'n-Nebî\" (Peygamber'in şehri) olarak anılmaya başlandı."),
    ("İlgili ayetler", "- Tevbe 9:108 (ayetteki \"takva üzerine kurulan mescit\" için Kubâ Mescidi ve Mescid-i Nebevî olmak üzere farklı rivayetler vardır)"),
], ["9:108"], "Kubâ'da kalış süresi için farklı rivayetler vardır.", [B("Menâkıbü'l-ensâr", "hicret ve Kubâ")]))

S.append(topic(d, 2, "mescid", "Mescid-i Nebevî'nin İnşası", "Hicretin ilk yılında, satın alınan arsada kerpiç ve hurma kütükleriyle inşa edildi.", [
    ("Olayın gelişimi", "Arsa Neccâroğullarına ait iki yetimden bedeli ödenerek alındı (Buhârî, Salât). Hz. Peygamber inşaatta bizzat çalıştı. Mescidin bir köşesindeki gölgelik (Suffa), barınacak yeri olmayan ve ilimle meşgul olan sahâbîlere ayrıldı."),
    ("Sonuçları", "Mescit; ibadet, eğitim, istişare ve yönetimin merkezi oldu. Ezan bu dönemde meşru kılındı. Hicretin ikinci yılında kıble Kudüs'ten Kâbe'ye çevrildi (Bakara 2:144)."),
    ("İlgili ayetler", "- Bakara 2:142–144"),
], ["2:144"], "", [B("Salât", "Mescid-i Nebevî'nin arsası")]))

S.append(topic(d, 3, "kardeslik", "Muhacir ve Ensar Kardeşliği", "Mekkeli muhacirler ile Medineli Ensar arasında kardeşlik (muâhât) kuruldu.", [
    ("Olayın gelişimi", "Hz. Peygamber muhacirlerle Ensar'ı ikişer ikişer kardeş ilan etti. Sa'd b. Rebî'in malını paylaşma teklifine Abdurrahman b. Avf'ın \"Bana çarşının yolunu göster\" diye karşılık vermesi bu dönemin bilinen örneklerindendir (Buhârî, Menâkıbü'l-ensâr)."),
    ("Sonuçları", "Göçün yarattığı sosyal ve ekonomik sorunlar dayanışmayla aşıldı. Kur'an, Ensar'ın kendileri muhtaç olsalar bile kardeşlerini tercih etmesini övdü (Haşr 59:9)."),
    ("İlgili ayetler", "- Haşr 59:8–9\n- Enfâl 8:72–75"),
], ["59:9", "8:75"], "Kardeşlerin birbirine mirasçı olması uygulaması daha sonra Enfâl 8:75 ile akrabalık esasına bağlandı; kardeş ilan edilenlerin sayısı rivayetlerde farklıdır.", [B("Menâkıbü'l-ensâr", "Abdurrahman b. Avf ile Sa'd b. Rebî'")]))

S.append(topic(d, 4, "sozlesme", "Medine Sözleşmesi", "Medine'deki Müslümanlar, Yahudi kabileleri ve diğer gruplar arasında hak ve görevleri belirleyen yazılı belge.", [
    ("Olayın gelişimi", "Sahîfe olarak bilinen belge; şehrin savunmasında dayanışmayı, kan bedeli ve fidye gibi konuları ve anlaşmazlıklarda Hz. Peygamber'in hakemliğini düzenledi. Yahudi kabilelerinin kendi dinlerinde serbest olduğu belirtildi."),
    ("Sonuçları", "Medine'de farklı inanç gruplarını bir arada tutan bir siyasi yapı oluştu ve Hz. Peygamber şehrin lideri konumuna geldi."),
], [], "Belgenin metni İbn İshâk ve Ebû Ubeyd gibi kaynaklarda gelir; tek bir belge mi yoksa farklı zamanlarda yazılmış metinlerin birleşimi mi olduğu ve tarihi tartışmalıdır.", [{"title": "Ebû Ubeyd, Kitâbü'l-Emvâl", "note": "sözleşme metni"}]))

S.append(topic(d, 5, "toplum", "Medine Toplumunun Oluşumu", "Ensar, muhacirler, Yahudi kabileleri ve münafıklardan oluşan bir toplumda yeni bir düzen kuruldu.", [
    ("Tarihsel bağlam", "Medine'de Evs ve Hazrec kabileleri ile Kaynukā, Nadîr ve Kurayza adlı Yahudi kabileleri yaşıyordu. Abdullah b. Übey'in etrafında toplanan münafıklar ise dışarıdan Müslüman görünüp İslam'a karşı çalıştılar."),
    ("Olayın gelişimi", "Müslümanlara ait bir çarşı kuruldu. Hicretin ikinci yılında Ramazan orucu (Bakara 2:183–185) ve zekât farz kılındı."),
    ("İlgili ayetler", "- Bakara 2:183–185\n- Münâfikūn 63:1–8"),
], ["2:183", "63:1"], "Zekâtın farz kılınış tarihi için farklı görüşler vardır; mal türlerine göre nisapların Medine döneminde belirlendiği kabul edilir."))

S.append(topic(d, 6, "bedir", "Bedir Savaşı", "17 Ramazan 2 / Mart 624: Müslümanların Kureyş'e karşı kazandığı ilk büyük zafer.", [
    ("Olayın nedenleri", "Müslümanlar, Ebû Süfyân'ın idaresindeki Kureyş kervanını takip etmek üzere çıktı; kervan sahil yolundan kurtuldu, ancak Kureyş büyük bir orduyla Bedir'e geldi."),
    ("Olayın gelişimi", "Sayıca az olan Müslümanlar (yaygın rivayete göre 313 kişi) yaklaşık bin kişilik orduyu yendi. Kur'an, meleklerle yardım edildiğini bildirir (Enfâl 8:9; Âl-i İmrân 3:123–125). Ebû Cehil savaşta öldü."),
    ("Sonuçları", "Müslümanların Arap Yarımadası'ndaki itibarı arttı; esirlere iyi davranıldı ve bir kısmı fidye karşılığında, rivayete göre bir kısmı da Medineli çocuklara okuma yazma öğretme karşılığında serbest bırakıldı."),
    ("İlgili ayetler", "- Enfâl 8:5–19, 8:41–48\n- Âl-i İmrân 3:123–127"),
], ["8:9", "8:41", "3:123"], "Katılımcı ve kayıp sayıları rivayetlerde küçük farklılıklarla aktarılır.", [B("Megâzî", "Bedir gazvesi")]))

S.append(topic(d, 7, "uhud", "Uhud Savaşı", "Şevval 3 / Mart 625: Okçuların yerini terk etmesiyle zafer kayba dönüştü; Hz. Hamza şehit oldu.", [
    ("Olayın nedenleri", "Kureyş, Bedir'in intikamını almak için yaklaşık üç bin kişilik bir orduyla Medine'ye yürüdü."),
    ("Olayın gelişimi", "Hz. Peygamber okçuları Ayneyn tepesine yerleştirip ne olursa olsun yerlerinden ayrılmamalarını emretti. Savaşın başında üstünlük sağlandı; ancak okçuların çoğunun ganimet için tepeyi terk etmesiyle Hâlid b. Velîd komutasındaki süvariler arkadan saldırdı (Buhârî, Megâzî; Âl-i İmrân 3:152). Hz. Peygamber yaralandı; Hz. Hamza dahil yaklaşık yetmiş sahâbî şehit oldu."),
    ("Sonuçları", "Âl-i İmrân suresinin ilgili ayetleri; itaatin, sabrın ve dünyalık hırsın sonuçlarını değerlendirir."),
    ("İlgili ayetler", "- Âl-i İmrân 3:121–175"),
], ["3:121", "3:152"], "", [B("Megâzî", "Uhud gazvesi, Berâ b. Âzib'in rivayeti")]))

S.append(topic(d, 8, "hendek", "Hendek Savaşı", "5 / 627: Medine'nin çevresine kazılan hendekle müttefik orduların (Ahzâb) kuşatması püskürtüldü.", [
    ("Olayın nedenleri", "Kureyş, Gatafân ve diğer kabileler yaklaşık on bin kişilik bir ittifakla Medine'ye yürüdü."),
    ("Olayın gelişimi", "Şehrin açık kuzey tarafına hendek kazıldı; Hz. Peygamber de kazıya katıldı. Uzayan kuşatma sırasında soğuk ve şiddetli rüzgâr müttefik ordusunu dağıttı (Ahzâb 33:9). Kurayza Yahudilerinin antlaşmayı bozması ağır bir tehlike oluşturdu."),
    ("Sonuçları", "Kureyş bir daha Medine'ye saldıramadı; savaştan sonra antlaşmayı bozan Kurayza kabilesi kuşatıldı (Ahzâb 33:26–27)."),
    ("İlgili ayetler", "- Ahzâb 33:9–27"),
], ["33:9", "33:26"], "Hendek kazma önerisinin Selmân-ı Fârisî'den geldiği yaygın bir rivayettir; kuşatmanın süresi kaynaklarda farklıdır.", [B("Megâzî", "Hendek gazvesi")]))

S.append(topic(d, 9, "hudeybiye", "Hudeybiye Antlaşması", "Zilkade 6 / Mart 628: Umre için çıkılan yolculuk, on yıllık bir barış antlaşmasıyla sonuçlandı.", [
    ("Olayın gelişimi", "Hz. Peygamber yaklaşık 1400 sahâbî ile umre niyetiyle yola çıktı; Kureyş Mekke'ye girişe izin vermedi. Hz. Osman'ın öldürüldüğü haberi üzerine Rıdvan biatı yapıldı (Fetih 48:18). Ardından antlaşma imzalandı: o yıl umre yapılmadan dönülecek, ertesi yıl umre yapılabilecek, on yıl savaş olmayacaktı (Buhârî, Şurût)."),
    ("Sonuçları", "Maddeler bazı sahâbîlere ağır gelse de Kur'an antlaşmayı \"apaçık bir fetih\" olarak niteledi (Fetih 48:1). Barış ortamında İslam hızla yayıldı."),
    ("İlgili ayetler", "- Fetih 48:1–29"),
], ["48:1", "48:18"], "Katılımcı sayısı için 1400 civarı farklı rakamlar nakledilir.", [B("Şurût", "Hudeybiye antlaşması (Misver ve Mervân rivayeti)")]))

S.append(topic(d, 10, "hayber", "Hayber'in Fethi", "7 / 628: Medine'ye karşı ittifakların merkezi olan Hayber kaleleri fethedildi.", [
    ("Olayın gelişimi", "Hayber, Medine'nin kuzeyinde Yahudi kabilelerinin güçlü kalelerinin bulunduğu bir vahaydı. Kuşatma sonunda kaleler fethedildi; Hz. Peygamber'in \"Sancağı yarın Allah'ı ve Resûlünü seven birine vereceğim\" buyurarak sancağı Hz. Ali'ye verdiği sahih kaynaklarda geçer (Buhârî, Megâzî)."),
    ("Sonuçları", "Hayber halkı topraklarında kalarak ürünün yarısını vermek şartıyla anlaşma yaptı (Buhârî, Müzâraa). Medine'ye yönelik tehdit sona erdi."),
], [], "Fetih tarihi için Muharrem 7 yaygın kabuldür.", [B("Megâzî", "Hayber gazvesi"), B("Müzâraa", "Hayber arazisi")]))

S.append(topic(d, 11, "mekke_fethi", "Mekke'nin Fethi", "Ramazan 8 / Ocak 630: Mekke büyük ölçüde savaşsız fethedildi; genel af ilan edildi.", [
    ("Olayın nedenleri", "Kureyş'in müttefiki Benî Bekir'in, Müslümanların müttefiki Huzâa'ya saldırması ve Kureyş'in buna destek vermesiyle Hudeybiye Antlaşması bozuldu."),
    ("Olayın gelişimi", "Hz. Peygamber yaklaşık on bin kişilik bir orduyla Mekke'ye yürüdü; şehre büyük ölçüde çatışmasız girildi. Kâbe'deki putları \"Hak geldi, batıl yok oldu\" (İsrâ 17:81) ayetini okuyarak kırdı (Buhârî, Megâzî)."),
    ("Sonuçları", "Yıllarca düşmanlık eden Mekkelilere genel af ilan edildi; Mekke halkının büyük kısmı Müslüman oldu."),
    ("İlgili ayetler", "- İsrâ 17:81\n- Nasr 110:1–3\n- Fetih 48:27"),
], ["17:81", "110:1"], "Fethe katılanların sayısı için on bin yaygın rakamdır.", [B("Megâzî", "Mekke'nin fethi")]))

S.append(topic(d, 12, "huneyn", "Huneyn Seferi", "Şevval 8 / 630: Hevâzin ve Sakîf kabilelerine karşı, ilk bozgunun ardından kazanılan zafer.", [
    ("Olayın gelişimi", "Sayılarına güvenen Müslümanlar Huneyn vadisinde ani bir pusuyla dağıldı; Hz. Peygamber ve yanındaki küçük bir grubun direnişiyle ordu toparlandı ve zafer kazanıldı (Tevbe 9:25–26). Ardından Taif kuşatıldı."),
    ("Sonuçları", "Ci'râne'de ganimetler paylaştırıldı; Ensar'ın kırgınlığı üzerine Hz. Peygamber onlara yaptığı etkili konuşmayla gönüllerini aldı (Buhârî, Megâzî)."),
    ("İlgili ayetler", "- Tevbe 9:25–27"),
], ["9:25"], "", [B("Megâzî", "Huneyn ve Taif gazveleri")]))

S.append(topic(d, 13, "tebuk", "Tebük Seferi", "Recep 9 / Ekim 630: Bizans tehdidine karşı zor şartlarda yapılan ve savaşsız sonuçlanan sefer.", [
    ("Olayın gelişimi", "Sıcak, kıtlık ve uzak mesafe nedeniyle \"zorluk ordusu\" (ceyşü'l-usre) diye anılan ordu Tebük'e kadar gitti; Bizans ordusuyla karşılaşma olmadı. Bölgedeki bazı kabile ve şehirlerle antlaşmalar yapıldı."),
    ("Sonuçları", "Tevbe suresinin büyük kısmı bu seferle ilgilidir; mazeretsiz geri kalan üç sahâbînin tövbesi Ka'b b. Mâlik'in uzun rivayetinde anlatılır (Buhârî, Megâzî; Tevbe 9:118)."),
    ("İlgili ayetler", "- Tevbe 9:38–59, 9:81–96, 9:117–118"),
], ["9:38", "9:118"], "", [B("Megâzî", "Tebük gazvesi ve Ka'b b. Mâlik'in rivayeti")]))

S.append(topic(d, 14, "yayilma", "İslam'ın Arap Yarımadası'nda Yayılması", "Hicretin 9. yılında yarımadanın dört bir yanından heyetler geldi (Senetü'l-vüfûd).", [
    ("Olayın gelişimi", "Hudeybiye'den sonra çevre hükümdarlarına davet mektupları gönderilmişti. Mekke'nin fethinden sonra kabileler heyetler hâlinde Medine'ye gelerek Müslüman oldu. 9. yılda Hz. Ebûbekir hac emiri olarak gönderildi ve Berâe (Tevbe) suresinin ilk ayetleri ilan edildi."),
    ("Sonuçları", "Arap Yarımadası'nın büyük bölümü İslam'ın hâkimiyetine girdi; insanlar \"bölük bölük\" İslam'a girdi (Nasr 110:2)."),
    ("İlgili ayetler", "- Nasr 110:1–3\n- Tevbe 9:1–3"),
], ["110:2", "9:1"], "Gelen heyetlerin sayısı ve tarihleri kaynaklarda farklılık gösterir."))

S.append(topic(d, 15, "veda_hacci", "Veda Haccı", "Zilhicce 10 / Mart 632: Hz. Peygamber'in yaptığı tek hac; haccın uygulamalarını bizzat gösterdi.", [
    ("Olayın gelişimi", "On binlerce Müslümanla Mekke'ye gitti ve haccın bütün menâsikini uygulayarak gösterdi: \"Hac ibadetinizi benden alın\" (Müslim, Hac). Arafat'ta \"Bugün dininizi kemale erdirdim\" ayeti indi (Mâide 5:3; Buhârî, Îmân)."),
    ("Sonuçları", "Haccın uygulama esasları netleşti; bu hac, Hz. Peygamber'in ümmetiyle vedalaşması olarak anıldı."),
    ("İlgili ayetler", "- Mâide 5:3\n- Bakara 2:196–203"),
], ["5:3", "2:196"], "Katılanların sayısı için yaklaşık yüz bin gibi farklı tahminler vardır.", [M("Hac", "Câbir b. Abdullah'ın uzun hadisi"), B("Îmân", "Mâide 5:3'ün Arafat'ta inişi")]))

S.append(topic(d, 16, "veda_hutbesi", "Veda Hutbesi", "Arafat ve Mina'da yapılan, insan haklarına dair temel ilkeleri içeren hutbeler.", [
    ("İçeriği", "Can, mal ve namusun dokunulmaz olduğu; cahiliye dönemine ait faizin ve kan davalarının kaldırıldığı; kadınların haklarına riayet edilmesi gerektiği ve Allah'ın Kitabı'na sarılanların sapmayacağı bildirildi (Müslim, Hac). Mina'daki hutbede \"Kanlarınız ve mallarınız birbirinize haramdır\" uyarısı tekrarlandı (Buhârî, Hac)."),
    ("Sonuçları", "Hutbe, İslam'ın insan onuru, adalet ve kardeşlik ilkelerinin özlü bir beyanı olarak kabul edilir."),
], [], "Hutbenin bölümleri farklı rivayetlerde parça parça gelir; tek bir metin hâlinde dolaşan bazı uzun versiyonlarda sıhhati tartışmalı ifadeler bulunur. Müslim'deki rivayette \"Allah'ın Kitabı\", bazı diğer rivayetlerde \"Kitap ve sünnet\" ifadesi geçer.", [M("Hac", "Câbir b. Abdullah'ın hadisi"), B("Hac", "Mina hutbesi")]))

S.append(topic(d, 17, "vefat", "Hz. Muhammed'in Vefatı", "Rebîülevvel 11 / Haziran 632: Medine'de, Hz. Âişe'nin odasında vefat etti.", [
    ("Olayın gelişimi", "Veda Haccı'ndan döndükten bir süre sonra hastalandı; son günlerinde namazları Hz. Ebûbekir'in kıldırmasını istedi. Pazartesi günü vefat etti."),
    ("Sonuçları", "Vefatı haberiyle sarsılan Müslümanlara Hz. Ebûbekir \"Kim Muhammed'e tapıyorsa bilsin ki o ölmüştür; kim Allah'a ibadet ediyorsa bilsin ki Allah diridir\" diyerek Âl-i İmrân 3:144'ü okudu (Buhârî, Megâzî). Mescid-i Nebevî'nin yanındaki odasına defnedildi."),
    ("İlgili ayetler", "- Âl-i İmrân 3:144\n- Zümer 39:30"),
], ["3:144", "39:30"], "Vefat günü için 12 Rebîülevvel yaygın kabuldür; kaynaklarda ayın farklı günleri de nakledilir.", [B("Megâzî", "Hz. Peygamber'in hastalığı ve vefatı")]))

S.append(topic(d, 18, "miras", "Bıraktığı Miras", "Kur'an, sünnet ve onun örnekliğinde şekillenen bir ümmet.", [
    ("Dinî miras", "Kur'an-ı Kerim'i ve onu hayata nasıl geçireceğini gösteren sünneti bıraktı. Kendisi mal mülk miras bırakmadığını bildirmiştir (Buhârî, Ferâiz)."),
    ("Toplumsal miras", "Kabile bağı yerine iman kardeşliğine dayanan bir toplum, mescit merkezli eğitim, adalet ve istişare ilkeleri ile merhamet ve güzel ahlak örnekliği."),
    ("İlgili ayetler", "- Ahzâb 33:21\n- Hucurât 49:10, 49:13"),
], ["33:21", "49:13"], "", [B("Ferâiz", "peygamberlerin mal miras bırakmaması")]))

INTROS = {"mekke": ("siy_mekke_00", "Hz. Muhammed: Mekke Dönemi (Genel Bakış)"), "medine": ("siy_medine_00", "Hz. Muhammed: Medine Dönemi (Genel Bakış)")}
