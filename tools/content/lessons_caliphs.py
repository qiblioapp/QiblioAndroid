"""Dört Büyük Halife (§11). Tarafsız, kronolojik anlatım; tartışmalı olaylarda farklı görüşler belirtilir."""

SRC = [
    {"title": "Taberî, Târîhu'r-rusül ve'l-mülûk", "note": "rivayetler tenkitle okunmalıdır"},
    {"title": "İbn Sa'd, et-Tabakātü'l-kübrâ", "note": ""},
    {"title": "Türkiye Diyanet Vakfı İslâm Ansiklopedisi (TDV İA)", "note": ""},
]

def caliph(order, key, title, summary, sections, note, ansiklopedi, refs=()):
    body = "\n\n".join(f"## {h}\n{t}" for h, t in sections)
    src = [dict(SRC[0]), dict(SRC[1]), {"title": SRC[2]["title"], "note": f"{ansiklopedi} maddesi"}]
    return {"id": f"hal_{key}", "category": "caliphs", "order": order, "title": title, "summary": summary, "body": body,
            "madhhab": note, "sources": src, "quran_refs": list(refs)}

C = []
C.append(caliph(1, "ebubekir", "Hz. Ebûbekir (632–634)", "İlk halife; ridde olaylarını bastırdı ve Kur'an'ı tek mushafta topladı.", [
    ("Hayatı ve doğumu", "Kureyş'in Teymoğulları kolundandır; adı Abdullah b. Osman (Ebû Kuhâfe)'dir. Hz. Peygamber'den yaklaşık iki yaş küçüktür (yaygın kabule göre 573)."),
    ("İslam öncesi hayatı", "Dürüstlüğüyle tanınan bir tüccardı; Arap soy bilgisinde uzmandı."),
    ("Müslüman oluşu", "Hür erkeklerden ilk iman edendir; davetiyle Osman, Zübeyr, Abdurrahman b. Avf, Sa'd b. Ebû Vakkās ve Talha Müslüman oldu."),
    ("Hz. Muhammed ile ilişkisi", "Hicrette yol arkadaşıydı; Kur'an'da \"mağaradaki iki kişiden biri\" olarak anılır (Tevbe 9:40). Kızı Hz. Âişe, Hz. Peygamber'in eşidir. Hz. Peygamber son hastalığında namazları onun kıldırmasını istedi."),
    ("Halife seçilme süreci", "Hz. Peygamber'in vefatının ardından Benî Sâide sakîfesinde Ensar ve muhacirlerin ileri gelenleri arasındaki görüşmede Hz. Ömer'in ona biat etmesiyle seçildi; ertesi gün mescitte genel biat alındı."),
    ("Siyasi gelişmeler", "Bazı kabilelerin zekât vermeyi reddetmesi ve sahte peygamberlerin ortaya çıkmasıyla başlayan ridde (dinden dönme ve isyan) olaylarını bastırdı; Arap Yarımadası'nın birliği korundu."),
    ("Askerî gelişmeler ve fetihler", "Hz. Peygamber'in hazırladığı Üsâme ordusunu gönderdi. Hâlid b. Velîd komutasında Irak'a, ardından Suriye'ye seferler başladı; Ecnâdeyn zaferi (634) onun döneminin sonlarına rastlar."),
    ("İslam'a katkıları", "Yemâme savaşında çok sayıda hâfızın şehit olması üzerine Hz. Ömer'in önerisiyle Zeyd b. Sâbit'e Kur'an'ı tek bir mushafta topluca yazdırdı (Buhârî, Fezâilü'l-Kur'ân)."),
    ("Vefatı", "634 yılında (13 H. Cemâziyelâhir) Medine'de vefat etti; Hz. Peygamber'in yanına defnedildi. Vefatından önce ileri gelenlere danışarak Hz. Ömer'i halef gösterdi."),
    ("Tarihsel mirası", "Kısa halifeliğinde devletin birliğini korudu ve Kur'an'ın cem'ini gerçekleştirdi; \"Sıddîk\" lakabıyla anılır."),
], "Doğum yılı ve bazı olayların ayrıntıları kaynaklarda farklıdır.", "EBÛBEKİR", ["9:40"]))

