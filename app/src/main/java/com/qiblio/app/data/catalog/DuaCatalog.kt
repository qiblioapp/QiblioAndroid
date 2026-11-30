package com.qiblio.app.data.catalog

import com.qiblio.app.domain.model.DhikrPreset
import com.qiblio.app.domain.model.Dua
import com.qiblio.app.domain.model.DuaGroup
import com.qiblio.app.domain.model.DuaOccasion
import com.qiblio.app.domain.model.HadithCollection
import com.qiblio.app.domain.model.HadithGrade
import com.qiblio.app.domain.model.HadithSource
import com.qiblio.app.domain.model.QuranRef

/**
 * Supplications and remembrances.
 *
 * Quranic entries contain only verse references; the text is read from the Tanzil Quran database
 * downloaded by the app. Sunnah entries were each checked against the cited narration in the open
 * Hadith API (hadith number = number in that collection; for Abu Dawud and Tirmidhi the grades
 * shown in the source are summarised in [HadithSource.graders]).
 */
object DuaCatalog {

    private fun q(id: String, surah: Int, from: Int, to: Int = from, occasion: DuaOccasion = DuaOccasion.ANY) =
        Dua(id = id, group = DuaGroup.QURAN, occasion = occasion, quran = listOf(QuranRef(surah, from, to)))

    /** Supplications from the Quran (verse references only). */
    val quranDuas: List<Dua> = listOf(
        q("q_2_127", 2, 127),
        q("q_2_128", 2, 128),
        q("q_2_201", 2, 201),
        q("q_2_250", 2, 250),
        q("q_2_286", 2, 286),
        q("q_3_8", 3, 8),
        q("q_3_16", 3, 16, occasion = DuaOccasion.FORGIVENESS),
        q("q_3_38", 3, 38),
        q("q_3_53", 3, 53),
        q("q_3_147", 3, 147, occasion = DuaOccasion.FORGIVENESS),
        q("q_3_193", 3, 193, 194),
        q("q_7_23", 7, 23, occasion = DuaOccasion.FORGIVENESS),
        q("q_7_126", 7, 126),
        q("q_10_85", 10, 85, 86),
        q("q_11_47", 11, 47),
        q("q_12_101", 12, 101),
        q("q_14_40", 14, 40, 41),
        q("q_17_24", 17, 24),
        q("q_17_80", 17, 80),
        q("q_18_10", 18, 10),
        q("q_20_25", 20, 25, 28),
        q("q_20_114", 20, 114),
        q("q_21_83", 21, 83, occasion = DuaOccasion.DISTRESS),
        q("q_21_87", 21, 87, occasion = DuaOccasion.DISTRESS),
        q("q_21_89", 21, 89),
        q("q_23_97", 23, 97, 98, occasion = DuaOccasion.PROTECTION),
        q("q_23_109", 23, 109),
        q("q_23_118", 23, 118, occasion = DuaOccasion.FORGIVENESS),
        q("q_25_65", 25, 65, 66),
        q("q_25_74", 25, 74),
        q("q_26_83", 26, 83, 85),
        q("q_27_19", 27, 19),
        q("q_28_16", 28, 16, occasion = DuaOccasion.FORGIVENESS),
        q("q_28_24", 28, 24),
        q("q_37_100", 37, 100),
        q("q_43_13", 43, 13, 14),
        q("q_46_15", 46, 15),
        q("q_59_10", 59, 10),
        q("q_60_4", 60, 4, 5),
        q("q_66_8", 66, 8),
        q("q_71_28", 71, 28, occasion = DuaOccasion.FORGIVENESS),
        q("q_23_29", 23, 29),
        q("q_5_114", 5, 114),
    )

    private fun bukhari(n: Int) = HadithSource(HadithCollection.BUKHARI, n, HadithGrade.SAHIH)

