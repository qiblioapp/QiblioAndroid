"""25 Peygamber (§8). Her sayfa ders kitabı başlıklarına göre yazılır; yazılmamış başlıklar uygulamada
"hazırlanıyor" olarak listelenir. Ayet numaraları Diyanet meal numaralandırmasına (Kûfe sayımı) göredir."""

def src(name):
    return [
        {"title": "Kur'an-ı Kerim", "note": "metinde verilen sure ve ayetler"},
        {"title": "Türkiye Diyanet Vakfı İslâm Ansiklopedisi (TDV İA)", "note": f"{name} maddesi"},
        {"title": "Diyanet İşleri Başkanlığı, Kur'an Yolu Türkçe Meal ve Tefsir", "note": "ilgili ayetlerin tefsiri"},
    ]

def lesson(order, key, title, summary, sections, refs, note, ansiklopedi):
    body = "\n\n".join(f"## {h}\n{t}" for h, t in sections)
    return {"id": f"pro_{order:02d}_{key}", "category": "prophets", "order": order, "title": title, "summary": summary,
            "body": body, "madhhab": note, "sources": src(ansiklopedi), "quran_refs": refs}

P = []
P.append(lesson(1, "adem", "Hz. Âdem", "İlk insan ve ilk peygamber; tövbenin ve insanın yeryüzündeki sorumluluğunun örneği.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Âdem (آدم) adıyla geçer. İslam kaynaklarında insanlığın atası anlamında \"Ebü'l-beşer\" ve \"Safiyyullah\" (Allah'ın seçtiği) diye anılır."),
    ("Yaşadığı dönem", "İlk insan olarak kabul edilir. Yaşadığı zaman ve yeryüzüne indirildiği yer hakkında Kur'an'da ve sahih hadislerde kesin bir bilgi yoktur."),
    ("Tebliğ ettiği mesajlar", "Kur'an, Allah'ın yeryüzünde bir halife yaratacağını bildirdiğini, Âdem'e isimlerin hepsini öğrettiğini ve meleklerin ona secde etmesini emrettiğini anlatır (Bakara 2:30–34). Yasak ağaçtan yedikten sonra Âdem ile eşi tövbe etmiş, Allah tövbelerini kabul etmiştir (Bakara 2:37; A'râf 7:23)."),
    ("Kur'an'da geçtiği ayetler", "- Bakara 2:30–39\n- Âl-i İmrân 3:33, 3:59\n- A'râf 7:11–25\n- Tâhâ 20:115–123\n- Sâd 38:71–85"),
    ("Hayatından çıkarılacak dersler", "- Hata eden insanın yolu, ısrar değil tövbedir.\n- Kibir (İblis'in secdeden kaçınması) insanı haktan uzaklaştırır.\n- İlim, insanı meleklere karşı üstün kılan bir lütuf olarak anlatılır."),
    ("Öğrenme notları", "- Kur'an'da eşinin adı geçmez; \"Havva\" adı hadis ve tarih kaynaklarından gelir.\n- Cennetten çıkış kıssası Kur'an'da birkaç surede farklı yönleriyle anlatılır."),
], ["2:30", "7:11", "20:115", "38:71"], "Âdem'in yaşadığı dönem, ömrü ve yeryüzündeki ilk yeri hakkında anlatılan ayrıntılar Kur'an'a değil, sıhhat derecesi farklı rivayetlere dayanır; kesin bilgi gibi sunulmamalıdır.", "ÂDEM"))

P.append(lesson(2, "idris", "Hz. İdrîs", "Kur'an'da sıddîk bir peygamber ve sabredenlerden biri olarak övülen peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da İdrîs (إدريس) adıyla iki yerde geçer. Bazı müfessirler onu Tevrat'taki Ahnûh (Enoh) ile aynı kişi saymıştır; bu bir yorumdur ve kesin değildir."),
    ("Yaşadığı dönem", "Kur'an'da yaşadığı dönem bildirilmez. Kaynakların çoğu onu Âdem ile Nûh arasında yaşamış kabul eder; bu bilgi rivayete dayanır."),
    ("Tebliğ ettiği mesajlar", "Kur'an onu \"çok doğru sözlü bir peygamber\" (sıddîk nebî) olarak tanıtır ve \"yüce bir mekâna\" yükseltildiğini bildirir (Meryem 19:56–57). Enbiyâ suresinde sabredenler ve salihler arasında sayılır (21:85–86)."),
    ("Kur'an'da geçtiği ayetler", "- Meryem 19:56–57\n- Enbiyâ 21:85–86"),
    ("Hayatından çıkarılacak dersler", "- Doğru sözlülük (sıdk) peygamberlerin temel vasfıdır.\n- Sabır, Kur'an'ın peygamberleri överken en çok vurguladığı erdemlerdendir."),
    ("Öğrenme notları", "- Yazıyı ve dikişi ilk kullanan kişi olduğuna dair bilgiler zayıf rivayetlere dayanır.\n- \"Yüce mekâna yükseltilme\" ifadesi müfessirlerce manevî derece veya göğe yükseltilme şeklinde farklı yorumlanmıştır."),
], ["19:56", "21:85"], "Hz. İdrîs hakkında Kur'an'daki bilgi çok kısadır; yaşadığı yer, dönem ve hayatına dair ayrıntılar rivayetlere dayanır ve tartışmalıdır.", "İDRÎS"))

