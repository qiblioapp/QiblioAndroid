package com.qiblio.app.domain.learning

/**
 * Structure of the Education Center's textbook modules (§8–§12). The texts themselves are bundled lessons
 * (assets/learning/lessons_tr.json, pack v2); this outline lists every topic and heading the modules must
 * eventually contain, so the app can show honestly what is written and what is still being prepared.
 *
 * Lesson categories:
 *  - "prophets"            25 prophets, one lesson each ("pro_01_adem" …), headings = [prophetHeadings]
 *  - "siyer_mekke"/"siyer_medine"  one lesson per topic, in chronological order
 *  - "ilmihal_common"      topics that are the same in all four madhhabs (shown in every madhhab tab)
 *  - "ilmihal_<madhhab>"   one lesson per topic and madhhab: "ilm_<madhhab>_<topic>" — rulings are never mixed
 *  - "ilmihal_compare"     comparison tables ("cmp_<topic>")
 *  - "caliphs"             four lessons, headings = [caliphHeadings]
 * Old categories (guides, concepts, ahlak — §12) no longer exist; their texts were moved into these modules.
 */
enum class Madhhab(val key: String, val label: String) {
    HANAFI("hanafi", "Hanefî"),
    SHAFII("shafii", "Şâfiî"),
    MALIKI("maliki", "Mâlikî"),
    HANBALI("hanbali", "Hanbelî"),
}

data class OutlineItem(val key: String, val title: String)

data class Prophet(val order: Int, val key: String, val name: String, val arabic: String) {
    /** ASCII digits regardless of the device locale (String.format would localise them). */
    val lessonId: String get() = "pro_" + order.toString().padStart(2, '0') + "_" + key
}

data class Caliph(val order: Int, val key: String, val name: String, val years: String) {
    val lessonId: String get() = "hal_$key"
}

object CurriculumOutline {
    const val PROPHETS = "prophets"
    const val SIYER_MEKKE = "siyer_mekke"
    const val SIYER_MEDINE = "siyer_medine"
    const val ILMIHAL_COMMON = "ilmihal_common"
    const val ILMIHAL_COMPARE = "ilmihal_compare"
    const val CALIPHS = "caliphs"

    fun ilmihalCategory(m: Madhhab) = "ilmihal_${m.key}"
    fun ilmihalLessonId(m: Madhhab, topic: String) = "ilm_${m.key}_$topic"
    fun compareLessonId(topic: String) = "cmp_$topic"

    /** Categories from earlier versions and where their content lives now (§12). */
    val legacyCategories: Map<String, String> = mapOf("guides" to "ilmihal", "concepts" to "ilmihal", "ahlak" to "ilmihal")

    val prophets: List<Prophet> = listOf(
        Prophet(1, "adem", "Hz. Âdem", "آدم"), Prophet(2, "idris", "Hz. İdrîs", "إدريس"), Prophet(3, "nuh", "Hz. Nûh", "نوح"),
        Prophet(4, "hud", "Hz. Hûd", "هود"), Prophet(5, "salih", "Hz. Sâlih", "صالح"), Prophet(6, "ibrahim", "Hz. İbrâhîm", "إبراهيم"),
        Prophet(7, "lut", "Hz. Lût", "لوط"), Prophet(8, "ismail", "Hz. İsmâil", "إسماعيل"), Prophet(9, "ishak", "Hz. İshâk", "إسحاق"),
        Prophet(10, "yakub", "Hz. Ya'kûb", "يعقوب"), Prophet(11, "yusuf", "Hz. Yûsuf", "يوسف"), Prophet(12, "eyyub", "Hz. Eyyûb", "أيوب"),
        Prophet(13, "suayb", "Hz. Şuayb", "شعيب"), Prophet(14, "musa", "Hz. Mûsâ", "موسى"), Prophet(15, "harun", "Hz. Hârûn", "هارون"),
        Prophet(16, "zulkifl", "Hz. Zülkifl", "ذو الكفل"), Prophet(17, "davud", "Hz. Dâvûd", "داود"), Prophet(18, "suleyman", "Hz. Süleymân", "سليمان"),
        Prophet(19, "ilyas", "Hz. İlyâs", "إلياس"), Prophet(20, "elyesa", "Hz. Elyesa'", "اليسع"), Prophet(21, "yunus", "Hz. Yûnus", "يونس"),
        Prophet(22, "zekeriyya", "Hz. Zekeriyyâ", "زكريا"), Prophet(23, "yahya", "Hz. Yahyâ", "يحيى"), Prophet(24, "isa", "Hz. Îsâ", "عيسى"),
        Prophet(25, "muhammed", "Hz. Muhammed", "محمد"),
    )