    /** Supplications and remembrances from authenticated hadith. */
    val sunnahDuas: List<Dua> = listOf(
        Dua(
            id = "s_sayyid_istighfar",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.FORGIVENESS,
            arabic = "اللَّهُمَّ أَنْتَ رَبِّي لَا إِلَهَ إِلَّا أَنْتَ، خَلَقْتَنِي وَأَنَا عَبْدُكَ، وَأَنَا عَلَى عَهْدِكَ وَوَعْدِكَ مَا اسْتَطَعْتُ، أَعُوذُ بِكَ مِنْ شَرِّ مَا صَنَعْتُ، أَبُوءُ لَكَ بِنِعْمَتِكَ عَلَيَّ، وَأَبُوءُ لَكَ بِذَنْبِي فَاغْفِرْ لِي، فَإِنَّهُ لَا يَغْفِرُ الذُّنُوبَ إِلَّا أَنْتَ",
            transliterationTr = "Allâhümme ente rabbî lâ ilâhe illâ ente, halaktenî ve ene abdük, ve ene alâ ahdike ve va'dike mestata'tü, eûzü bike min şerri mâ sana'tü, ebûü leke bi-ni'metike aleyye, ve ebûü leke bi-zenbî fağfirlî, fe-innehû lâ yağfiru'z-zünûbe illâ ente.",
            transliterationEn = "Allahumma anta rabbi la ilaha illa ant, khalaqtani wa ana 'abduk, wa ana 'ala 'ahdika wa wa'dika mastata't, a'udhu bika min sharri ma sana't, abu'u laka bi-ni'matika 'alayya, wa abu'u laka bi-dhanbi faghfir li, fa-innahu la yaghfirudh-dhunuba illa ant.",
            meanings = mapOf(
                "tr" to "Allah'ım! Sen benim Rabbimsin. Senden başka ilah yoktur. Beni Sen yarattın ve ben Senin kulunum. Gücüm yettiğince Sana verdiğim söz ve ahdin üzerindeyim. Yaptıklarımın kötülüğünden Sana sığınırım. Bana verdiğin nimetleri ikrar eder, günahımı itiraf ederim. Beni bağışla; çünkü günahları ancak Sen bağışlarsın.",
                "en" to "O Allah, You are my Lord; there is no god but You. You created me and I am Your servant, and I keep Your covenant and promise as much as I can. I seek refuge in You from the evil of what I have done. I acknowledge Your favour upon me and I acknowledge my sin, so forgive me, for none forgives sins except You.",
            ),
            hadith = bukhari(6306),
        ),
        Dua(
            id = "s_salawat_ibrahimiyya",
            group = DuaGroup.SUNNAH,
            arabic = "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ، كَمَا صَلَّيْتَ عَلَى إِبْرَاهِيمَ وَعَلَى آلِ إِبْرَاهِيمَ، إِنَّكَ حَمِيدٌ مَجِيدٌ، اللَّهُمَّ بَارِكْ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ، كَمَا بَارَكْتَ عَلَى إِبْرَاهِيمَ وَعَلَى آلِ إِبْرَاهِيمَ، إِنَّكَ حَمِيدٌ مَجِيدٌ",
            transliterationTr = "Allâhümme salli alâ Muhammedin ve alâ âli Muhammed, kemâ salleyte alâ İbrâhîme ve alâ âli İbrâhîm, inneke hamîdün mecîd. Allâhümme bârik alâ Muhammedin ve alâ âli Muhammed, kemâ bârekte alâ İbrâhîme ve alâ âli İbrâhîm, inneke hamîdün mecîd.",
            transliterationEn = "Allahumma salli 'ala Muhammadin wa 'ala ali Muhammad, kama sallayta 'ala Ibrahima wa 'ala ali Ibrahim, innaka hamidun majid. Allahumma barik 'ala Muhammadin wa 'ala ali Muhammad, kama barakta 'ala Ibrahima wa 'ala ali Ibrahim, innaka hamidun majid.",
            meanings = mapOf(
                "tr" to "Allah'ım! İbrâhim'e ve İbrâhim'in ailesine salât ettiğin gibi Muhammed'e ve Muhammed'in ailesine de salât et. Şüphesiz Sen övülmeye layıksın, şanı yücesin. Allah'ım! İbrâhim'e ve İbrâhim'in ailesine bereket verdiğin gibi Muhammed'e ve Muhammed'in ailesine de bereket ver. Şüphesiz Sen övülmeye layıksın, şanı yücesin.",
                "en" to "O Allah, send prayers upon Muhammad and the family of Muhammad as You sent prayers upon Ibrahim and the family of Ibrahim; You are Praiseworthy, Glorious. O Allah, bless Muhammad and the family of Muhammad as You blessed Ibrahim and the family of Ibrahim; You are Praiseworthy, Glorious.",
            ),
            hadith = bukhari(3370),
        ),
        Dua(
            id = "s_after_adhan",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.ADHAN,
            arabic = "اللَّهُمَّ رَبَّ هَذِهِ الدَّعْوَةِ التَّامَّةِ، وَالصَّلَاةِ الْقَائِمَةِ، آتِ مُحَمَّدًا الْوَسِيلَةَ وَالْفَضِيلَةَ، وَابْعَثْهُ مَقَامًا مَحْمُودًا الَّذِي وَعَدْتَهُ",
            transliterationTr = "Allâhümme rabbe hâzihi'd-da've'ti't-tâmmeh, ve's-salâti'l-kâimeh, âti Muhammedeni'l-vesîlete ve'l-fadîleh, veb'ashü makâmen mahmûdeni'llezî vaadteh.",
            transliterationEn = "Allahumma rabba hadhihid-da'watit-tammah, was-salatil-qa'imah, ati Muhammadanil-wasilata wal-fadilah, wab'athhu maqaman mahmudanil-ladhi wa'adtah.",
            meanings = mapOf(
                "tr" to "Ey bu eksiksiz davetin ve kılınacak namazın Rabbi olan Allah'ım! Muhammed'e vesîleyi ve fazileti ver; onu vaat ettiğin Makâm-ı Mahmûd'a ulaştır.",
                "en" to "O Allah, Lord of this perfect call and of the prayer about to be established, grant Muhammad al-Wasilah and excellence, and raise him to the praised station You have promised him.",
            ),
            hadith = bukhari(614),
        ),
        Dua(
            id = "s_sleep",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.SLEEP,
            arabic = "بِاسْمِكَ اللَّهُمَّ أَمُوتُ وَأَحْيَا",
            transliterationTr = "Bismike'llâhümme emûtü ve ahyâ.",
            transliterationEn = "Bismika Allahumma amutu wa ahya.",
            meanings = mapOf(
                "tr" to "Allah'ım! Senin adınla ölür (uyur) ve dirilirim (uyanırım).",
                "en" to "In Your name, O Allah, I die and I live.",
            ),
            hadith = bukhari(6312),
        ),
        Dua(
            id = "s_waking",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.WAKING,
            arabic = "الْحَمْدُ لِلَّهِ الَّذِي أَحْيَانَا بَعْدَ مَا أَمَاتَنَا وَإِلَيْهِ النُّشُورُ",
            transliterationTr = "Elhamdü lillâhi'llezî ahyânâ ba'de mâ emâtenâ ve ileyhi'n-nüşûr.",
            transliterationEn = "Alhamdu lillahil-ladhi ahyana ba'da ma amatana wa ilayhin-nushur.",
            meanings = mapOf(
                "tr" to "Bizi öldürdükten (uyuttuktan) sonra dirilten Allah'a hamdolsun. Dönüş O'nadır.",
                "en" to "All praise is for Allah who gave us life after He caused us to die, and to Him is the resurrection.",
            ),
            hadith = bukhari(6312),
        ),
        Dua(
            id = "s_distress",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.DISTRESS,
            arabic = "لَا إِلَهَ إِلَّا اللَّهُ الْعَظِيمُ الْحَلِيمُ، لَا إِلَهَ إِلَّا اللَّهُ رَبُّ الْعَرْشِ الْعَظِيمِ، لَا إِلَهَ إِلَّا اللَّهُ رَبُّ السَّمَاوَاتِ وَرَبُّ الْأَرْضِ وَرَبُّ الْعَرْشِ الْكَرِيمِ",
            transliterationTr = "Lâ ilâhe illallâhu'l-azîmu'l-halîm, lâ ilâhe illallâhu rabbü'l-arşi'l-azîm, lâ ilâhe illallâhu rabbü's-semâvâti ve rabbü'l-ardı ve rabbü'l-arşi'l-kerîm.",
            transliterationEn = "La ilaha illallahul-'Azimul-Halim, la ilaha illallahu rabbul-'arshil-'azim, la ilaha illallahu rabbus-samawati wa rabbul-ardi wa rabbul-'arshil-karim.",
            meanings = mapOf(
                "tr" to "Azîm ve Halîm olan Allah'tan başka ilah yoktur. Büyük Arş'ın Rabbi olan Allah'tan başka ilah yoktur. Göklerin Rabbi, yerin Rabbi ve şerefli Arş'ın Rabbi olan Allah'tan başka ilah yoktur.",
                "en" to "There is no god but Allah, the Magnificent, the Forbearing. There is no god but Allah, Lord of the Magnificent Throne. There is no god but Allah, Lord of the heavens, Lord of the earth and Lord of the Noble Throne.",
            ),
            hadith = bukhari(6346),
        ),
        Dua(
            id = "s_before_eating",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.EATING,
            arabic = "بِسْمِ اللَّهِ",
            transliterationTr = "Bismillâh.",
            transliterationEn = "Bismillah.",
            meanings = mapOf(
                "tr" to "Allah'ın adıyla.",
                "en" to "In the name of Allah.",
            ),
            hadith = bukhari(5376),
        ),
        Dua(
            id = "s_after_eating",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.AFTER_EATING,
            arabic = "الْحَمْدُ لِلَّهِ الَّذِي أَطْعَمَنِي هَذَا وَرَزَقَنِيهِ مِنْ غَيْرِ حَوْلٍ مِنِّي وَلَا قُوَّةٍ",
            transliterationTr = "Elhamdü lillâhi'llezî et'amenî hâzâ ve rezekanîhi min gayri havlin minnî ve lâ kuvveh.",
            transliterationEn = "Alhamdu lillahil-ladhi at'amani hadha wa razaqanihi min ghayri hawlin minni wa la quwwah.",
            meanings = mapOf(
                "tr" to "Bana bunu yediren ve benim hiçbir gücüm ve kuvvetim olmadan bunu bana rızık olarak veren Allah'a hamdolsun.",
                "en" to "All praise is for Allah who fed me this and provided it for me without any might or power on my part.",
            ),
            hadith = HadithSource(HadithCollection.TIRMIDHI, 3458, HadithGrade.HASAN, "Ahmad Shakir, al-Albani, Bashar Awad Maarouf"),
        ),
        Dua(
            id = "s_mosque_enter",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.MOSQUE_ENTER,
            arabic = "اللَّهُمَّ افْتَحْ لِي أَبْوَابَ رَحْمَتِكَ",
            transliterationTr = "Allâhümme'ftah lî ebvâbe rahmetik.",
            transliterationEn = "Allahummaftah li abwaba rahmatik.",
            meanings = mapOf(
                "tr" to "Allah'ım! Bana rahmetinin kapılarını aç.",
                "en" to "O Allah, open for me the gates of Your mercy.",
            ),
            hadith = HadithSource(HadithCollection.ABU_DAWUD, 465, HadithGrade.SAHIH, "al-Albani, Shuaib al-Arnaut"),
        ),
        Dua(
            id = "s_mosque_leave",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.MOSQUE_LEAVE,
            arabic = "اللَّهُمَّ إِنِّي أَسْأَلُكَ مِنْ فَضْلِكَ",
            transliterationTr = "Allâhümme innî es'elüke min fadlik.",
            transliterationEn = "Allahumma inni as'aluka min fadlik.",
            meanings = mapOf(
                "tr" to "Allah'ım! Senden lütfunu isterim.",
                "en" to "O Allah, I ask You of Your bounty.",
            ),
            hadith = HadithSource(HadithCollection.ABU_DAWUD, 465, HadithGrade.SAHIH, "al-Albani, Shuaib al-Arnaut"),
        ),
        Dua(
            id = "s_iftar",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.RAMADAN,
            arabic = "ذَهَبَ الظَّمَأُ وَابْتَلَّتِ الْعُرُوقُ وَثَبَتَ الْأَجْرُ إِنْ شَاءَ اللَّهُ",
            transliterationTr = "Zehebe'z-zameü ve'btelleti'l-urûku ve sebete'l-ecru inşâallâh.",
            transliterationEn = "Dhahabaz-zama'u wabtallatil-'uruqu wa thabatal-ajru in sha' Allah.",
            meanings = mapOf(
                "tr" to "Susuzluk gitti, damarlar ıslandı ve Allah dilerse sevap sabit oldu.",
                "en" to "The thirst has gone, the veins are moistened, and the reward is confirmed, if Allah wills.",
            ),
            hadith = HadithSource(HadithCollection.ABU_DAWUD, 2357, HadithGrade.HASAN, "al-Albani, Shuaib al-Arnaut"),
        ),
        Dua(
            id = "s_laylat_al_qadr",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.RAMADAN,
            arabic = "اللَّهُمَّ إِنَّكَ عَفُوٌّ كَرِيمٌ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي",
            transliterationTr = "Allâhümme inneke afüvvün kerîmün tuhibbü'l-afve fa'fü annî.",
            transliterationEn = "Allahumma innaka 'afuwwun karimun tuhibbul-'afwa fa'fu 'anni.",
            meanings = mapOf(
                "tr" to "Allah'ım! Sen affedicisin, cömertsin, affetmeyi seversin; beni affet.",
                "en" to "O Allah, You are Pardoning and Generous, You love to pardon, so pardon me.",
            ),
            hadith = HadithSource(HadithCollection.TIRMIDHI, 3513, HadithGrade.SAHIH, "al-Albani, Ahmad Shakir"),
        ),
        Dua(
            id = "s_protection_morning_evening",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.MORNING_EVENING,
            arabic = "بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ وَهُوَ السَّمِيعُ الْعَلِيمُ",
            transliterationTr = "Bismillâhi'llezî lâ yedurru ma'asmihî şey'ün fi'l-ardı ve lâ fi's-semâi ve hüve's-semî'u'l-alîm.",
            transliterationEn = "Bismillahil-ladhi la yadurru ma'asmihi shay'un fil-ardi wa la fis-sama'i wa huwas-sami'ul-'alim.",
            meanings = mapOf(
                "tr" to "Adıyla birlikte yerde ve gökte hiçbir şeyin zarar veremeyeceği Allah'ın adıyla. O işitendir, bilendir.",
                "en" to "In the name of Allah, with whose name nothing on earth or in heaven can cause harm, and He is the All-Hearing, the All-Knowing.",
            ),
            hadith = HadithSource(HadithCollection.ABU_DAWUD, 5088, HadithGrade.SAHIH, "al-Albani, Zubair Ali Zai"),
            repeatCount = 3,
        ),
        Dua(
            id = "s_three_quls",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.MORNING_EVENING,
            quran = listOf(QuranRef(112, 1, 4), QuranRef(113, 1, 5), QuranRef(114, 1, 6)),
            hadith = HadithSource(HadithCollection.ABU_DAWUD, 5082, HadithGrade.HASAN, "al-Albani, Shuaib al-Arnaut"),
            repeatCount = 3,
        ),
        Dua(
            id = "s_last_two_baqarah",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.NIGHT,
            quran = listOf(QuranRef(2, 285, 286)),
            hadith = bukhari(5009),
        ),
        // ---- Added in the 2026 round for the topic categories (numbers: standard / sunnah.com numbering).
        Dua(
            id = "s_healing_visit",
            group = DuaGroup.SUNNAH,
            arabic = "أَذْهِبِ الْبَاسَ رَبَّ النَّاسِ، اشْفِ وَأَنْتَ الشَّافِي، لاَ شِفَاءَ إِلاَّ شِفَاؤُكَ، شِفَاءً لاَ يُغَادِرُ سَقَمًا",
            transliterationTr = "Ezhibi'l-be'se rabbe'n-nâs, işfi ve ente'ş-şâfî, lâ şifâe illâ şifâük, şifâen lâ yuğâdiru sekamâ.",
            transliterationEn = "Adhhibil-ba'sa Rabban-nas, ishfi wa antash-Shafi, la shifa'a illa shifa'uk, shifa'an la yughadiru saqama.",
            meanings = mapOf(
                "tr" to "Ey insanların Rabbi! Sıkıntıyı gider, şifa ver; şifa veren Sensin. Senin şifandan başka şifa yoktur. Hiçbir hastalık bırakmayan bir şifa ver.",
                "en" to "Remove the harm, O Lord of mankind, and heal, for You are the Healer. There is no healing but Your healing, a healing that leaves no illness behind.",
            ),
            hadith = bukhari(5675),
        ),
        Dua(
            id = "s_healing_seven",
            group = DuaGroup.SUNNAH,
            arabic = "أَسْأَلُ اللَّهَ الْعَظِيمَ رَبَّ الْعَرْشِ الْعَظِيمِ أَنْ يَشْفِيَكَ",
            transliterationTr = "Es'elüllâhe'l-azîm, rabbe'l-arşi'l-azîm, en yeşfiyek.",
            transliterationEn = "As'alullahal-'Azim, Rabbal-'arshil-'azim, an yashfiyak.",
            meanings = mapOf(
                "tr" to "Yüce Arş'ın Rabbi olan yüce Allah'tan sana şifa vermesini dilerim. (Hasta ziyaretinde yedi kez söylenir.)",
                "en" to "I ask Allah the Mighty, Lord of the Mighty Throne, to cure you. (Said seven times when visiting the sick.)",
            ),
            hadith = HadithSource(HadithCollection.ABU_DAWUD, 3106, HadithGrade.SAHIH, "al-Albani"),
            repeatCount = 7,
        ),
        Dua(
            id = "s_travel_return",
            group = DuaGroup.SUNNAH,
            arabic = "لاَ إِلَهَ إِلاَّ اللَّهُ وَحْدَهُ لاَ شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ، وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ، آيِبُونَ تَائِبُونَ عَابِدُونَ سَاجِدُونَ لِرَبِّنَا حَامِدُونَ، صَدَقَ اللَّهُ وَعْدَهُ، وَنَصَرَ عَبْدَهُ، وَهَزَمَ الأَحْزَابَ وَحْدَهُ",
            transliterationTr = "Lâ ilâhe illallâhu vahdehû lâ şerîke leh, lehü'l-mülkü ve lehü'l-hamd, ve hüve alâ külli şey'in kadîr. Âyibûne tâibûne âbidûne sâcidûne li-rabbinâ hâmidûn. Sadakallâhu va'deh, ve nasara abdeh, ve hezeme'l-ahzâbe vahdeh.",
            transliterationEn = "La ilaha illallahu wahdahu la sharika lah, lahul-mulku wa lahul-hamd, wa huwa 'ala kulli shay'in qadir. Ayibuna ta'ibuna 'abiduna sajiduna li-rabbina hamidun. Sadaqallahu wa'dah, wa nasara 'abdah, wa hazamal-ahzaba wahdah.",
            meanings = mapOf(
                "tr" to "Allah'tan başka ilah yoktur; O tektir, ortağı yoktur. Mülk O'nundur, hamd O'na aittir; O her şeye gücü yetendir. Dönenleriz, tövbe edenleriz, ibadet edenleriz, secde edenleriz, Rabbimize hamd edenleriz. Allah vaadini yerine getirdi, kuluna yardım etti ve düşman toplulukları tek başına bozguna uğrattı. (Yolculuktan dönerken okunur.)",
                "en" to "There is no god but Allah alone, without partner; His is the dominion and His is the praise, and He has power over all things. Returning, repenting, worshipping, prostrating, praising our Lord. Allah fulfilled His promise, helped His servant and alone defeated the confederates. (Said when returning from a journey.)",
            ),
            hadith = bukhari(1797),
        ),
        Dua(
            id = "s_worry",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.DISTRESS,
            arabic = "اللَّهُمَّ إِنِّي أَعُوذُ بِكَ مِنَ الْهَمِّ وَالْحَزَنِ، وَالْعَجْزِ وَالْكَسَلِ، وَالْجُبْنِ وَالْبُخْلِ، وَضَلَعِ الدَّيْنِ، وَغَلَبَةِ الرِّجَالِ",
            transliterationTr = "Allâhümme innî eûzü bike mine'l-hemmi ve'l-hazen, ve'l-aczi ve'l-kesel, ve'l-cübni ve'l-buhl, ve dala'i'd-deyn, ve galebeti'r-ricâl.",
            transliterationEn = "Allahumma inni a'udhu bika minal-hammi wal-hazan, wal-'ajzi wal-kasal, wal-jubni wal-bukhl, wa dala'id-dayn, wa ghalabatir-rijal.",
            meanings = mapOf(
                "tr" to "Allah'ım! Kaygıdan ve üzüntüden, acizlikten ve tembellikten, korkaklıktan ve cimrilikten, borcun ağırlığından ve insanların baskısından Sana sığınırım.",
                "en" to "O Allah, I seek refuge in You from worry and grief, from incapacity and laziness, from cowardice and miserliness, from the burden of debt and from being overpowered by men.",
            ),
            hadith = bukhari(6369),
        ),
        Dua(
            id = "s_after_prayer_help",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.AFTER_PRAYER,
            arabic = "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ",
            transliterationTr = "Allâhümme eînnî alâ zikrike ve şükrike ve husni ibâdetik.",
            transliterationEn = "Allahumma a'inni 'ala dhikrika wa shukrika wa husni 'ibadatik.",
            meanings = mapOf(
                "tr" to "Allah'ım! Seni anmak, Sana şükretmek ve Sana güzelce ibadet etmek için bana yardım et.",
                "en" to "O Allah, help me to remember You, to thank You and to worship You well.",
            ),
            hadith = HadithSource(HadithCollection.ABU_DAWUD, 1522, HadithGrade.SAHIH, "al-Albani"),
        ),
        Dua(
            id = "s_after_prayer_salam",
            group = DuaGroup.SUNNAH,
            occasion = DuaOccasion.AFTER_PRAYER,
            arabic = "اللَّهُمَّ أَنْتَ السَّلاَمُ وَمِنْكَ السَّلاَمُ تَبَارَكْتَ ذَا الْجَلاَلِ وَالإِكْرَامِ",
            transliterationTr = "Allâhümme ente's-selâm ve minke's-selâm, tebârekte ze'l-celâli ve'l-ikrâm.",
            transliterationEn = "Allahumma antas-salam wa minkas-salam, tabarakta dhal-jalali wal-ikram.",
            meanings = mapOf(
                "tr" to "Allah'ım! Sen Selâm'sın (her türlü eksiklikten uzaksın), esenlik ancak Sendendir. Ey celal ve ikram sahibi! Sen ne yücesin.",
                "en" to "O Allah, You are Peace and from You comes peace. Blessed are You, Possessor of Majesty and Honour.",
            ),
            hadith = HadithSource(HadithCollection.TIRMIDHI, 298, HadithGrade.SAHIH, "al-Albani, Ahmad Shakir"),
        ),
    )

