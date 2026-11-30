package com.qiblio.app.data.platform

/** An adhan recording with a verified open licence. Recordings without a clear licence are never used. */
data class AdhanEntry(
    val id: String,
    val title: String,
    val reciter: String?,
    val license: String,
    val attribution: String,
    val sourceUrl: String,
    val url: String,
    val durationSec: Int?,
    val sha256: String?,
)

object AdhanCatalog {
    const val BUILT_IN_ID = "builtin_aaqib_azeez"

    /**
     * "The Adhan - Muslim Call to Prayer - Aaqib Azeez.mp3", Wikimedia Commons, own work, CC BY-SA 4.0.
     * The file is downloaded on demand from Wikimedia (it is not bundled in the APK).
     */
    val builtIn = AdhanEntry(
        id = BUILT_IN_ID,
        title = "Aaqib Azeez",
        reciter = "Aaqib Azeez",
        license = "CC BY-SA 4.0",
        attribution = "Aaqib Azeez — Wikimedia Commons (Atcovi), CC BY-SA 4.0",
        sourceUrl = "https://commons.wikimedia.org/wiki/File:The_Adhan_-_Muslim_Call_to_Prayer_-_Aaqib_Azeez.mp3",
        url = "https://upload.wikimedia.org/wikipedia/commons/7/7d/The_Adhan_-_Muslim_Call_to_Prayer_-_Aaqib_Azeez.mp3",
        durationSec = 87,
        sha256 = null,
    )

    fun merge(server: List<AdhanDto>, absolute: (String) -> String): List<AdhanEntry> =
        listOf(builtIn) + server.filter { it.url != null && it.sourceUrl != builtIn.sourceUrl }.map {
            AdhanEntry("server_${it.id}", it.title, it.reciter, it.license, it.attribution, it.sourceUrl,
                absolute(it.url!!), it.durationSec, it.sha256)
        }
}