P.append(lesson(3, "nuh", "Hz. Nûh", "Kavmini uzun yıllar sabırla tevhide çağıran ve tufandan sonra insanlığın yeniden çoğaldığı kabul edilen peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Nûh (نوح) adıyla geçer; adını taşıyan bir sure (Nûh suresi, 71) vardır. Kaynaklarda \"Neciyyullah\" (Allah'ın kurtardığı) diye de anılır. Ülü'l-azm (azim sahibi) peygamberlerden sayılır (Ahkâf 46:35; Ahzâb 33:7)."),
    ("Yaşadığı dönem", "Yaşadığı dönem kesin olarak bilinmez. Kur'an kavmi arasında \"bin yıldan elli yıl eksik\" kaldığını bildirir (Ankebût 29:14)."),
    ("Tebliğ ettiği mesajlar", "Kavmini yalnız Allah'a kulluğa, puta tapmayı bırakmaya ve bağışlanma dilemeye çağırdı (Nûh 71:1–10). Kavminin ileri gelenleri onu yalanladı; davetini gece gündüz, gizli ve açık sürdürdüğünü anlattığı dua Nûh suresindedir (71:5–9)."),
    ("Önemli hayat olayları", "Allah'ın emriyle gemiyi yaptı; tufanda iman edenlerle birlikte kurtuldu, iman etmeyen oğlu boğulanlar arasında kaldı (Hûd 11:36–48). Gemi Cûdî üzerine oturdu (Hûd 11:44)."),
    ("Kur'an'da geçtiği ayetler", "- A'râf 7:59–64\n- Yûnus 10:71–73\n- Hûd 11:25–49\n- Mü'minûn 23:23–30\n- Şuarâ 26:105–122\n- Ankebût 29:14–15\n- Kamer 54:9–16\n- Nûh 71:1–28"),
    ("Hayatından çıkarılacak dersler", "- Davette sabır ve süreklilik: sonuç Allah'a aittir.\n- Kurtuluş soy bağına değil imana bağlıdır (Hûd 11:45–46)."),
    ("Öğrenme notları", "- Cûdî'nin yeri konusunda farklı görüşler vardır.\n- Tufanın bütün yeryüzünü mü yoksa Nûh kavminin bölgesini mi kapsadığı tartışmalıdır."),
], ["7:59", "11:25", "23:23", "26:105", "29:14", "71:1"], "Tufanın tarihi, kapsamı ve geminin oturduğu yerle ilgili ayrıntılar kesin değildir; farklı görüşler bulunmaktadır.", "NÛH"))

P.append(lesson(4, "hud", "Hz. Hûd", "Güçleriyle büyüklenen Âd kavmine gönderilen peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Hûd (هود) adıyla geçer; 11. sure onun adını taşır. Âd kavminin \"kardeşi\" olarak anılır (A'râf 7:65)."),
    ("Yaşadığı dönem", "Nûh'tan sonra yaşadığı anlaşılmaktadır (A'râf 7:69); kesin tarih bilinmez. Âd kavmi Kur'an'da Ahkâf'ta yaşamış bir kavim olarak geçer (Ahkâf 46:21); bu bölge genellikle Güney Arabistan'da gösterilir."),
    ("Tebliğ ettiği mesajlar", "Kavmini yalnız Allah'a kulluğa, bağışlanma dilemeye ve tövbeye çağırdı (Hûd 11:50–52). Kavmi \"Bizden daha güçlü kim var?\" diyerek büyüklendi (Fussilet 41:15)."),
    ("Kur'an'da geçtiği ayetler", "- A'râf 7:65–72\n- Hûd 11:50–60\n- Şuarâ 26:123–140\n- Fussilet 41:15–16\n- Ahkâf 46:21–26"),
    ("Hayatından çıkarılacak dersler", "- Güç ve servet, insanı Allah'a karşı müstağni kılmamalıdır.\n- Peygamberler kavimlerinden ücret istemez (Şuarâ 26:127)."),
    ("Öğrenme notları", "- Âd kavminin şiddetli bir rüzgârla helak edildiği bildirilir (Hâkka 69:6–7).\n- Fecr suresinde geçen \"İrem\" adının Âd ile ilişkisi müfessirlerce farklı yorumlanmıştır."),
], ["7:65", "11:50", "26:123", "46:21"], "Âd kavminin yaşadığı yer ve dönem kesin değildir; arkeolojik tespitler tartışmalıdır.", "HÛD"))

P.append(lesson(5, "salih", "Hz. Sâlih", "Semûd kavmine gönderilen ve mucizesi dişi deve olan peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Sâlih (صالح) adıyla geçer; Semûd kavminin \"kardeşi\" olarak anılır (A'râf 7:73)."),
    ("Yaşadığı dönem", "Âd kavminden sonra yaşadığı bildirilir (A'râf 7:74). Semûd kavminin yurdu Kur'an'da Hicr olarak geçer (Hicr 15:80); bu bölge Kuzeybatı Arabistan'da, bugünkü el-Ulâ yakınlarında gösterilir."),
    ("Tebliğ ettiği mesajlar", "Kavmini tevhide çağırdı ve onlara Allah'ın devesini (nâkatullah) bir mucize olarak gösterdi; deveye kötülük etmemelerini istedi (A'râf 7:73; Hûd 11:64). Kavmi deveyi kesince helak edildi (Şems 91:11–15)."),
    ("Mucizeleri", "Kur'an'da \"Allah'ın devesi\" olarak anılan dişi deve onun mucizesidir (A'râf 7:73; Hûd 11:64; Şuarâ 26:155)."),
    ("Kur'an'da geçtiği ayetler", "- A'râf 7:73–79\n- Hûd 11:61–68\n- Hicr 15:80–84\n- Şuarâ 26:141–159\n- Neml 27:45–53\n- Şems 91:11–15"),
    ("Hayatından çıkarılacak dersler", "- Açık delile rağmen inkârda ısrar, helake götürür.\n- Toplumun azgın bir azınlığının suçuna sessiz kalmak da sorumluluk doğurur (Şems 91:12–14)."),
    ("Öğrenme notları", "- Hz. Peygamber'in Tebük yolunda Hicr bölgesinden geçerken ashabını uyardığı sahih kaynaklarda nakledilir (Buhârî, Enbiyâ)."),
], ["7:73", "11:61", "15:80", "26:141", "27:45", "91:11"], "Semûd kavminin yaşadığı dönem kesin değildir; bölgenin el-Ulâ/Medâin-i Sâlih ile özdeşleştirilmesi yaygın bir kabuldür.", "SÂLİH"))

