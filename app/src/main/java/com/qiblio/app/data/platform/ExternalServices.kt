package com.qiblio.app.data.platform

import android.content.Context
import com.qiblio.app.BuildConfig
import com.qiblio.app.domain.places.MosqueCandidate
import com.qiblio.app.domain.places.MosqueError
import com.qiblio.app.domain.places.MosqueFetchPolicy
import com.qiblio.app.domain.places.MosqueMerge
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// ====================================================================== mosques (OpenStreetMap / Overpass)
data class Mosque(
    val id: Long,
    val name: String?,
    val latitude: Double,
    val longitude: Double,
    val address: String?,
    val distanceKm: Double,
)

fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * 6371.0 * asin(sqrt(a))
}

/** A mosque search result. [stale] marks earlier real results shown because no server answered now. */
data class MosqueSearch(
    val mosques: List<Mosque>,
    val fetchedAtMs: Long,
    val stale: Boolean = false,
    val staleReason: MosqueError? = null,
)

/** A failed search with the reason the app explains to the user. */
class MosqueSearchException(val reason: MosqueError, cause: Throwable?) : Exception(reason.name, cause)

/**
 * Real mosque data from OpenStreetMap via the public Overpass API. Nothing is invented: places
 * missing in OSM are simply not shown (anyone can add them at openstreetmap.org).
 *
 * Coverage: besides amenity=place_of_worship + religion=muslim, mosques that are only mapped as
 * building=mosque, or as a place of worship without a religion tag but with a mosque name
 * ("… Camii", "Mescidi", "Masjid" …), are included. The same mosque mapped twice (point and
 * outline) is merged by [MosqueMerge]. When the main Overpass server is busy, public mirrors are
 * tried in turn. Only the search centre and radius are sent; nothing is stored on a server.
 *
 * Reliability (see [MosqueFetchPolicy]): Overpass gets its own short timeouts and the whole search a
 * deadline, so the screen never loads endlessly; requests are cancelled when the screen goes away; a
 * second search waits for the polite gap instead of failing; when every server fails, the last real
 * results for the same area (at most 7 days old) are shown with their date. That fallback cache
 * lives only in the app's cache folder (at most 20 searches).
 */