    /** §8: the headings every prophet page should have (order matters). */
    val prophetHeadings: List<String> = listOf(
        "Adı ve bilinen diğer isimleri", "Yaşadığı dönem", "Tarihsel ve coğrafi bağlam", "Soyu ve ailesi", "Yaşadığı toplum",
        "Peygamberlik görevi", "Kavmine gönderiliş amacı", "Tebliğ ettiği mesajlar", "Önemli hayat olayları", "Karşılaştığı zorluklar",
        "Sabır ve mücadelesi", "Kur'an'da geçtiği ayetler", "Mucizeleri", "Hadislerdeki yeri", "Hayatından çıkarılacak dersler",
        "İslam kaynaklarındaki önemi", "Güvenilir kaynakça",
    )

    val siyerMekke: List<OutlineItem> = listOf(
        OutlineItem("oncesi", "İslam öncesi Mekke"), OutlineItem("dogum", "Hz. Muhammed'in doğumu"),
        OutlineItem("cocukluk", "Çocukluk ve gençlik yılları"), OutlineItem("aile", "Ailesi ve soyu"),
        OutlineItem("hatice", "Hz. Hatice ile evliliği"), OutlineItem("ilk_vahiy", "İlk vahiy"),
        OutlineItem("nubuvvet", "Peygamberliğin başlangıcı"), OutlineItem("ilk_muslumanlar", "İlk Müslümanlar"),
        OutlineItem("gizli_davet", "Gizli davet dönemi"), OutlineItem("acik_davet", "Açık davet dönemi"),
        OutlineItem("baskilar", "Müşriklerin baskıları"), OutlineItem("eziyetler", "Müslümanlara yapılan eziyetler"),
        OutlineItem("habesistan", "Habeşistan hicretleri"), OutlineItem("boykot", "Boykot yılları"),
        OutlineItem("huzun", "Hüzün yılı"), OutlineItem("taif", "Taif yolculuğu"), OutlineItem("isra_mirac", "İsra ve Miraç"),
        OutlineItem("akabe", "Akabe biatları"), OutlineItem("hicret_hazirlik", "Hicret hazırlıkları"),
        OutlineItem("hicret", "Medine'ye hicret"),
    )

    val siyerMedine: List<OutlineItem> = listOf(
        OutlineItem("varis", "Medine'ye varış"), OutlineItem("mescid", "Mescid-i Nebevî'nin inşası"),
        OutlineItem("kardeslik", "Muhacir ve Ensar kardeşliği"), OutlineItem("sozlesme", "Medine Sözleşmesi"),
        OutlineItem("toplum", "Medine toplumunun oluşumu"), OutlineItem("bedir", "Bedir Savaşı"), OutlineItem("uhud", "Uhud Savaşı"),
        OutlineItem("hendek", "Hendek Savaşı"), OutlineItem("hudeybiye", "Hudeybiye Antlaşması"), OutlineItem("hayber", "Hayber'in fethi"),
        OutlineItem("mekke_fethi", "Mekke'nin fethi"), OutlineItem("huneyn", "Huneyn Seferi"), OutlineItem("tebuk", "Tebük Seferi"),
        OutlineItem("yayilma", "İslam'ın Arap Yarımadası'nda yayılması"), OutlineItem("veda_hacci", "Veda Haccı"),
        OutlineItem("veda_hutbesi", "Veda Hutbesi"), OutlineItem("vefat", "Hz. Muhammed'in vefatı"), OutlineItem("miras", "Bıraktığı miras"),
    )