P.append(lesson(6, "ibrahim", "Hz. İbrâhîm", "Tevhidin büyük önderi, Halîlullah; Kâbe'yi oğlu İsmâil ile birlikte inşa eden peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da İbrâhîm (إبراهيم) adıyla geçer; 14. sure onun adını taşır. \"Allah İbrâhîm'i dost edindi\" (Nisâ 4:125) ayetinden dolayı \"Halîlullah\" diye anılır. Ülü'l-azm peygamberlerdendir."),
    ("Yaşadığı dönem", "Kesin tarih bilinmemekle birlikte genellikle MÖ 2. binyılın başlarında yaşadığı kabul edilir. Doğum yeri olarak Mezopotamya'daki Ur şehri ve Urfa gibi farklı yerler gösterilir."),
    ("Tebliğ ettiği mesajlar", "Babası ve kavmini putları bırakmaya çağırdı (En'âm 6:74; Enbiyâ 21:52–57), putları kırdı ve ateşe atıldı; Allah ateşi onun için serin ve esenlik kıldı (Enbiyâ 21:68–69). Oğlu İsmâil ile Kâbe'nin temellerini yükseltti (Bakara 2:127). Kur'an onun dinini \"hanif\" olarak tanımlar (Âl-i İmrân 3:67)."),
    ("Mucizeleri", "Ateşin onu yakmaması Kur'an'da bildirilir (Enbiyâ 21:69)."),
    ("Kur'an'da geçtiği ayetler", "- Bakara 2:124–131, 2:258, 2:260\n- Âl-i İmrân 3:65–68\n- En'âm 6:74–83\n- Hûd 11:69–76\n- İbrâhîm 14:35–41\n- Meryem 19:41–50\n- Enbiyâ 21:51–73\n- Sâffât 37:83–113"),
    ("Hayatından çıkarılacak dersler", "- Akıl ve gözlemle tevhide ulaşma (En'âm 6:75–79).\n- Allah'a tam teslimiyet ve tevekkül (Sâffât 37:102–107).\n- Ailesi ve soyu için dua (İbrâhîm 14:35–41)."),
    ("Öğrenme notları", "- Hac ibadetinin birçok uygulaması Hz. İbrâhîm ve ailesinin hatırasıyla ilişkilidir.\n- Namazlarda okunan salavatta (Salli-Bârik) adı geçer."),
], ["2:124", "6:74", "14:35", "19:41", "21:51", "37:83"], "Hz. İbrâhîm'in yaşadığı tarih ve doğum yeri kesin değildir; kaynaklarda farklı görüşler vardır.", "İBRÂHİM"))

P.append(lesson(7, "lut", "Hz. Lût", "Hz. İbrâhîm'e iman eden ve ahlaki çöküntü içindeki kavmini uyaran peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Lût (لوط) adıyla geçer. Hz. İbrâhîm'e iman ettiği bildirilir (Ankebût 29:26); kaynaklarda onun yeğeni olduğu nakledilir."),
    ("Yaşadığı dönem", "Hz. İbrâhîm'in çağdaşıdır. Kavminin yaşadığı şehirler (Sedûm/Sodom ve çevresi) genellikle Lut Gölü (Ölü Deniz) çevresinde gösterilir."),
    ("Tebliğ ettiği mesajlar", "Kavmini, daha önce hiç kimsenin yapmadığı hayâsızlıktan ve yol kesme gibi kötülüklerden vazgeçmeye çağırdı (A'râf 7:80–81; Ankebût 29:28–29). Kavmi uyarıyı reddetti ve helak edildi; eşi de geride kalanlar arasındaydı (A'râf 7:83)."),
    ("Kur'an'da geçtiği ayetler", "- A'râf 7:80–84\n- Hûd 11:77–83\n- Hicr 15:57–77\n- Şuarâ 26:160–175\n- Neml 27:54–58\n- Ankebût 29:26–35"),
    ("Hayatından çıkarılacak dersler", "- Toplumsal ahlaki bozulmaya karşı sabırla uyarmak peygamber vazifesidir.\n- Yakınlık değil iman ve amel kurtarır (Lût'un eşi örneği)."),
    ("Öğrenme notları", "- Helak edilen şehirlerin kalıntılarının konumu tartışmalıdır."),
], ["7:80", "11:77", "15:57", "26:160", "29:26"], "Kavminin şehirlerinin tam yeri ve dönemi kesin değildir.", "LÛT"))

P.append(lesson(8, "ismail", "Hz. İsmâil", "Hz. İbrâhîm'in oğlu; Kâbe'nin inşasında babasına yardım eden, sözüne sadık peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da İsmâil (إسماعيل) adıyla geçer. \"Sözüne sadık\" (sâdıku'l-va'd) olarak övülür (Meryem 19:54). Arapların bir kısmının onun soyundan geldiği kabul edilir."),
    ("Yaşadığı dönem", "Hz. İbrâhîm'in büyük oğludur; annesi Hâcer'dir. Mekke vadisine annesiyle birlikte yerleştirildiği nakledilir (İbrâhîm 14:37 ile ilişkilendirilir)."),
    ("Tebliğ ettiği mesajlar", "Ailesine namazı ve zekâtı emrederdi ve Rabbinin rızasını kazanmıştı (Meryem 19:55). Babasıyla birlikte Kâbe'nin temellerini yükseltti ve dua etti (Bakara 2:127–129)."),
    ("Kur'an'da geçtiği ayetler", "- Bakara 2:125–129, 2:133, 2:136\n- İbrâhîm 14:37–39\n- Meryem 19:54–55\n- Enbiyâ 21:85\n- Sâffât 37:101–107"),
    ("Hayatından çıkarılacak dersler", "- Söz verdiğinde sadakat.\n- Allah'ın emrine teslimiyet ve sabır (Sâffât 37:102)."),
    ("Öğrenme notları", "- Sâffât 37:101–107'de kurban edilmek istenen oğlun adı geçmez. İslam âlimlerinin çoğunluğuna göre bu oğul İsmâil'dir; İshâk olduğunu söyleyenler de vardır."),
], ["2:127", "14:37", "19:54", "37:101"], "Kurban kıssasındaki oğlun kimliği Kur'an'da açıkça belirtilmez; çoğunluk görüşü İsmâil'dir.", "İSMÂİL"))