@Singleton
class MosqueRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    client: OkHttpClient,
) {
    /** The shared client is tuned for large Quran downloads (90 s read); Overpass needs short limits. */
    private val http: OkHttpClient = client.newBuilder()
        .connectTimeout(MosqueFetchPolicy.CONNECT_TIMEOUT_S, TimeUnit.SECONDS)
        .readTimeout(MosqueFetchPolicy.READ_TIMEOUT_S, TimeUnit.SECONDS)
        .callTimeout(MosqueFetchPolicy.CALL_TIMEOUT_S, TimeUnit.SECONDS)
        .build()
    private val memory = LinkedHashMap<String, MosqueSearch>()
    private val diskDir = File(context.cacheDir, "mosques")
    private val gate = Mutex()
    private var lastRequestAt = 0L

    suspend fun nearby(latitude: Double, longitude: Double, radiusMeters: Int, language: String): Result<MosqueSearch> =
        withContext(Dispatchers.IO) {
            val key = MosqueFetchPolicy.cacheKey(latitude, longitude, radiusMeters)
            memory[key]?.takeIf { MosqueFetchPolicy.isFresh(it.fetchedAtMs, System.currentTimeMillis()) }
                ?.let { return@withContext Result.success(it) }
            gate.withLock {
                delay(MosqueFetchPolicy.waitBeforeRequest(System.currentTimeMillis(), lastRequestAt))
                lastRequestAt = System.currentTimeMillis()
            }
            val query = buildQuery(latitude, longitude, radiusMeters)
            var lastError: Throwable? = null
            val list = withTimeoutOrNull(MosqueFetchPolicy.TOTAL_DEADLINE_MS) {
                for (endpoint in OVERPASS_ENDPOINTS) {
                    val attempt = runCatching { fetch(endpoint, query, latitude, longitude, language) }
                    val error = attempt.exceptionOrNull()
                    if (error == null) return@withTimeoutOrNull attempt.getOrThrow()
                    if (error is CancellationException) throw error
                    lastError = error
                }
                null
            }
            if (list != null) {
                val search = MosqueSearch(list, System.currentTimeMillis())
                memory[key] = search
                if (memory.size > 20) memory.remove(memory.keys.first())
                writeDisk(key, search)
                return@withContext Result.success(search)
            }
            val reason = MosqueFetchPolicy.classify(lastError ?: MosqueFetchPolicy.DeadlineExceeded(), isNetworkAvailable())
            val previous = (memory[key] ?: readDisk(key))
                ?.takeIf { MosqueFetchPolicy.isUsableStale(it.fetchedAtMs, System.currentTimeMillis()) }
            if (previous != null) {
                Result.success(previous.copy(stale = true, staleReason = reason))
            } else {
                Result.failure(MosqueSearchException(reason, lastError))
            }
        }

    /** One Overpass request; cancelling the coroutine cancels the HTTP call. */
    private suspend fun fetch(endpoint: String, query: String, lat: Double, lon: Double, language: String): List<Mosque> {
        val request = Request.Builder().url(endpoint).post(FormBody.Builder().add("data", query).build()).build()
        val call = http.newCall(request)
        return suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { runCatching { call.cancel() } }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = runCatching {
                        response.use {
                            if (!it.isSuccessful) throw IOException("http_${it.code}")
                            parse(it.body?.string().orEmpty(), lat, lon, language)
                        }
                    }
                    result.fold({ cont.resume(it) }, { cont.resumeWithException(it) })
                }
            })
        }
    }

    private fun isNetworkAvailable(): Boolean = runCatching {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return@runCatching true
        val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)

    private fun writeDisk(key: String, search: MosqueSearch) {
        runCatching {
            diskDir.mkdirs()
            val json = buildJsonObject {
                put("fetchedAt", search.fetchedAtMs)
                put("items", buildJsonArray {
                    search.mosques.forEach { m ->
                        add(buildJsonObject {
                            put("id", m.id); put("name", m.name); put("lat", m.latitude); put("lon", m.longitude)
                            put("address", m.address); put("km", m.distanceKm)
                        })
                    }
                })
            }
            File(diskDir, "$key.json").writeText(json.toString())
            val now = System.currentTimeMillis()
            diskDir.listFiles()?.sortedByDescending { it.lastModified() }?.forEachIndexed { i, f ->
                if (i >= 20 || !MosqueFetchPolicy.isUsableStale(f.lastModified(), now)) f.delete()
            }
        }
    }

    private fun readDisk(key: String): MosqueSearch? = runCatching {
        val o = Json.parseToJsonElement(File(diskDir, "$key.json").readText()).jsonObject
        MosqueSearch(
            mosques = o["items"]!!.jsonArray.map { e ->
                val m = e.jsonObject
                Mosque(
                    id = m["id"]!!.jsonPrimitive.long,
                    name = m["name"]?.jsonPrimitive?.contentOrNull,
                    latitude = m["lat"]!!.jsonPrimitive.double,
                    longitude = m["lon"]!!.jsonPrimitive.double,
                    address = m["address"]?.jsonPrimitive?.contentOrNull,
                    distanceKm = m["km"]!!.jsonPrimitive.double,
                )
            },
            fetchedAtMs = o["fetchedAt"]!!.jsonPrimitive.long,
        )
    }.getOrNull()

    private fun buildQuery(latitude: Double, longitude: Double, radiusMeters: Int): String {
        val around = "(around:$radiusMeters,$latitude,$longitude)"
        val names = "Cami|Camii|Mescit|Mescid|Mescidi|Namazgah|Musalla|Mosque|Masjid|Moschee|Mosquée|Mezquita|Мечеть|مسجد|جامع"
        return buildString {
            append("[out:json][timeout:${MosqueFetchPolicy.SERVER_TIMEOUT_S}];(")
            append("nwr[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"]$around;")
            append("nwr[\"building\"=\"mosque\"]$around;")
            append("nwr[\"amenity\"=\"place_of_worship\"][!\"religion\"][\"name\"~\"$names\",i]$around;")
            append(");out center tags;")
        }
    }

    private fun parse(body: String, lat: Double, lon: Double, language: String): List<Mosque> {
        val elements = Json.parseToJsonElement(body).jsonObject["elements"]?.jsonArray ?: return emptyList()
        val candidates = elements.mapNotNull { e ->
            val o = e.jsonObject
            val center = o["center"]?.jsonObject
            val mLat = (o["lat"] ?: center?.get("lat"))?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val mLon = (o["lon"] ?: center?.get("lon"))?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val tags = o["tags"]?.jsonObject ?: JsonObject(emptyMap())
            fun tag(k: String) = tags[k]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            val name = tag("name:$language") ?: tag("name")
            if (MosqueMerge.isExcluded(name, tag("place_of_worship"))) return@mapNotNull null
            // A place of worship without a religion tag only counts when its name says "mosque".
            val religion = tag("religion")
            if (religion != null && religion != "muslim") return@mapNotNull null
            if (religion == null && tag("building") != "mosque" && (name == null || !MosqueMerge.NAME_PATTERN.containsMatchIn(name))) {
                return@mapNotNull null
            }
            val street = listOfNotNull(tag("addr:street"), tag("addr:housenumber")).joinToString(" ").ifBlank { null }
            val place = tag("addr:district") ?: tag("addr:suburb") ?: tag("addr:city")
            val type = o["type"]?.jsonPrimitive?.contentOrNull ?: "node"
            val id = o["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            MosqueCandidate(
                osmKey = "$type/$id",
                name = name,
                latitude = mLat,
                longitude = mLon,
                address = listOfNotNull(street, place).joinToString(", ").ifBlank { null },
                taggedAsMosque = tag("amenity") == "place_of_worship" && religion == "muslim",
            )
        }
        return MosqueMerge.merge(candidates).map { c ->
            Mosque(
                id = stableId(c.osmKey),
                name = c.name,
                latitude = c.latitude,
                longitude = c.longitude,
                address = c.address,
                distanceKm = distanceKm(lat, lon, c.latitude, c.longitude),
            )
        }.sortedBy { it.distanceKm }.take(150)
    }

    /** Positive id that is unique per OSM element type (node 5 and way 5 are different places). */
    private fun stableId(osmKey: String): Long {
        val (type, id) = osmKey.split('/').let { it[0] to (it.getOrNull(1)?.toLongOrNull() ?: 0L) }
        val prefix = when (type) { "way" -> 1L; "relation" -> 2L; else -> 0L }
        return prefix * 100_000_000_000L + id
    }

    companion object {
        /** Main public Overpass instance followed by well-known public mirrors. */
        val OVERPASS_ENDPOINTS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
            "https://overpass.private.coffee/api/interpreter",
        )
    }
}