C.append(caliph(2, "omer", "Hz. Ömer (634–644)", "Fetihlerle devletin sınırlarını genişletti ve divan teşkilatı başta olmak üzere kalıcı kurumlar oluşturdu.", [
    ("Hayatı ve doğumu", "Kureyş'in Adîoğulları kolundandır; adı Ömer b. Hattâb'dır. Fil Yılı'ndan yaklaşık on üç yıl sonra doğduğu nakledilir."),
    ("İslam öncesi hayatı", "Okuma yazma bilen az sayıdaki Kureyşliden biriydi; Kureyş'in elçilik görevini yürütürdü."),
    ("Müslüman oluşu", "Başlangıçta Müslümanlara sert davranan biriyken peygamberliğin altıncı yılı civarında Müslüman oldu; bu, Müslümanların ibadetlerini daha açık yapabilmesini sağladı."),
    ("Hz. Muhammed ile ilişkisi", "Bütün savaşlara katıldı; kızı Hafsa Hz. Peygamber'in eşidir. Hz. Peygamber onu \"Fârûk\" (hak ile batılı ayıran) lakabıyla anmıştır (yaygın rivayet)."),
    ("Halife seçilme süreci", "Hz. Ebûbekir'in, ileri gelen sahâbîlere danıştıktan sonra yazılı olarak halef göstermesi ve ardından alınan biatle halife oldu."),
    ("Askerî gelişmeler ve fetihler", "Yermük (636) ve Kādisiye (636/637) zaferleri, Kudüs'ün teslim alınması (637/638), Mısır'ın fethi (640–642) ve Nihâvend zaferi (642) onun döneminde gerçekleşti."),
    ("İdari düzenlemeler", "Maaş ve asker kayıtları için divan teşkilatını kurdu, eyaletlere valiler ve kadılar atadı; Kûfe ve Basra gibi ordugâh şehirleri kuruldu. Hicretin, Hicri takvimin başlangıcı olarak kabul edilmesi onun döneminde kararlaştırıldı."),
    ("Ekonomik gelişmeler", "Fethedilen arazilerin askerlere dağıtılmayıp vergi (harâc) karşılığında halkta bırakılması uygulaması başladı; beytülmâl düzenlendi."),
    ("Vefatı", "644 yılında (23 H. Zilhicce) sabah namazında Ebû Lü'lüe adlı bir köle tarafından yaralandı ve şehit oldu. Vefatından önce halifeyi seçmek üzere altı kişilik bir şûrâ belirledi."),
    ("Tarihsel mirası", "Adaleti ve devlet teşkilatına getirdiği kalıcı düzenlemelerle tanınır."),
], "Müslüman oluş yılı ve bazı fetihlerin tarihleri kaynaklarda farklı verilir.", "ÖMER"))