    /** Remembrances (dhikr), each with an authenticated source. */
    val dhikr: List<Dua> = listOf(
        Dua(
            id = "d_tasbihat",
            group = DuaGroup.DHIKR,
            occasion = DuaOccasion.AFTER_PRAYER,
            arabic = "سُبْحَانَ اللَّهِ • الْحَمْدُ لِلَّهِ • اللَّهُ أَكْبَرُ",
            transliterationTr = "Sübhânallâh (33) • Elhamdülillâh (33) • Allâhu ekber (33)",
            transliterationEn = "Subhan Allah (33) • Alhamdu lillah (33) • Allahu akbar (33)",
            meanings = mapOf(
                "tr" to "Allah'ı her türlü noksanlıktan tenzih ederim • Hamd Allah'a mahsustur • Allah en büyüktür.",
                "en" to "Glory be to Allah • All praise is for Allah • Allah is the Greatest.",
                "ar" to "سبحان الله • الحمد لله • الله أكبر",
                "de" to "Gepriesen sei Allah • Alles Lob gebührt Allah • Allah ist der Größte.",
                "fr" to "Gloire à Allah • Louange à Allah • Allah est le plus Grand.",
                "es" to "Glorificado sea Allah • Toda alabanza es para Allah • Allah es el más Grande.",
                "ru" to "Пречист Аллах • Хвала Аллаху • Аллах велик.",
                "ur" to "اللہ پاک ہے • تمام تعریفیں اللہ کے لیے ہیں • اللہ سب سے بڑا ہے۔",
                "id" to "Maha Suci Allah • Segala puji bagi Allah • Allah Maha Besar.",
                "ms" to "Maha Suci Allah • Segala puji bagi Allah • Allah Maha Besar.",
                "fa" to "پاک و منزه است خدا • ستایش از آنِ خداست • خدا بزرگ‌تر است.",
                "bn" to "আল্লাহ পবিত্র • সমস্ত প্রশংসা আল্লাহর • আল্লাহ সর্বশ্রেষ্ঠ।",
            ),
            hadith = bukhari(843),
            repeatCount = 33,
        ),
        Dua(
            id = "d_subhanallahi_wa_bihamdihi",
            group = DuaGroup.DHIKR,
            arabic = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ",
            transliterationTr = "Sübhânallâhi ve bi-hamdihî",
            transliterationEn = "Subhan Allahi wa bi-hamdihi",
            meanings = mapOf(
                "tr" to "Allah'ı hamd ile tesbih ederim.",
                "en" to "Glory be to Allah and praise be to Him.",
                "ar" to "أنزّه الله تعالى مع حمده.",
                "de" to "Gepriesen sei Allah, und Ihm gebührt das Lob.",
                "fr" to "Gloire et louange à Allah.",
                "es" to "Glorificado sea Allah y alabado sea.",
                "ru" to "Пречист Аллах, и хвала Ему.",
                "ur" to "اللہ پاک ہے اپنی حمد کے ساتھ۔",
                "id" to "Maha Suci Allah dan segala puji bagi-Nya.",
                "ms" to "Maha Suci Allah dan segala puji bagi-Nya.",
                "fa" to "پاک و منزه است خدا و ستایش از آنِ اوست.",
                "bn" to "আল্লাহ পবিত্র এবং সমস্ত প্রশংসা তাঁর।",
            ),
            hadith = bukhari(6405),
            repeatCount = 100,
        ),
        Dua(
            id = "d_tahlil",
            group = DuaGroup.DHIKR,
            arabic = "لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ، وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ",
            transliterationTr = "Lâ ilâhe illallâhu vahdehû lâ şerîke leh, lehü'l-mülkü ve lehü'l-hamdü ve hüve alâ külli şey'in kadîr",
            transliterationEn = "La ilaha illallahu wahdahu la sharika lah, lahul-mulku wa lahul-hamdu wa huwa 'ala kulli shay'in qadir",
            meanings = mapOf(
                "tr" to "Allah'tan başka ilah yoktur; O tektir, ortağı yoktur. Mülk O'nundur, hamd O'na mahsustur ve O her şeye kadirdir.",
                "en" to "There is no god but Allah alone, without partner. His is the dominion and His is the praise, and He has power over all things.",
                "ar" to "لا معبود بحق إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير.",
                "de" to "Es gibt keinen Gott außer Allah, dem Einzigen, Er hat keinen Partner. Sein ist die Herrschaft und Sein ist das Lob, und Er hat Macht über alle Dinge.",
                "fr" to "Il n'y a de divinité qu'Allah, Seul, sans associé. À Lui la royauté, à Lui la louange, et Il est capable de toute chose.",
                "es" to "No hay más dios que Allah, Único, sin asociados. Suyo es el reino y Suya es la alabanza, y Él tiene poder sobre todas las cosas.",
                "ru" to "Нет божества, кроме одного лишь Аллаха, у Него нет сотоварища. Ему принадлежит власть и хвала, и Он над всем властен.",
                "ur" to "اللہ کے سوا کوئی معبود نہیں، وہ اکیلا ہے، اس کا کوئی شریک نہیں، بادشاہی اسی کی ہے اور تعریف اسی کے لیے ہے، اور وہ ہر چیز پر قادر ہے۔",
                "id" to "Tiada Tuhan selain Allah semata, tiada sekutu bagi-Nya. Milik-Nya kerajaan dan bagi-Nya segala puji, dan Dia Maha Kuasa atas segala sesuatu.",
                "ms" to "Tiada Tuhan melainkan Allah yang Esa, tiada sekutu bagi-Nya. Bagi-Nya kerajaan dan bagi-Nya segala puji, dan Dia Maha Berkuasa atas segala sesuatu.",
                "fa" to "معبودی جز خدای یگانه نیست؛ شریکی ندارد. فرمانروایی و ستایش از آنِ اوست و او بر هر چیزی تواناست.",
                "bn" to "আল্লাহ ছাড়া কোনো উপাস্য নেই, তিনি এক, তাঁর কোনো শরিক নেই। রাজত্ব তাঁরই, প্রশংসা তাঁরই, এবং তিনি সব কিছুর উপর ক্ষমতাবান।",
            ),
            hadith = bukhari(6403),
            repeatCount = 100,
        ),
        Dua(
            id = "d_two_words",
            group = DuaGroup.DHIKR,
            arabic = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ",
            transliterationTr = "Sübhânallâhi ve bi-hamdihî, sübhânallâhi'l-azîm",
            transliterationEn = "Subhan Allahi wa bi-hamdihi, Subhan Allahil-'Azim",
            meanings = mapOf(
                "tr" to "Allah'ı hamd ile tesbih ederim; yüce Allah'ı tesbih ederim.",
                "en" to "Glory be to Allah and praise be to Him; glory be to Allah, the Magnificent.",
                "ar" to "أنزّه الله مع حمده، وأنزّه الله العظيم.",
                "de" to "Gepriesen sei Allah und Ihm gebührt das Lob; gepriesen sei Allah, der Allgewaltige.",
                "fr" to "Gloire et louange à Allah ; gloire à Allah le Très-Grand.",
                "es" to "Glorificado sea Allah y alabado sea; glorificado sea Allah, el Grandioso.",
                "ru" to "Пречист Аллах, и хвала Ему; пречист Аллах Великий.",
                "ur" to "اللہ پاک ہے اپنی حمد کے ساتھ، عظمت والا اللہ پاک ہے۔",
                "id" to "Maha Suci Allah dan segala puji bagi-Nya; Maha Suci Allah Yang Maha Agung.",
                "ms" to "Maha Suci Allah dan segala puji bagi-Nya; Maha Suci Allah Yang Maha Agung.",
                "fa" to "پاک و منزه است خدا و ستایش از آنِ اوست؛ پاک و منزه است خدای بزرگ.",
                "bn" to "আল্লাহ পবিত্র এবং প্রশংসা তাঁরই; মহান আল্লাহ পবিত্র।",
            ),
            hadith = bukhari(6406),
        ),
        Dua(
            id = "d_hawqala",
            group = DuaGroup.DHIKR,
            arabic = "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ",
            transliterationTr = "Lâ havle ve lâ kuvvete illâ billâh",
            transliterationEn = "La hawla wa la quwwata illa billah",
            meanings = mapOf(
                "tr" to "Güç ve kuvvet ancak Allah'ın yardımıyladır.",
                "en" to "There is no might nor power except with Allah.",
                "ar" to "لا تحوّل من حال إلى حال ولا قوة إلا بالله.",
                "de" to "Es gibt keine Macht und keine Kraft außer durch Allah.",
                "fr" to "Il n'y a de force ni de puissance qu'en Allah.",
                "es" to "No hay poder ni fuerza sino en Allah.",
                "ru" to "Нет мощи и силы ни у кого, кроме Аллаха.",
                "ur" to "نہ کوئی طاقت ہے نہ قوت مگر اللہ کی مدد سے۔",
                "id" to "Tiada daya dan kekuatan kecuali dengan pertolongan Allah.",
                "ms" to "Tiada daya dan kekuatan melainkan dengan pertolongan Allah.",
                "fa" to "هیچ نیرو و توانی جز به یاری خدا نیست.",
                "bn" to "আল্লাহর সাহায্য ছাড়া কোনো শক্তি ও ক্ষমতা নেই।",
            ),
            hadith = bukhari(6384),
        ),
        Dua(
            id = "d_istighfar",
            group = DuaGroup.DHIKR,
            occasion = DuaOccasion.FORGIVENESS,
            arabic = "أَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ",
            transliterationTr = "Estağfirullâhe ve etûbü ileyh",
            transliterationEn = "Astaghfirullaha wa atubu ilayh",
            meanings = mapOf(
                "tr" to "Allah'tan bağışlanma diler ve O'na tövbe ederim.",
                "en" to "I seek Allah's forgiveness and turn to Him in repentance.",
                "ar" to "أطلب المغفرة من الله وأرجع إليه بالتوبة.",
                "de" to "Ich bitte Allah um Vergebung und wende mich Ihm reumütig zu.",
                "fr" to "Je demande pardon à Allah et je me repens à Lui.",
                "es" to "Pido perdón a Allah y me vuelvo a Él arrepentido.",
                "ru" to "Прошу прощения у Аллаха и каюсь перед Ним.",
                "ur" to "میں اللہ سے بخشش مانگتا ہوں اور اسی کی طرف توبہ کرتا ہوں۔",
                "id" to "Aku memohon ampun kepada Allah dan bertaubat kepada-Nya.",
                "ms" to "Aku memohon ampun kepada Allah dan bertaubat kepada-Nya.",
                "fa" to "از خدا آمرزش می‌خواهم و به سوی او توبه می‌کنم.",
                "bn" to "আমি আল্লাহর কাছে ক্ষমা চাই এবং তাঁর কাছে তওবা করি।",
            ),
            hadith = bukhari(6307),
            repeatCount = 70,
        ),
        Dua(
            id = "d_ayat_al_kursi",
            group = DuaGroup.DHIKR,
            occasion = DuaOccasion.PROTECTION,
            quran = listOf(QuranRef(2, 255)),
        ),
        Dua(
            id = "d_hasbunallah",
            group = DuaGroup.DHIKR,
            quran = listOf(QuranRef(3, 173)),
        ),
        Dua(
            id = "d_hasbiyallah",
            group = DuaGroup.DHIKR,
            quran = listOf(QuranRef(9, 129)),
        ),
        Dua(
            id = "d_istirja",
            group = DuaGroup.DHIKR,
            occasion = DuaOccasion.DISTRESS,
            quran = listOf(QuranRef(2, 156)),
        ),
    )