P.append(lesson(9, "ishak", "Hz. İshâk", "Hz. İbrâhîm'e müjdelenen oğul; İsrâiloğulları peygamberlerinin atası.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da İshâk (إسحاق) adıyla geçer."),
    ("Yaşadığı dönem", "Hz. İbrâhîm ile Sâre'nin oğludur; doğumu, ileri yaşlarındaki ebeveynine meleklerce müjdelenmiştir (Hûd 11:71–72; Zâriyât 51:28–30)."),
    ("Tebliğ ettiği mesajlar", "Salihlerden bir peygamber olarak müjdelendiği (Sâffât 37:112) ve Allah'ın emriyle doğru yolu gösteren önderlerden kılındığı bildirilir (Enbiyâ 21:72–73)."),
    ("Kur'an'da geçtiği ayetler", "- Hûd 11:71–72\n- Meryem 19:49\n- Enbiyâ 21:72–73\n- Sâffât 37:112–113\n- Zâriyât 51:28–30"),
    ("Hayatından çıkarılacak dersler", "- Allah'ın müjdesi insanın beklentilerinin ötesindedir; ümit kesilmemelidir.\n- Salih bir neslin yetişmesi bir nimettir."),
    ("Öğrenme notları", "- Oğlu Ya'kûb'dur; İsrâiloğulları peygamberleri bu soydan gelir."),
], ["11:71", "19:49", "21:72", "37:112"], "Hz. İshâk'ın hayatına dair Kur'an'daki bilgi sınırlıdır; ayrıntılar rivayet ve tarih kaynaklarına dayanır.", "İSHAK"))

P.append(lesson(10, "yakub", "Hz. Ya'kûb", "Hz. İshâk'ın oğlu; İsrâil diye de anılan, oğlu Yûsuf'un ayrılığına sabreden peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Ya'kûb (يعقوب) adıyla geçer. Müfessirlerin çoğuna göre Âl-i İmrân 3:93'te geçen \"İsrâil\" Hz. Ya'kûb'dur; İsrâiloğulları onun soyudur."),
    ("Yaşadığı dönem", "Hz. İbrâhîm'in torunu, Hz. İshâk'ın oğludur. Ömrünün son döneminde ailesiyle birlikte Mısır'a, oğlu Yûsuf'un yanına gittiği anlatılır (Yûsuf 12:99–100)."),
    ("Tebliğ ettiği mesajlar", "Ölüm döşeğinde oğullarına yalnızca Allah'a kulluk etmeyi vasiyet etti (Bakara 2:132–133). Yûsuf'u kaybettiğinde \"güzel bir sabır\" (sabrun cemîl) gösterdi (Yûsuf 12:18, 12:83)."),
    ("Kur'an'da geçtiği ayetler", "- Bakara 2:132–133, 2:136\n- Âl-i İmrân 3:93\n- Yûsuf 12:4–18, 12:83–100\n- Meryem 19:49\n- Enbiyâ 21:72"),
    ("Hayatından çıkarılacak dersler", "- Musibet anında şikâyeti yalnız Allah'a arz etmek (Yûsuf 12:86).\n- Allah'ın rahmetinden ümit kesilmez (Yûsuf 12:87)."),
    ("Öğrenme notları", "- On iki oğlu İsrâiloğullarının on iki kabilesinin (esbât) atası kabul edilir."),
], ["2:132", "12:4", "12:83", "21:72"], "Ya'kûb'un hayatına dair ayrıntıların bir kısmı Kitâb-ı Mukaddes kaynaklıdır; Kur'an'da geçmeyen bilgiler dikkatle okunmalıdır.", "YA'KÛB"))

P.append(lesson(11, "yusuf", "Hz. Yûsuf", "Kıssası Kur'an'da \"en güzel kıssa\" olarak anılan; iffeti, sabrı ve affediciliğiyle örnek peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Yûsuf (يوسف) adıyla geçer; 12. sure onun adını taşır ve kıssası \"ahsenü'l-kasas\" (en güzel kıssa) diye tanıtılır (Yûsuf 12:3)."),
    ("Yaşadığı dönem", "Hz. Ya'kûb'un oğludur. Hayatının önemli bölümü Mısır'da geçmiştir; hangi hanedan döneminde yaşadığı kesin değildir."),
    ("Önemli hayat olayları", "Kardeşlerinin kıskançlığıyla kuyuya atıldı, köle olarak Mısır'a satıldı (Yûsuf 12:8–21). Azîz'in karısının iftirasıyla zindana girdi (12:23–35). Kralın rüyasını yorumlayarak hazinelerin başına getirildi (12:43–56) ve sonunda ailesine kavuştu (12:99–100)."),
    ("Tebliğ ettiği mesajlar", "Zindan arkadaşlarını tek olan Allah'a kulluğa çağırdı (Yûsuf 12:37–40)."),
    ("Kur'an'da geçtiği ayetler", "- Yûsuf 12:1–111\n- En'âm 6:84\n- Ğâfir (Mü'min) 40:34"),
    ("Hayatından çıkarılacak dersler", "- İffet ve ahlak, bedeli ağır olsa da korunur (Yûsuf 12:33).\n- Güç kazanınca affetmek: \"Bugün size kınama yok\" (12:92).\n- Sabır ve takvanın sonu güzeldir (12:90)."),
    ("Öğrenme notları", "- Rüya ve rüya yorumu kıssanın ana temalarındandır.\n- Azîz'in karısının adı Kur'an'da geçmez."),
], ["12:3", "12:23", "12:92", "40:34"], "Hz. Yûsuf'un Mısır'daki dönemiyle ilgili tarihlendirmeler kesin değildir.", "YÛSUF"))

P.append(lesson(12, "eyyub", "Hz. Eyyûb", "Ağır sınavlar karşısında gösterdiği sabırla örnek gösterilen peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Eyyûb (أيوب) adıyla geçer. \"Biz onu sabırlı bulduk; ne güzel kuldu!\" (Sâd 38:44) ayetiyle övülür."),
    ("Yaşadığı dönem", "Yaşadığı dönem ve yer Kur'an'da bildirilmez; kaynaklarda farklı görüşler vardır."),
    ("Önemli hayat olayları", "Hastalık ve sıkıntıya uğradığında Rabbine yalnızca \"Bana bu dert dokundu, sen merhametlilerin en merhametlisisin\" diye dua etti (Enbiyâ 21:83). Allah duasını kabul etti, sıkıntısını giderdi ve ailesini ona geri verdi (Enbiyâ 21:84; Sâd 38:41–43)."),
    ("Kur'an'da geçtiği ayetler", "- Nisâ 4:163\n- En'âm 6:84\n- Enbiyâ 21:83–84\n- Sâd 38:41–44"),
    ("Hayatından çıkarılacak dersler", "- Sabır, Allah'a şikâyetle çelişmez; dertleri O'na arz etmek ibadettir.\n- Sıkıntı, imanın sınandığı bir imtihandır."),
    ("Öğrenme notları", "- Hastalığının türü ve süresine dair yaygın anlatımların çoğu zayıf rivayetlere dayanır; Kur'an ayrıntı vermez."),
], ["21:83", "38:41"], "Hastalığının ayrıntıları ve süresi hakkındaki anlatımlar kesin değildir; Kur'an'da yer almaz.", "EYYÛB"))

