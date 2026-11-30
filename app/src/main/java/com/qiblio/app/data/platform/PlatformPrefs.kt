package com.qiblio.app.data.platform

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.qiblio.app.domain.prayer.Prayer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

private val Context.platformStore: DataStore<Preferences> by preferencesDataStore(name = "qiblio_platform")
/** Device-bound secrets (account token). Excluded from cloud backup; the Keystore key cannot leave the device. */
private val Context.secureStore: DataStore<Preferences> by preferencesDataStore(name = "qiblio_secure")

enum class AdhanMode { ADHAN, NOTIFICATION, SILENT }

data class AdhanPrefs(
    val modes: Map<Prayer, AdhanMode>,
    val adhanId: String,
    val volume: Int,
    val quietEnabled: Boolean,
    val quietStartMinutes: Int,
    val quietEndMinutes: Int,
) {
    fun modeFor(prayer: Prayer): AdhanMode = modes[prayer] ?: AdhanMode.NOTIFICATION

    /** True when [minuteOfDay] falls into the quiet hours (supports ranges that cross midnight). */
    fun isQuiet(minuteOfDay: Int): Boolean {
        if (!quietEnabled || quietStartMinutes == quietEndMinutes) return false
        return if (quietStartMinutes < quietEndMinutes) minuteOfDay in quietStartMinutes until quietEndMinutes
        else minuteOfDay >= quietStartMinutes || minuteOfDay < quietEndMinutes
    }
}

data class PlatformState(
    val adhan: AdhanPrefs,
    val fontScale: Float,
    val tesbihSound: Boolean,
    val statsOptIn: Boolean,
    val accountEmail: String?,
    val syncVersion: Int,
    val lastSyncAt: Long,
    val configJson: String?,
    val configFetchedAt: Long,
    val contentSince: Long,
    val contentFetchedAt: Long,
    val entitlementJson: String?,
    val lastStatsDay: String?,
)

@Singleton
class PlatformPrefs @Inject constructor(@ApplicationContext private val context: Context) {
    private val store = context.platformStore

    private object K {
        val ADHAN_MODES = stringPreferencesKey("adhan_modes")
        val ADHAN_ID = stringPreferencesKey("adhan_id")
        val ADHAN_VOLUME = intPreferencesKey("adhan_volume")
        val QUIET = booleanPreferencesKey("quiet_enabled")
        val QUIET_START = intPreferencesKey("quiet_start")
        val QUIET_END = intPreferencesKey("quiet_end")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val TESBIH_SOUND = booleanPreferencesKey("tesbih_sound")
        val STATS_OPT_IN = booleanPreferencesKey("stats_opt_in")
        val ACCOUNT_EMAIL = stringPreferencesKey("account_email")
        val SYNC_VERSION = intPreferencesKey("sync_version")
        val LAST_SYNC = longPreferencesKey("last_sync")
        val CONFIG = stringPreferencesKey("config_json")
        val CONFIG_AT = longPreferencesKey("config_at")
        val CONTENT_SINCE = longPreferencesKey("content_since")
        val CONTENT_AT = longPreferencesKey("content_at")
        val ENTITLEMENT = stringPreferencesKey("entitlement_json")
        val LAST_STATS_DAY = stringPreferencesKey("last_stats_day")
    }

    val state: Flow<PlatformState> = store.data.map { p ->
        PlatformState(
            adhan = AdhanPrefs(
                modes = parseModes(p[K.ADHAN_MODES]),
                adhanId = p[K.ADHAN_ID] ?: AdhanCatalog.BUILT_IN_ID,
                volume = p[K.ADHAN_VOLUME] ?: 80,
                quietEnabled = p[K.QUIET] ?: false,
                quietStartMinutes = p[K.QUIET_START] ?: (23 * 60),
                quietEndMinutes = p[K.QUIET_END] ?: (5 * 60),
            ),
            fontScale = p[K.FONT_SCALE] ?: 1f,
            tesbihSound = p[K.TESBIH_SOUND] ?: false,
            statsOptIn = p[K.STATS_OPT_IN] ?: false,
            accountEmail = p[K.ACCOUNT_EMAIL],
            syncVersion = p[K.SYNC_VERSION] ?: 0,
            lastSyncAt = p[K.LAST_SYNC] ?: 0L,
            configJson = p[K.CONFIG],
            configFetchedAt = p[K.CONFIG_AT] ?: 0L,
            contentSince = p[K.CONTENT_SINCE] ?: 0L,
            contentFetchedAt = p[K.CONTENT_AT] ?: 0L,
            entitlementJson = p[K.ENTITLEMENT],
            lastStatsDay = p[K.LAST_STATS_DAY],
        )
    }