// ====================================================================== tafsir (AlQuran.cloud, classical Arabic works)
/** Classical tafsir works in the public domain, served by AlQuran.cloud (text from Tanzil/Islamic sources). */
enum class TafsirWork(val edition: String, val title: String, val author: String, val diedHijri: Int) {
    JALALAYN("ar.jalalayn", "تفسير الجلالين", "Celâleddîn el-Mahallî ve Celâleddîn es-Suyûtî", 911),
    QURTUBI("ar.qurtubi", "الجامع لأحكام القرآن", "İmam el-Kurtubî", 671),
    BAGHAWI("ar.baghawi", "معالم التنزيل", "İmam el-Begavî", 516),
}

@Singleton
class TafsirRepository @Inject constructor(
    private val client: OkHttpClient,
    private val cms: CmsDao,
) {
    suspend fun tafsir(work: TafsirWork, surah: Int, ayah: Int): Result<String> = withContext(Dispatchers.IO) {
        cms.tafsir(work.edition, surah, ayah)?.let { return@withContext Result.success(it) }
        runCatching {
            val request = Request.Builder().url("https://api.alquran.cloud/v1/ayah/$surah:$ayah/${work.edition}").build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("http_${response.code}")
                val data = Json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject["data"]?.jsonObject
                val text = data?.get("text")?.jsonPrimitive?.contentOrNull?.trim()
                if (text.isNullOrEmpty()) error("empty")
                text
            }
        }.onSuccess { cms.saveTafsir(listOf(TafsirCacheEntity(work.edition, surah, ayah, it))) }
    }
}

// ====================================================================== adhan audio files
@Singleton
class AdhanRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: OkHttpClient,
) {
    private fun dir() = File(context.filesDir, "adhan").apply { mkdirs() }

    fun fileFor(id: String): File = File(dir(), "$id.audio")

    fun isDownloaded(id: String): Boolean = fileFor(id).length() > MIN_BYTES

    suspend fun download(entry: AdhanEntry): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val target = fileFor(entry.id)
            val temp = File(dir(), "${entry.id}.part")
            val request = Request.Builder().url(entry.url)
                .header("User-Agent", "Qiblio-Android/${BuildConfig.VERSION_NAME} (adhan download)")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("http_${response.code}")
                val body = response.body ?: error("empty")
                if (body.contentLength() > MAX_BYTES) error("too_large")
                val digest = MessageDigest.getInstance("SHA-256")
                var total = 0L
                body.byteStream().use { input ->
                    temp.outputStream().use { out ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > MAX_BYTES) error("too_large")
                            digest.update(buffer, 0, read)
                            out.write(buffer, 0, read)
                        }
                    }
                }
                val head = temp.inputStream().use { it.readNBytesCompat(12) }
                if (!isAudio(head)) error("not_audio")
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                if (entry.sha256 != null && !entry.sha256.equals(hash, ignoreCase = true)) error("checksum")
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            target
        }.onFailure { File(dir(), "${entry.id}.part").delete() }
    }

    fun delete(id: String) {
        fileFor(id).delete()
    }

    private fun java.io.InputStream.readNBytesCompat(n: Int): ByteArray {
        val buffer = ByteArray(n)
        var offset = 0
        while (offset < n) {
            val r = read(buffer, offset, n - offset)
            if (r < 0) break
            offset += r
        }
        return buffer.copyOf(offset)
    }

    private companion object {
        const val MIN_BYTES = 10_000L
        const val MAX_BYTES = 15L * 1024 * 1024

        fun isAudio(h: ByteArray): Boolean = h.size >= 12 && (
            (h[0] == 'I'.code.toByte() && h[1] == 'D'.code.toByte() && h[2] == '3'.code.toByte()) ||
                (h[0] == 0xFF.toByte() && (h[1].toInt() and 0xE0) == 0xE0) ||
                (h[0] == 'O'.code.toByte() && h[1] == 'g'.code.toByte() && h[2] == 'g'.code.toByte() && h[3] == 'S'.code.toByte()) ||
                (h[4] == 'f'.code.toByte() && h[5] == 't'.code.toByte() && h[6] == 'y'.code.toByte() && h[7] == 'p'.code.toByte())
            )
    }
}