P.append(lesson(13, "suayb", "Hz. Şuayb", "Medyen halkını ölçü ve tartıda adalete çağıran peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Şuayb (شعيب) adıyla geçer; Medyen halkının \"kardeşi\" olarak anılır (A'râf 7:85). Şuarâ suresinde Eyke halkına da gönderildiği anlatılır (26:176–177)."),
    ("Yaşadığı dönem", "Medyen bölgesi genellikle Akabe Körfezi'nin doğusunda, Kuzeybatı Arabistan'da gösterilir. Dönemi kesin değildir."),
    ("Tebliğ ettiği mesajlar", "Tevhide, ölçü ve tartıyı tam yapmaya, insanların mallarını eksiltmemeye ve yeryüzünde bozgunculuk yapmamaya çağırdı (A'râf 7:85; Hûd 11:84–85)."),
    ("Kur'an'da geçtiği ayetler", "- A'râf 7:85–93\n- Hûd 11:84–95\n- Şuarâ 26:176–191\n- Ankebût 29:36–37"),
    ("Hayatından çıkarılacak dersler", "- Ekonomik dürüstlük dinin bir parçasıdır.\n- \"Gücüm yettiğince ıslahtan başka bir şey istemiyorum\" (Hûd 11:88)."),
    ("Öğrenme notları", "- Hz. Mûsâ'nın Medyen'de yanına sığındığı ve kızıyla evlendiği ihtiyarın (Kasas 28:22–28) Şuayb olup olmadığı tartışmalıdır; Kur'an bu kişinin adını vermez."),
], ["7:85", "11:84", "26:176", "29:36"], "Mûsâ'nın kayınpederinin Şuayb olduğu görüşü yaygın olmakla birlikte kesin değildir.", "ŞUAYB"))

P.append(lesson(14, "musa", "Hz. Mûsâ", "Firavun'a karşı İsrâiloğullarını kurtaran, Allah'ın kendisiyle konuştuğu ve Tevrat verilen peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Mûsâ (موسى) adıyla geçer ve adı Kur'an'da en çok geçen peygamberdir. \"Allah Mûsâ ile gerçekten konuştu\" (Nisâ 4:164) ayeti nedeniyle \"Kelîmullah\" diye anılır. Ülü'l-azm peygamberlerdendir; kendisine Tevrat verilmiştir."),
    ("Yaşadığı dönem", "Mısır'da doğdu; hangi Firavun döneminde yaşadığı kesin değildir (genellikle MÖ 13. yüzyıl civarı gösterilir)."),
    ("Önemli hayat olayları", "Bebekken annesi tarafından nehre bırakıldı ve Firavun'un sarayında büyüdü (Kasas 28:7–13). Medyen'e gitti, Tûr'da vahiy aldı (Tâhâ 20:9–36), Firavun'u tevhide çağırdı; İsrâiloğulları ile denizin yarılmasıyla kurtuldu (Şuarâ 26:52–66). Tûr'da Tevrat levhaları verildi (A'râf 7:142–145)."),
    ("Mucizeleri", "Asâsının yılana dönüşmesi ve elinin bembeyaz parlaması (Tâhâ 20:17–22), denizin yarılması (Şuarâ 26:63) ve dokuz açık mucize (İsrâ 17:101) Kur'an'da bildirilir."),
    ("Kur'an'da geçtiği ayetler", "- Bakara 2:49–74\n- A'râf 7:103–162\n- Yûnus 10:75–92\n- Tâhâ 20:9–98\n- Şuarâ 26:10–68\n- Kasas 28:3–46\n- Kehf 18:60–82"),
    ("Hayatından çıkarılacak dersler", "- Zalime karşı hakkı \"yumuşak sözle\" söylemek (Tâhâ 20:44).\n- İlim yolculuğunda tevazu (Hızır kıssası, Kehf 18:60–82).\n- Görevi için yardımcı istemek ve dua etmek (Tâhâ 20:25–32)."),
    ("Öğrenme notları", "- Kehf suresindeki \"salih kul\" Kur'an'da adlandırılmaz; hadislerde Hızır olarak geçer (Buhârî, İlim)."),
], ["2:49", "7:103", "20:9", "26:10", "28:3", "18:60"], "Hz. Mûsâ'nın yaşadığı dönem ve Firavun'un kimliği kesin olarak bilinmemektedir.", "MÛSÂ"))

P.append(lesson(15, "harun", "Hz. Hârûn", "Hz. Mûsâ'nın kardeşi ve yardımcısı olarak peygamberlik verilen peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Hârûn (هارون) adıyla geçer. Hz. Mûsâ'nın kardeşidir ve onun duası üzerine yardımcısı (vezir) kılınmıştır (Tâhâ 20:29–36)."),
    ("Yaşadığı dönem", "Hz. Mûsâ ile aynı dönemde Mısır'da ve sonrasında İsrâiloğulları arasında yaşadı."),
    ("Tebliğ ettiği mesajlar", "Mûsâ ile birlikte Firavun'a gönderildi (Tâhâ 20:42–48). Mûsâ Tûr'a gittiğinde kavmin başında kaldı; buzağıya tapanları uyardı (Tâhâ 20:90)."),
    ("Kur'an'da geçtiği ayetler", "- A'râf 7:142, 7:150–151\n- Tâhâ 20:29–36, 20:90–94\n- Meryem 19:53\n- Kasas 28:34–35"),
    ("Hayatından çıkarılacak dersler", "- Hakkı anlatmada birlik ve dayanışma.\n- Toplumun bölünmesinden sakınmak (Tâhâ 20:94)."),
    ("Öğrenme notları", "- Hz. Mûsâ, Hârûn'un kendisinden daha fasih konuştuğunu söyler (Kasas 28:34)."),
], ["20:29", "20:90", "19:53", "28:34"], "", "HÂRÛN"))

