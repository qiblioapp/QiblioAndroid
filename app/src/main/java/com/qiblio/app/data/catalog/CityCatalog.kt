package com.qiblio.app.data.catalog

import com.qiblio.app.domain.model.City
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Offline list of major cities (city-centre coordinates and IANA time zones). Any other place can
 * be found online through the city search, or set precisely with GPS.
 */
object CityCatalog {

    private fun c(id: String, name: String, cc: String, lat: Double, lng: Double, zone: String) =
        City(id, name, cc, lat, lng, zone)

    val cities: List<City> = listOf(
        // Türkiye
        c("tr_istanbul", "İstanbul", "TR", 41.0082, 28.9784, "Europe/Istanbul"),
        c("tr_ankara", "Ankara", "TR", 39.9334, 32.8597, "Europe/Istanbul"),
        c("tr_izmir", "İzmir", "TR", 38.4237, 27.1428, "Europe/Istanbul"),
        c("tr_bursa", "Bursa", "TR", 40.1885, 29.0610, "Europe/Istanbul"),
        c("tr_antalya", "Antalya", "TR", 36.8969, 30.7133, "Europe/Istanbul"),
        c("tr_konya", "Konya", "TR", 37.8746, 32.4932, "Europe/Istanbul"),
        c("tr_adana", "Adana", "TR", 37.0000, 35.3213, "Europe/Istanbul"),
        c("tr_gaziantep", "Gaziantep", "TR", 37.0662, 37.3833, "Europe/Istanbul"),
        c("tr_sanliurfa", "Şanlıurfa", "TR", 37.1591, 38.7969, "Europe/Istanbul"),
        c("tr_kayseri", "Kayseri", "TR", 38.7205, 35.4826, "Europe/Istanbul"),
        c("tr_mersin", "Mersin", "TR", 36.8121, 34.6415, "Europe/Istanbul"),
        c("tr_diyarbakir", "Diyarbakır", "TR", 37.9144, 40.2306, "Europe/Istanbul"),
        c("tr_samsun", "Samsun", "TR", 41.2867, 36.3300, "Europe/Istanbul"),
        c("tr_trabzon", "Trabzon", "TR", 41.0027, 39.7168, "Europe/Istanbul"),
        c("tr_erzurum", "Erzurum", "TR", 39.9043, 41.2679, "Europe/Istanbul"),
        c("tr_eskisehir", "Eskişehir", "TR", 39.7767, 30.5206, "Europe/Istanbul"),
        c("tr_malatya", "Malatya", "TR", 38.3552, 38.3095, "Europe/Istanbul"),
        c("tr_van", "Van", "TR", 38.5012, 43.3729, "Europe/Istanbul"),
        c("tr_sakarya", "Sakarya", "TR", 40.7569, 30.3781, "Europe/Istanbul"),
        c("tr_kocaeli", "Kocaeli", "TR", 40.7654, 29.9408, "Europe/Istanbul"),
        c("tr_denizli", "Denizli", "TR", 37.7765, 29.0864, "Europe/Istanbul"),
        c("tr_manisa", "Manisa", "TR", 38.6191, 27.4289, "Europe/Istanbul"),
        c("tr_hatay", "Hatay", "TR", 36.2021, 36.1600, "Europe/Istanbul"),
        c("tr_kahramanmaras", "Kahramanmaraş", "TR", 37.5858, 36.9371, "Europe/Istanbul"),
        c("tr_mardin", "Mardin", "TR", 37.3212, 40.7245, "Europe/Istanbul"),
        c("tr_sivas", "Sivas", "TR", 39.7477, 37.0179, "Europe/Istanbul"),
        c("tr_elazig", "Elazığ", "TR", 38.6810, 39.2264, "Europe/Istanbul"),
        c("tr_tekirdag", "Tekirdağ", "TR", 40.9781, 27.5117, "Europe/Istanbul"),
        c("tr_balikesir", "Balıkesir", "TR", 39.6484, 27.8826, "Europe/Istanbul"),
        c("tr_aydin", "Aydın", "TR", 37.8560, 27.8416, "Europe/Istanbul"),
        c("tr_mugla", "Muğla", "TR", 37.2153, 28.3636, "Europe/Istanbul"),
        c("tr_ordu", "Ordu", "TR", 40.9839, 37.8764, "Europe/Istanbul"),
        c("tr_rize", "Rize", "TR", 41.0201, 40.5234, "Europe/Istanbul"),
        c("tr_edirne", "Edirne", "TR", 41.6771, 26.5557, "Europe/Istanbul"),
        c("tr_canakkale", "Çanakkale", "TR", 40.1553, 26.4142, "Europe/Istanbul"),
        c("tr_afyon", "Afyonkarahisar", "TR", 38.7507, 30.5567, "Europe/Istanbul"),
        c("tr_batman", "Batman", "TR", 37.8812, 41.1351, "Europe/Istanbul"),
        c("tr_zonguldak", "Zonguldak", "TR", 41.4564, 31.7987, "Europe/Istanbul"),
        // Arabian Peninsula & Middle East
        c("sa_makkah", "Makkah", "SA", 21.4225, 39.8262, "Asia/Riyadh"),
        c("sa_madinah", "Madinah", "SA", 24.4686, 39.6142, "Asia/Riyadh"),
        c("sa_riyadh", "Riyadh", "SA", 24.7136, 46.6753, "Asia/Riyadh"),
        c("sa_jeddah", "Jeddah", "SA", 21.4858, 39.1925, "Asia/Riyadh"),
        c("ae_dubai", "Dubai", "AE", 25.2048, 55.2708, "Asia/Dubai"),
        c("ae_abudhabi", "Abu Dhabi", "AE", 24.4539, 54.3773, "Asia/Dubai"),
        c("qa_doha", "Doha", "QA", 25.2854, 51.5310, "Asia/Qatar"),
        c("kw_kuwait", "Kuwait City", "KW", 29.3759, 47.9774, "Asia/Kuwait"),
        c("bh_manama", "Manama", "BH", 26.2285, 50.5860, "Asia/Bahrain"),
        c("om_muscat", "Muscat", "OM", 23.5880, 58.3829, "Asia/Muscat"),
        c("jo_amman", "Amman", "JO", 31.9454, 35.9284, "Asia/Amman"),
        c("ps_quds", "Al-Quds (Jerusalem)", "PS", 31.7683, 35.2137, "Asia/Jerusalem"),
        c("lb_beirut", "Beirut", "LB", 33.8938, 35.5018, "Asia/Beirut"),
        c("sy_damascus", "Damascus", "SY", 33.5138, 36.2765, "Asia/Damascus"),
        c("iq_baghdad", "Baghdad", "IQ", 33.3152, 44.3661, "Asia/Baghdad"),
        c("ir_tehran", "Tehran", "IR", 35.6892, 51.3890, "Asia/Tehran"),
        c("ir_mashhad", "Mashhad", "IR", 36.2605, 59.6168, "Asia/Tehran"),
        // Africa
        c("eg_cairo", "Cairo", "EG", 30.0444, 31.2357, "Africa/Cairo"),
        c("eg_alexandria", "Alexandria", "EG", 31.2001, 29.9187, "Africa/Cairo"),
        c("ma_casablanca", "Casablanca", "MA", 33.5731, -7.5898, "Africa/Casablanca"),
        c("ma_rabat", "Rabat", "MA", 34.0209, -6.8416, "Africa/Casablanca"),
        c("dz_algiers", "Algiers", "DZ", 36.7538, 3.0588, "Africa/Algiers"),
        c("tn_tunis", "Tunis", "TN", 36.8065, 10.1815, "Africa/Tunis"),
        c("ly_tripoli", "Tripoli", "LY", 32.8872, 13.1913, "Africa/Tripoli"),
        c("sd_khartoum", "Khartoum", "SD", 15.5007, 32.5599, "Africa/Khartoum"),
        c("sn_dakar", "Dakar", "SN", 14.7167, -17.4677, "Africa/Dakar"),
        c("ng_lagos", "Lagos", "NG", 6.5244, 3.3792, "Africa/Lagos"),
        c("ng_kano", "Kano", "NG", 12.0022, 8.5920, "Africa/Lagos"),
        c("ng_abuja", "Abuja", "NG", 9.0765, 7.3986, "Africa/Lagos"),
        c("ke_nairobi", "Nairobi", "KE", -1.2921, 36.8219, "Africa/Nairobi"),
        c("so_mogadishu", "Mogadishu", "SO", 2.0469, 45.3182, "Africa/Mogadishu"),
        c("tz_daressalaam", "Dar es Salaam", "TZ", -6.7924, 39.2083, "Africa/Dar_es_Salaam"),
        c("za_johannesburg", "Johannesburg", "ZA", -26.2041, 28.0473, "Africa/Johannesburg"),
        c("za_capetown", "Cape Town", "ZA", -33.9249, 18.4241, "Africa/Johannesburg"),
        // Central & South Asia
        c("az_baku", "Baku", "AZ", 40.4093, 49.8671, "Asia/Baku"),
        c("uz_tashkent", "Tashkent", "UZ", 41.2995, 69.2401, "Asia/Tashkent"),
        c("kz_almaty", "Almaty", "KZ", 43.2220, 76.8512, "Asia/Almaty"),
        c("kg_bishkek", "Bishkek", "KG", 42.8746, 74.5698, "Asia/Bishkek"),
        c("tj_dushanbe", "Dushanbe", "TJ", 38.5598, 68.7870, "Asia/Dushanbe"),
        c("tm_ashgabat", "Ashgabat", "TM", 37.9601, 58.3261, "Asia/Ashgabat"),
        c("af_kabul", "Kabul", "AF", 34.5553, 69.2075, "Asia/Kabul"),
        c("pk_islamabad", "Islamabad", "PK", 33.6844, 73.0479, "Asia/Karachi"),
        c("pk_karachi", "Karachi", "PK", 24.8607, 67.0011, "Asia/Karachi"),
        c("pk_lahore", "Lahore", "PK", 31.5204, 74.3587, "Asia/Karachi"),
        c("in_delhi", "New Delhi", "IN", 28.6139, 77.2090, "Asia/Kolkata"),
        c("in_mumbai", "Mumbai", "IN", 19.0760, 72.8777, "Asia/Kolkata"),
        c("in_hyderabad", "Hyderabad", "IN", 17.3850, 78.4867, "Asia/Kolkata"),
        c("bd_dhaka", "Dhaka", "BD", 23.8103, 90.4125, "Asia/Dhaka"),
        // Southeast Asia
        c("id_jakarta", "Jakarta", "ID", -6.2088, 106.8456, "Asia/Jakarta"),
        c("id_surabaya", "Surabaya", "ID", -7.2575, 112.7521, "Asia/Jakarta"),
        c("id_bandung", "Bandung", "ID", -6.9175, 107.6191, "Asia/Jakarta"),
        c("my_kualalumpur", "Kuala Lumpur", "MY", 3.1390, 101.6869, "Asia/Kuala_Lumpur"),
        c("sg_singapore", "Singapore", "SG", 1.3521, 103.8198, "Asia/Singapore"),
        c("bn_bsb", "Bandar Seri Begawan", "BN", 4.9031, 114.9398, "Asia/Brunei"),
        // Europe
        c("ba_sarajevo", "Sarajevo", "BA", 43.8563, 18.4131, "Europe/Sarajevo"),
        c("al_tirana", "Tirana", "AL", 41.3275, 19.8187, "Europe/Tirane"),
        c("xk_pristina", "Pristina", "XK", 42.6629, 21.1655, "Europe/Belgrade"),
        c("mk_skopje", "Skopje", "MK", 41.9981, 21.4254, "Europe/Skopje"),
        c("bg_sofia", "Sofia", "BG", 42.6977, 23.3219, "Europe/Sofia"),
        c("cy_lefkosa", "Lefkoşa", "CY", 35.1856, 33.3823, "Asia/Nicosia"),
        c("gb_london", "London", "GB", 51.5074, -0.1278, "Europe/London"),
        c("gb_birmingham", "Birmingham", "GB", 52.4862, -1.8904, "Europe/London"),
        c("fr_paris", "Paris", "FR", 48.8566, 2.3522, "Europe/Paris"),
        c("de_berlin", "Berlin", "DE", 52.5200, 13.4050, "Europe/Berlin"),
        c("de_hamburg", "Hamburg", "DE", 53.5511, 9.9937, "Europe/Berlin"),
        c("de_koeln", "Köln", "DE", 50.9375, 6.9603, "Europe/Berlin"),
        c("de_frankfurt", "Frankfurt am Main", "DE", 50.1109, 8.6821, "Europe/Berlin"),
        c("de_muenchen", "München", "DE", 48.1351, 11.5820, "Europe/Berlin"),
        c("nl_amsterdam", "Amsterdam", "NL", 52.3676, 4.9041, "Europe/Amsterdam"),
        c("be_brussels", "Brussels", "BE", 50.8503, 4.3517, "Europe/Brussels"),
        c("at_vienna", "Wien", "AT", 48.2082, 16.3738, "Europe/Vienna"),
        c("ch_zurich", "Zürich", "CH", 47.3769, 8.5417, "Europe/Zurich"),
        c("se_stockholm", "Stockholm", "SE", 59.3293, 18.0686, "Europe/Stockholm"),
        c("no_oslo", "Oslo", "NO", 59.9139, 10.7522, "Europe/Oslo"),
        c("dk_copenhagen", "København", "DK", 55.6761, 12.5683, "Europe/Copenhagen"),
        c("es_madrid", "Madrid", "ES", 40.4168, -3.7038, "Europe/Madrid"),
        c("es_barcelona", "Barcelona", "ES", 41.3874, 2.1686, "Europe/Madrid"),
        c("it_rome", "Roma", "IT", 41.9028, 12.4964, "Europe/Rome"),
        c("ru_moscow", "Москва", "RU", 55.7558, 37.6173, "Europe/Moscow"),
        c("ru_kazan", "Казань", "RU", 55.7887, 49.1221, "Europe/Moscow"),
        c("ru_makhachkala", "Махачкала", "RU", 42.9849, 47.5047, "Europe/Moscow"),
        c("ru_ufa", "Уфа", "RU", 54.7388, 55.9721, "Asia/Yekaterinburg"),
        // Americas & Oceania
        c("us_newyork", "New York", "US", 40.7128, -74.0060, "America/New_York"),
        c("us_chicago", "Chicago", "US", 41.8781, -87.6298, "America/Chicago"),
        c("us_houston", "Houston", "US", 29.7604, -95.3698, "America/Chicago"),
        c("us_losangeles", "Los Angeles", "US", 34.0522, -118.2437, "America/Los_Angeles"),
        c("ca_toronto", "Toronto", "CA", 43.6532, -79.3832, "America/Toronto"),
        c("ca_montreal", "Montréal", "CA", 45.5017, -73.5673, "America/Toronto"),
        c("au_sydney", "Sydney", "AU", -33.8688, 151.2093, "Australia/Sydney"),
        c("au_melbourne", "Melbourne", "AU", -37.8136, 144.9631, "Australia/Melbourne"),
    )

    fun byId(id: String?): City? = cities.firstOrNull { it.id == id }

    /** Nearest catalog city within [maxKm] of the given point. */
    fun nearest(latitude: Double, longitude: Double, maxKm: Double = 40.0): City? =
        cities.map { it to distanceKm(latitude, longitude, it.latitude, it.longitude) }
            .filter { it.second <= maxKm }
            .minByOrNull { it.second }
            ?.first

    fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371.0088
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