    val all: List<Dua> = quranDuas + sunnahDuas + dhikr

    fun byId(id: String): Dua? = all.firstOrNull { it.id == id }

    /** Pool for "Dua of the day": Quranic supplications (verified text, recitation audio available). */
    val dailyPool: List<Dua> = quranDuas

    /** Presets for the digital tasbih (each linked to its verified source). */
    val tasbihPresets: List<DhikrPreset> = listOf(
        DhikrPreset("p_subhanallah", "سُبْحَانَ اللَّهِ", "Sübhânallâh", "Subhan Allah", 33, "d_tasbihat"),
        DhikrPreset("p_alhamdulillah", "الْحَمْدُ لِلَّهِ", "Elhamdülillâh", "Alhamdu lillah", 33, "d_tasbihat"),
        DhikrPreset("p_allahuakbar", "اللَّهُ أَكْبَرُ", "Allâhu ekber", "Allahu akbar", 33, "d_tasbihat"),
        DhikrPreset("p_subhanallahi_wa_bihamdihi", "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ", "Sübhânallâhi ve bi-hamdihî", "Subhan Allahi wa bi-hamdihi", 100, "d_subhanallahi_wa_bihamdihi"),
        DhikrPreset("p_tahlil", "لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ", "Lâ ilâhe illallâhu vahdehû lâ şerîke leh", "La ilaha illallahu wahdahu la sharika lah", 100, "d_tahlil"),
        DhikrPreset("p_istighfar", "أَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ", "Estağfirullâhe ve etûbü ileyh", "Astaghfirullaha wa atubu ilayh", 70, "d_istighfar"),
        DhikrPreset("p_hawqala", "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ", "Lâ havle ve lâ kuvvete illâ billâh", "La hawla wa la quwwata illa billah", 33, "d_hawqala"),
        // Salavat: opening of the Salawat al-Ibrahimiyya (Buhârî 3370); the command to send salawat is in al-Ahzab 33:56.
        DhikrPreset("p_salawat", "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ", "Allâhümme salli alâ Muhammedin ve alâ âli Muhammed", "Allahumma salli 'ala Muhammadin wa 'ala ali Muhammad", 100, "s_salawat_ibrahimiyya"),
        // Kalima at-tawhid (Muhammad 47:19).
        DhikrPreset("p_tahlil_short", "لَا إِلَهَ إِلَّا اللَّهُ", "Lâ ilâhe illallâh", "La ilaha illallah", 100, null),
        DhikrPreset("p_free", "", "", "", 0, null),
    )
}