P.append(lesson(16, "zulkifl", "Hz. Zülkifl", "Kur'an'da sabredenler ve hayırlılar arasında anılan peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Zülkifl (ذو الكفل) adıyla iki yerde geçer."),
    ("Yaşadığı dönem", "Yaşadığı dönem, yer ve kimliği Kur'an'da bildirilmez. Bazı âlimler onu Kitâb-ı Mukaddes'teki Hezekiel ile özdeşleştirmiş, bazıları ise peygamber değil salih bir kul olduğunu söylemiştir; çoğunluk onu peygamber kabul eder."),
    ("Tebliğ ettiği mesajlar", "Kur'an onu İsmâil ve İdrîs ile birlikte sabredenler arasında sayar ve rahmete dahil edildiğini bildirir (Enbiyâ 21:85–86); \"hayırlılardan\" olduğunu söyler (Sâd 38:48)."),
    ("Kur'an'da geçtiği ayetler", "- Enbiyâ 21:85–86\n- Sâd 38:48"),
    ("Hayatından çıkarılacak dersler", "- Kur'an'ın övgüsü, kişinin hayat ayrıntılarından çok sabır ve salih ameline yöneliktir."),
    ("Öğrenme notları", "- Hz. Zülkifl hakkında ayrıntılı anlatımların neredeyse tamamı tartışmalı rivayetlere dayanır."),
], ["21:85", "38:48"], "Zülkifl'in kimliği ve peygamberliği konusunda âlimler arasında farklı görüşler vardır; çoğunluk peygamber kabul eder.", "ZÜLKİFL"))

P.append(lesson(17, "davud", "Hz. Dâvûd", "Kendisine Zebur verilen, hem peygamber hem hükümdar olan peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Dâvûd (داود) adıyla geçer; kendisine Zebur verilmiştir (Nisâ 4:163; İsrâ 17:55). Yeryüzünde \"halife\" kılındığı bildirilir (Sâd 38:26)."),
    ("Yaşadığı dönem", "İsrâiloğulları arasında, genellikle MÖ 10. yüzyıl civarında yaşadığı kabul edilir."),
    ("Önemli hayat olayları", "Tâlût'un ordusunda Câlût'u öldürdü; Allah ona hükümdarlık ve hikmet verdi (Bakara 2:251). Dağlar ve kuşlar onunla birlikte tesbih ederdi (Sâd 38:18–19)."),
    ("Mucizeleri", "Demirin onun için yumuşatılması ve zırh yapımının öğretilmesi Kur'an'da bildirilir (Sebe' 34:10–11; Enbiyâ 21:80)."),
    ("Kur'an'da geçtiği ayetler", "- Bakara 2:251\n- Nisâ 4:163\n- İsrâ 17:55\n- Enbiyâ 21:78–80\n- Sebe' 34:10–11\n- Sâd 38:17–26"),
    ("Hayatından çıkarılacak dersler", "- Güç ve hükümranlık adaletle yönetmek için bir emanettir (Sâd 38:26).\n- Hatayı fark edince hemen tövbe etmek (Sâd 38:24)."),
    ("Öğrenme notları", "- Hz. Peygamber Dâvûd'un elinin emeğiyle geçindiğini bildirmiştir (Buhârî, Büyû')."),
], ["2:251", "21:78", "34:10", "38:17"], "", "DÂVÛD"))

P.append(lesson(18, "suleyman", "Hz. Süleymân", "Hz. Dâvûd'un oğlu; kendisine büyük bir hükümranlık ve ilim verilen peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Süleymân (سليمان) adıyla geçer; Dâvûd'a varis olmuştur (Neml 27:16)."),
    ("Yaşadığı dönem", "Babası Hz. Dâvûd'dan sonra İsrâiloğullarının hükümdarı oldu; genellikle MÖ 10. yüzyılda yaşadığı kabul edilir."),
    ("Önemli hayat olayları", "Kuş dilinin öğretildiği (Neml 27:16), karıncanın sözünü işitip tebessüm ettiği (27:18–19), hüdhüd kuşunun haberiyle Sebe' melikesini tevhide davet ettiği (27:20–44) anlatılır. Vefatı, asasını değnek kurdunun yemesiyle fark edilmiştir (Sebe' 34:14)."),
    ("Mucizeleri", "Rüzgârın emrine verilmesi (Sebe' 34:12; Enbiyâ 21:81), cinlerin onun emrinde çalışması (Sebe' 34:12–13) ve kuş dilinin öğretilmesi Kur'an'da bildirilir."),
    ("Kur'an'da geçtiği ayetler", "- Bakara 2:102\n- Enbiyâ 21:78–82\n- Neml 27:15–44\n- Sebe' 34:12–14\n- Sâd 38:30–40"),
    ("Hayatından çıkarılacak dersler", "- Nimet arttıkça şükür artmalıdır (Neml 27:19, 27:40).\n- Güçlü olan bile en küçük canlının hakkını gözetir (karınca kıssası)."),
    ("Öğrenme notları", "- Kur'an, Süleymân'ın sihirle uğraştığı iddiasını reddeder (Bakara 2:102)."),
], ["2:102", "21:78", "27:15", "34:12", "38:30"], "", "SÜLEYMÂN"))