    fun siyerLessonId(period: String, topic: String) = "siy_${period}_$topic"

    /** §10: the 23 topics of every madhhab tab, in this order. */
    val ilmihalTopics: List<OutlineItem> = listOf(
        OutlineItem("iman", "İmanın altı esası"), OutlineItem("islam", "İslam'ın beş şartı"), OutlineItem("abdest", "Abdest"),
        OutlineItem("abdest_farz", "Abdestin farzları ve sünnetleri"), OutlineItem("abdest_bozan", "Abdesti bozan durumlar"),
        OutlineItem("gusul", "Gusül"), OutlineItem("gusul_farz", "Guslün farzları ve sünnetleri"), OutlineItem("teyemmum", "Teyemmüm"),
        OutlineItem("namaz", "Beş vakit namaz"), OutlineItem("rekat", "Namazların rekât sayıları"), OutlineItem("namaz_farz", "Namazın farzları"),
        OutlineItem("namaz_vacip", "Namazın vacipleri ve sünnetleri"), OutlineItem("namaz_bozan", "Namazı bozan durumlar"),
        OutlineItem("cemaat", "Cemaatle namaz"), OutlineItem("cuma", "Cuma namazı"), OutlineItem("bayram", "Bayram namazları"),
        OutlineItem("oruc", "Ramazan orucu"), OutlineItem("oruc_bozan", "Orucu bozan ve bozmayan durumlar"), OutlineItem("zekat", "Zekât"),
        OutlineItem("zekat_hesap", "Zekâtın şartları ve hesaplanması"), OutlineItem("hac", "Hac"), OutlineItem("umre", "Umre"),
        OutlineItem("kurban", "Kurban ibadeti ve şartları"),
    )

    /** Topics whose teaching is identical in the four madhhabs: written once, shown in every tab. */
    val commonIlmihalTopics: Set<String> = setOf("iman", "islam")

    val caliphs: List<Caliph> = listOf(
        Caliph(1, "ebubekir", "Hz. Ebûbekir", "632–634"), Caliph(2, "omer", "Hz. Ömer", "634–644"),
        Caliph(3, "osman", "Hz. Osman", "644–656"), Caliph(4, "ali", "Hz. Ali", "656–661"),
    )

    /** §11: the headings of every caliph page. */
    val caliphHeadings: List<String> = listOf(
        "Hayatı ve doğumu", "Ailesi ve soyu", "İslam öncesi hayatı", "Müslüman oluşu", "Hz. Muhammed ile ilişkisi",
        "İslam'a katkıları", "Halife seçilme süreci", "Halifelik dönemi", "Siyasi gelişmeler", "Askerî gelişmeler ve fetihler",
        "İdari düzenlemeler", "Ekonomik gelişmeler", "Dönemin önemli şahsiyetleri", "Karşılaşılan sorunlar", "Vefatı", "Tarihsel mirası",
    )

    /** "## " headings present in a lesson body (normalised for comparison). */
    fun headingsIn(body: String): Set<String> =
        body.lines().filter { it.trim().startsWith("## ") }.map { norm(it.trim().removePrefix("## ")) }.toSet()

    /** Required headings that the body does not contain yet (shown as "being prepared"). */
    fun missingHeadings(body: String, required: List<String>, alsoPresent: Set<String> = emptySet()): List<String> {
        val present = headingsIn(body) + alsoPresent.map(::norm)
        return required.filter { norm(it) !in present }
    }

    private fun norm(s: String) = s.trim().lowercase().replace("’", "'")
}