C.append(caliph(3, "osman", "Hz. Osman (644–656)", "Kur'an'ın çoğaltılarak merkezlere gönderilmesini sağladı; döneminin sonunda çıkan karışıklıklarda şehit edildi.", [
    ("Hayatı ve doğumu", "Kureyş'in Ümeyyeoğulları kolundandır; adı Osman b. Affân'dır. Fil Yılı'ndan altı yıl kadar sonra doğduğu nakledilir."),
    ("İslam öncesi hayatı", "Varlıklı ve cömert bir tüccardı."),
    ("Müslüman oluşu", "Hz. Ebûbekir'in davetiyle ilk Müslümanlardan oldu; eşi Rukıyye ile Habeşistan'a hicret etti."),
    ("Hz. Muhammed ile ilişkisi", "Hz. Peygamber'in kızları Rukıyye ile, onun vefatından sonra Ümmü Külsûm ile evlendiği için \"Zinnûreyn\" (iki nur sahibi) diye anılır. Tebük seferinin hazırlığında büyük mali destek verdi."),
    ("Halife seçilme süreci", "Hz. Ömer'in belirlediği altı kişilik şûrânın çalışması sonunda, Abdurrahman b. Avf'ın yürüttüğü istişarelerle halife seçildi."),
    ("Askerî gelişmeler ve fetihler", "Kuzey Afrika'da, Kafkasya'da ve İran'da fetihler sürdü; Kıbrıs seferiyle ilk Müslüman donanması deniz seferlerine başladı."),
    ("İslam'a katkıları", "Kıraat farklılıklarının yol açtığı tartışmalar üzerine, Hz. Ebûbekir döneminde toplanan mushafı esas alarak çoğaltılmış nüshaları büyük merkezlere gönderdi (Buhârî, Fezâilü'l-Kur'ân)."),
    ("Karşılaşılan sorunlar", "Halifeliğinin ikinci yarısında bazı vali atamaları ve yönetim uygulamaları eleştirildi; eyaletlerden gelen muhalif gruplar Medine'ye yürüdü."),
    ("Vefatı", "656 yılında (35 H. Zilhicce) evi kuşatılarak şehit edildi."),
    ("Tarihsel mirası", "Mushafların çoğaltılması, Kur'an metninin bütün İslam dünyasında tek bir yazım esasına dayanmasını sağladı."),
], "Halifeliğin son yıllarındaki karışıklıkların nedenleri tarihçiler arasında farklı değerlendirilir; olaylar siyasi ve mezhepsel bakış açılarına göre farklı anlatılmıştır.", "OSMAN"))

C.append(caliph(4, "ali", "Hz. Ali (656–661)", "Hz. Peygamber'in amcasının oğlu ve damadı; halifeliği iç savaşlarla geçti.", [
    ("Hayatı ve doğumu", "Kureyş'in Hâşimoğulları kolundandır; Ebû Tâlib'in oğludur. Peygamberlikten yaklaşık on yıl önce Mekke'de doğdu."),
    ("Ailesi ve soyu", "Hz. Peygamber'in kızı Hz. Fâtıma ile evlendi; Hz. Hasan ve Hz. Hüseyin onların oğullarıdır."),
    ("Müslüman oluşu", "Çocuklardan ilk iman edendir; Hz. Peygamber'in evinde büyüdü."),
    ("Hz. Muhammed ile ilişkisi", "Hicret gecesi Hz. Peygamber'in yatağında yattı; Tebük dışındaki bütün savaşlara katıldı. Hayber'de sancağı Hz. Peygamber ona verdi (Buhârî, Megâzî)."),
    ("Halife seçilme süreci", "Hz. Osman'ın şehit edilmesinden sonra Medine'de biat edilerek halife oldu."),
    ("Siyasi gelişmeler", "Hz. Osman'ın katillerinin cezalandırılması meselesi ve farklı siyasi görüşler, Cemel (656) ve Sıffîn (657) savaşlarına yol açtı. Sıffîn'den sonra kabul edilen hakem olayına karşı çıkan Hâricîler ayrıldı; Nehrevan'da (658) onlarla savaşıldı. Halifeliğin merkezi Kûfe'ye taşındı."),
    ("Dönemin önemli şahsiyetleri", "Hz. Âişe, Talha, Zübeyr, Muâviye b. Ebû Süfyân, Ammâr b. Yâsir, Hz. Hasan."),
    ("Vefatı", "661 yılında (40 H. Ramazan) Kûfe'de, sabah namazına giderken Hâricî İbn Mülcem tarafından yaralanarak şehit oldu."),
    ("Tarihsel mirası", "İlmi, cesareti ve takvasıyla anılır; Ehl-i sünnet onu dört halifenin dördüncüsü olarak kabul eder."),
], "Cemel ve Sıffîn başta olmak üzere bu dönemin olayları tarih kaynaklarında farklı ve zaman zaman taraflı anlatılmıştır; burada yalnızca genel kabul gören olaylar özetlenmiştir.", "ALİ"))