P.append(lesson(19, "ilyas", "Hz. İlyâs", "Ba'l putuna tapan kavmini tevhide çağıran peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da İlyâs (إلياس) adıyla geçer; Sâffât 37:130'daki \"İl Yâsîn\" ifadesi de çoğunlukla onunla ilişkilendirilir."),
    ("Yaşadığı dönem", "İsrâiloğulları peygamberlerindendir; kaynaklarda MÖ 9. yüzyılda yaşadığı söylenir; kesin değildir."),
    ("Tebliğ ettiği mesajlar", "Kavmini Ba'l putuna tapmayı bırakıp yaratıcıların en güzeli olan Allah'a kulluğa çağırdı (Sâffât 37:123–126)."),
    ("Kur'an'da geçtiği ayetler", "- En'âm 6:85\n- Sâffât 37:123–132"),
    ("Hayatından çıkarılacak dersler", "- Toplumun yaygın inancına karşı da hakkı söylemek peygamberlerin yoludur."),
    ("Öğrenme notları", "- Hızır ile İlyâs'ın her yıl buluştuğuna dair Hıdrellez anlatısı halk kültürüne aittir; sahih bir kaynağa dayanmaz."),
], ["6:85", "37:123"], "İlyâs'ın yaşadığı dönem ve yer hakkındaki bilgiler kesin değildir.", "İLYÂS"))

P.append(lesson(20, "elyesa", "Hz. Elyesa'", "Kur'an'da hayırlılar arasında anılan İsrâiloğulları peygamberi.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Elyesa' (اليسع) adıyla iki yerde geçer. Müfessirler onu Kitâb-ı Mukaddes'teki Elişa ile özdeşleştirir ve Hz. İlyâs'ın halefi olduğunu nakleder."),
    ("Yaşadığı dönem", "Kur'an'da bildirilmez; kaynaklarda Hz. İlyâs'tan sonra yaşadığı kaydedilir."),
    ("Tebliğ ettiği mesajlar", "Kur'an onu âlemlere üstün kılınan peygamberler arasında (En'âm 6:86) ve hayırlılardan biri olarak (Sâd 38:48) zikreder."),
    ("Kur'an'da geçtiği ayetler", "- En'âm 6:86\n- Sâd 38:48"),
    ("Hayatından çıkarılacak dersler", "- Peygamberlerin her biri, hakkında az bilgi olsa da, Kur'an'da hayır ve seçkinlikle anılır."),
    ("Öğrenme notları", "- Hayatına dair bilgiler büyük ölçüde Kitâb-ı Mukaddes kaynaklıdır ve İslam kaynaklarında ihtiyatla aktarılır."),
], ["6:86", "38:48"], "Elyesa' hakkında Kur'an'da yalnızca adı ve övgüsü geçer; diğer bilgiler kesin değildir.", "ELYESA'"))

P.append(lesson(21, "yunus", "Hz. Yûnus", "Balığın karnında Rabbine yönelen ve kavmi toptan iman eden peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Yûnus (يونس) adıyla geçer; 10. sure onun adını taşır. \"Zünnûn\" (balık sahibi, Enbiyâ 21:87) ve \"Sâhibü'l-hût\" (Kalem 68:48) diye de anılır."),
    ("Yaşadığı dönem", "Kaynaklarda Ninova halkına gönderildiği nakledilir; Kur'an şehrin adını vermez. Dönemi kesin değildir."),
    ("Önemli hayat olayları", "Kavmine kızıp ayrıldı, bindiği gemiden atılınca bir balık onu yuttu; balığın karnında \"Senden başka ilah yoktur, seni tenzih ederim; ben zalimlerden oldum\" diye dua etti ve kurtarıldı (Enbiyâ 21:87–88; Sâffât 37:139–146). Kavmi iman edince azap kaldırıldı (Yûnus 10:98)."),
    ("Kur'an'da geçtiği ayetler", "- Nisâ 4:163\n- En'âm 6:86\n- Yûnus 10:98\n- Enbiyâ 21:87–88\n- Sâffât 37:139–148\n- Kalem 68:48–50"),
    ("Hayatından çıkarılacak dersler", "- Sabırsızlıktan sakınmak (Kalem 68:48).\n- En karanlık anda bile tövbe ve dua kapısı açıktır."),
    ("Öğrenme notları", "- Enbiyâ 21:87'deki dua \"Yûnus duası\" olarak bilinir."),
], ["10:98", "21:87", "37:139", "68:48"], "Hz. Yûnus'un gönderildiği şehrin Ninova olduğu bilgisi Kur'an'da değil rivayet ve tarih kaynaklarında geçer.", "YÛNUS"))

P.append(lesson(22, "zekeriyya", "Hz. Zekeriyyâ", "Hz. Meryem'in kefili; ileri yaşında Yahyâ ile müjdelenen peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Zekeriyyâ (زكريا) adıyla geçer."),
    ("Yaşadığı dönem", "Hz. Îsâ'dan kısa süre önce Kudüs'te yaşadı; Hz. Meryem'in bakımını üstlendi (Âl-i İmrân 3:37)."),
    ("Önemli hayat olayları", "Mabedde Meryem'in yanında rızık bulmasına şahit oldu ve Rabbine salih bir evlat için gizlice dua etti (Âl-i İmrân 3:37–38; Meryem 19:2–6). Yahyâ ile müjdelendi; bunun alameti olarak üç gün boyunca insanlarla işaret dışında konuşamadı (Âl-i İmrân 3:41; Meryem 19:10 \"üç gece\" der)."),
    ("Kur'an'da geçtiği ayetler", "- Âl-i İmrân 3:37–41\n- En'âm 6:85\n- Meryem 19:2–11\n- Enbiyâ 21:89–90"),
    ("Hayatından çıkarılacak dersler", "- Dua, ümitsiz görünen durumlarda bile Allah'a yönelmektir.\n- Hayırlarda yarışmak ve korku-ümit arasında dua etmek (Enbiyâ 21:90)."),
    ("Öğrenme notları", "- Meryem suresi Hz. Zekeriyyâ'nın duasıyla başlar."),
], ["3:37", "19:2", "21:89"], "", "ZEKERİYYÂ"))