    suspend fun current(): PlatformState = state.first()

    private fun parseModes(raw: String?): Map<Prayer, AdhanMode> {
        val result = Prayer.entries.filter { it != Prayer.SUNRISE }.associateWith { AdhanMode.NOTIFICATION }.toMutableMap()
        raw?.split(',')?.forEach { pair ->
            val (k, v) = pair.split('=').takeIf { it.size == 2 } ?: return@forEach
            val prayer = Prayer.entries.firstOrNull { it.name == k } ?: return@forEach
            val mode = AdhanMode.entries.firstOrNull { it.name == v } ?: return@forEach
            result[prayer] = mode
        }
        return result
    }

    suspend fun setAdhanMode(prayer: Prayer, mode: AdhanMode) = store.edit { p ->
        val modes = parseModes(p[K.ADHAN_MODES]).toMutableMap().apply { put(prayer, mode) }
        p[K.ADHAN_MODES] = modes.entries.joinToString(",") { "${it.key.name}=${it.value.name}" }
    }

    suspend fun setAdhanId(id: String) = store.edit { it[K.ADHAN_ID] = id }
    suspend fun setAdhanVolume(volume: Int) = store.edit { it[K.ADHAN_VOLUME] = volume.coerceIn(0, 100) }
    suspend fun setQuietHours(enabled: Boolean, start: Int, end: Int) = store.edit {
        it[K.QUIET] = enabled
        it[K.QUIET_START] = start.coerceIn(0, 1439)
        it[K.QUIET_END] = end.coerceIn(0, 1439)
    }
    suspend fun setFontScale(scale: Float) = store.edit { it[K.FONT_SCALE] = scale.coerceIn(0.85f, 1.4f) }
    suspend fun setTesbihSound(enabled: Boolean) = store.edit { it[K.TESBIH_SOUND] = enabled }
    suspend fun setStatsOptIn(enabled: Boolean) = store.edit { it[K.STATS_OPT_IN] = enabled }
    suspend fun setLastStatsDay(day: String) = store.edit { it[K.LAST_STATS_DAY] = day }
    suspend fun setAccount(email: String?) = store.edit {
        if (email == null) {
            it.remove(K.ACCOUNT_EMAIL); it.remove(K.ENTITLEMENT); it[K.SYNC_VERSION] = 0; it[K.LAST_SYNC] = 0L
        } else it[K.ACCOUNT_EMAIL] = email
    }
    suspend fun setSynced(version: Int, at: Long) = store.edit { it[K.SYNC_VERSION] = version; it[K.LAST_SYNC] = at }
    suspend fun saveConfig(json: String, at: Long) = store.edit { it[K.CONFIG] = json; it[K.CONFIG_AT] = at }
    suspend fun saveContentSince(since: Long, at: Long) = store.edit { it[K.CONTENT_SINCE] = since; it[K.CONTENT_AT] = at }
    suspend fun saveEntitlement(json: String?) = store.edit { if (json == null) it.remove(K.ENTITLEMENT) else it[K.ENTITLEMENT] = json }
}

/** Account token encrypted with an AES-GCM key held in the Android Keystore. */
@Singleton
class SecureTokenStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val key = stringPreferencesKey("token")

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    suspend fun save(token: String?) {
        context.secureStore.edit { prefs ->
            if (token == null) {
                prefs.remove(key)
            } else {
                val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, secretKey()) }
                val sealed = cipher.iv + cipher.doFinal(token.toByteArray(Charsets.UTF_8))
                prefs[key] = Base64.encodeToString(sealed, Base64.NO_WRAP)
            }
        }
    }

    suspend fun load(): String? {
        val stored = context.secureStore.data.first()[key] ?: return null
        return runCatching {
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8)
        }.getOrNull()
    }

    private companion object {
        const val ALIAS = "qiblio_account_token"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