P.append(lesson(23, "yahya", "Hz. Yahyâ", "Hz. Zekeriyyâ'nın oğlu; çocukken hikmet verilen ve Hz. Îsâ'yı tasdik eden peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Yahyâ (يحيى) adıyla geçer; bu adın daha önce kimseye verilmediği bildirilir (Meryem 19:7). Hristiyan kaynaklarında Vaftizci Yahya olarak bilinir."),
    ("Yaşadığı dönem", "Hz. Îsâ ile aynı dönemde yaşadı; Allah'tan gelen bir kelimeyi (Hz. Îsâ'yı) tasdik edici olarak müjdelendi (Âl-i İmrân 3:39)."),
    ("Tebliğ ettiği mesajlar", "Kitab'a sıkıca sarılması emredildi; çocukken hikmet verildi; anne babasına iyilik eden, takva sahibi biri olarak övüldü (Meryem 19:12–15)."),
    ("Kur'an'da geçtiği ayetler", "- Âl-i İmrân 3:39\n- En'âm 6:85\n- Meryem 19:7, 19:12–15\n- Enbiyâ 21:90"),
    ("Hayatından çıkarılacak dersler", "- Genç yaşta ilim ve takva.\n- Anne babaya iyilik, zorbalık ve isyandan uzak durmak (Meryem 19:14)."),
    ("Öğrenme notları", "- Şehit edildiğine dair bilgiler tarih kaynaklarına dayanır; Kur'an'da ayrıntı yoktur."),
], ["3:39", "19:12", "21:90"], "Hz. Yahyâ'nın vefatına dair anlatımlar Kur'an'da yer almaz; tarih kaynaklarında farklılıklar vardır.", "YAHYÂ"))

P.append(lesson(24, "isa", "Hz. Îsâ", "Babasız doğan, İncil verilen ve Hz. Muhammed'i müjdeleyen peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Îsâ (عيسى) adıyla, ayrıca \"Mesîh\", \"Meryem oğlu\", Allah'ın \"kelimesi\" ve \"O'ndan bir ruh\" olarak anılır (Âl-i İmrân 3:45; Nisâ 4:171). Ülü'l-azm peygamberlerdendir; kendisine İncil verilmiştir (Mâide 5:46)."),
    ("Yaşadığı dönem", "MÖ 1. yüzyılın sonu ile MS 1. yüzyılın başında Filistin bölgesinde yaşadı."),
    ("Tebliğ ettiği mesajlar", "İsrâiloğullarını yalnız Allah'a kulluğa çağırdı (Mâide 5:72, 5:117), Tevrat'ı tasdik etti ve kendisinden sonra \"Ahmed\" adında bir peygamber geleceğini müjdeledi (Saff 61:6)."),
    ("Mucizeleri", "Beşikte konuşması (Meryem 19:29–33), Allah'ın izniyle hastaları iyileştirmesi ve ölüleri diriltmesi (Âl-i İmrân 3:49; Mâide 5:110) Kur'an'da bildirilir."),
    ("Kur'an'da geçtiği ayetler", "- Âl-i İmrân 3:45–59\n- Nisâ 4:157–159, 4:171\n- Mâide 5:46, 5:72–75, 5:110–118\n- Meryem 19:16–36\n- Zuhruf 43:57–65\n- Saff 61:6, 61:14"),
    ("Hayatından çıkarılacak dersler", "- Allah'ın kudreti sebeplerle sınırlı değildir (Âl-i İmrân 3:59).\n- Peygamberlere aşırı yüceltme (ulûhiyet isnadı) Kur'an'da reddedilir (Mâide 5:116–117)."),
    ("Öğrenme notları", "- Kur'an, Îsâ'nın öldürülmediğini ve çarmıha gerilmediğini bildirir (Nisâ 4:157–158).\n- Ahir zamanda inişine dair hadisler sahih kaynaklarda yer alır; ayrıntıların yorumu konusunda farklı görüşler vardır."),
], ["3:45", "4:157", "5:110", "19:16", "61:6"], "Hz. Îsâ'nın doğum yılı kesin değildir; nüzûlüne dair ayrıntılarda âlimlerin yorumları farklıdır.", "ÎSÂ"))

P.append(lesson(25, "muhammed", "Hz. Muhammed", "Son peygamber (Hâtemü'n-nebiyyîn); Kur'an'ın kendisine indirildiği, âlemlere rahmet olarak gönderilen peygamber.", [
    ("Adı ve bilinen diğer isimleri", "Kur'an'da Muhammed (محمد) adıyla dört yerde (Âl-i İmrân 3:144; Ahzâb 33:40; Muhammed 47:2; Fetih 48:29), Ahmed adıyla bir yerde (Saff 61:6) geçer. Resûlullah, Hâtemü'n-nebiyyîn (Ahzâb 33:40) ve gençliğinde verilen \"el-Emîn\" lakabıyla anılır."),
    ("Yaşadığı dönem", "Mekke'de doğdu (yaygın kabule göre 571), 610'da peygamberlik geldi, 622'de Medine'ye hicret etti ve 632'de Medine'de vefat etti. Doğum yılı için 570 ve 571 gibi farklı hesaplamalar vardır."),
    ("Tebliğ ettiği mesajlar", "Allah'ın birliğini, ahiret inancını ve güzel ahlakı tebliğ etti; Kur'an onu \"yüce bir ahlak üzere\" (Kalem 68:4) ve \"âlemlere rahmet\" (Enbiyâ 21:107) olarak tanıtır."),
    ("Mucizeleri", "En büyük mucizesi Kur'an-ı Kerim'dir (İsrâ 17:88). İsrâ yolculuğu Kur'an'da bildirilir (İsrâ 17:1)."),
    ("Kur'an'da geçtiği ayetler", "- Âl-i İmrân 3:144\n- Ahzâb 33:21, 33:40\n- Muhammed 47:2\n- Fetih 48:29\n- Saff 61:6\n- Kalem 68:4\n- Enbiyâ 21:107"),
    ("Hayatından çıkarılacak dersler", "- Müminler için \"güzel örnek\"tir (Ahzâb 33:21).\n- Merhamet, adalet ve emanet ehliyeti onun hayatının temel çizgileridir."),
    ("Öğrenme notları", "- Hayatı ayrıntılı olarak Eğitim Merkezi'ndeki Siyer bölümünde (Mekke ve Medine dönemleri) anlatılır."),
], ["3:144", "33:40", "47:2", "48:29", "61:6", "68:4"], "Doğum tarihi için kaynaklarda farklı hesaplamalar bulunur; yaygın kabul 571'dir.", "MUHAMMED"))

INTRO = {"id": "pro_00_giris", "category": "prophets", "order": 0, "title": "Kur'an'da Adı Geçen Peygamberler",
         "summary": "Kur'an'da adı geçen 25 peygamber ve peygamberliğin temel özellikleri."}
