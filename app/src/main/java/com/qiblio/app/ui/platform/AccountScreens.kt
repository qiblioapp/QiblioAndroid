package com.qiblio.app.ui.platform

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.BuildConfig
import com.qiblio.app.R
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.platform.AdhanCatalog
import com.qiblio.app.data.platform.AdhanEntry
import com.qiblio.app.data.platform.AdhanMode
import com.qiblio.app.data.platform.AdhanRepository
import com.qiblio.app.data.platform.AnnouncementEntity
import com.qiblio.app.data.platform.BillingManager
import com.qiblio.app.data.platform.BillingMessage
import com.qiblio.app.data.platform.CmsDao
import com.qiblio.app.data.platform.EntitlementDto
import com.qiblio.app.data.platform.PlatformClient
import com.qiblio.app.data.platform.PlatformException
import com.qiblio.app.data.platform.PlatformPrefs
import com.qiblio.app.data.platform.PlatformRepository
import com.qiblio.app.data.platform.PlatformState
import com.qiblio.app.data.platform.PremiumGate
import com.qiblio.app.domain.prayer.Prayer
import com.qiblio.app.notifications.AdhanController
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.EmptyState
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.components.SmallCaption
import com.qiblio.app.ui.components.SwitchRow
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject
import com.qiblio.app.data.platform.Features
import com.qiblio.app.data.platform.featureOn

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun formatDate(epochSeconds: Long?): String =
    epochSeconds?.takeIf { it > 0 }?.let { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it * 1000)) } ?: "—"

// ============================================================================ account, sync and backups
data class AccountUi(
    val prefs: PlatformState? = null,
    val entitlement: EntitlementDto? = null,
    val syncLocked: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val info: Int? = null,
)

@HiltViewModel
class AccountViewModel @Inject constructor(
    private val platform: PlatformRepository,
    private val prefs: PlatformPrefs,
    gate: PremiumGate,
) : ViewModel() {
    private val status = MutableStateFlow(AccountUi())
    val configured = platform.isConfigured
    val state: StateFlow<AccountUi> = combine(prefs.state, platform.entitlement, gate.status, status) { p, e, g, s ->
        s.copy(prefs = p, entitlement = e, syncLocked = g.isLocked(PremiumGate.CLOUD_SYNC))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountUi())

    /** "Hesap ve senkronizasyon" switch of the admin panel; file backups keep working when it is off. */
    val accountEnabled: StateFlow<Boolean> = platform.config.map { it.featureOn(Features.ACCOUNT_SYNC) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    private fun run(info: Int?, block: suspend () -> Result<*>) = viewModelScope.launch {
        status.update { it.copy(busy = true, error = null, info = null) }
        val result = block()
        status.update {
            it.copy(busy = false, error = (result.exceptionOrNull() as? PlatformException)?.code ?: result.exceptionOrNull()?.let { "unknown" },
                info = if (result.isSuccess) info else null)
        }
    }

    fun login(email: String, password: String) = run(R.string.account_logged_in) { platform.login(email, password) }
    fun register(email: String, password: String) = run(R.string.account_registered) { platform.register(email, password) }
    fun logout() = run(null) { platform.logout() }
    fun delete(password: String) = run(R.string.account_deleted) { platform.deleteAccount(password) }
    fun sync() = run(R.string.account_synced) { platform.syncNow() }
    fun setStatsOptIn(enabled: Boolean) = viewModelScope.launch { prefs.setStatsOptIn(enabled) }

    fun exportTo(context: Context, uri: Uri) = run(R.string.backup_saved) {
        runCatching {
            val text = platform.encodeBackup(platform.exportBackup())
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: error("io")
        }
    }

    fun importFrom(context: Context, uri: Uri) = run(R.string.backup_restored) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: error("io")
            val data = platform.decodeBackup(text) ?: throw PlatformException("invalid_backup")
            platform.importBackup(data)
        }
    }
}

@Composable
fun AccountScreen(onBack: () -> Unit, onOpenPremium: () -> Unit, viewModel: AccountViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val accountEnabled by viewModel.accountEnabled.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var deleting by remember { mutableStateOf(false) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { viewModel.exportTo(context, it) } }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { viewModel.importFrom(context, it) } }
    val account = state.prefs?.accountEmail
    PlatformScaffold(stringResource(R.string.account_title), onBack) {
        item { InfoBanner(stringResource(R.string.account_privacy)) }
        state.error?.let { item { InfoBanner(if (it == "invalid_backup") stringResource(R.string.backup_invalid) else errorText(it), tone = BannerTone.WARNING) } }
        state.info?.let { item { InfoBanner(stringResource(it), tone = BannerTone.SUCCESS) } }
        if (!viewModel.configured) {
            item { ServerRequiredNotice() }
        } else if (account == null && !accountEnabled) {
            item { InfoBanner(stringResource(R.string.account_feature_off), tone = BannerTone.WARNING) }
        } else if (account == null) {
            item {
                WideCard {
                    SectionTitle(stringResource(R.string.account_sign_in))
                    OutlinedTextField(email, { email = it.trim().take(254) }, label = { Text(stringResource(R.string.account_email)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(password, { password = it.take(256) }, label = { Text(stringResource(R.string.account_password)) }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth())
                    SmallCaption(stringResource(R.string.account_password_rule))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        FilledTonalButton(onClick = { viewModel.login(email, password) }, enabled = !state.busy && email.contains('@') && password.isNotEmpty()) {
                            Text(stringResource(R.string.account_login))
                        }
                        OutlinedButton(onClick = { viewModel.register(email, password) }, enabled = !state.busy && email.contains('@') && password.length >= 8) {
                            Text(stringResource(R.string.account_register))
                        }
                    }
                }
            }
        } else {
            item {
                WideCard {
                    SectionTitle(stringResource(R.string.account_signed_in_as, account))
                    SmallCaption(stringResource(R.string.account_last_sync, formatDate(state.prefs?.lastSyncAt?.div(1000))))
                    if (!accountEnabled) {
                        InfoBanner(stringResource(R.string.account_feature_off), tone = BannerTone.WARNING)
                    } else if (state.syncLocked) {
                        InfoBanner(stringResource(R.string.premium_feature_locked), tone = BannerTone.WARNING, icon = Icons.Rounded.Lock,
                            actionLabel = stringResource(R.string.premium_title), onAction = onOpenPremium)
                    } else {
                        FilledTonalButton(onClick = viewModel::sync, enabled = !state.busy, modifier = Modifier.padding(top = 8.dp)) {
                            Icon(Icons.Rounded.Sync, null); Spacer(Modifier.padding(3.dp)); Text(stringResource(R.string.account_sync_now))
                        }
                        SmallCaption(stringResource(R.string.account_sync_note))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        OutlinedButton(onClick = onOpenPremium) { Text(stringResource(R.string.premium_title)) }
                        OutlinedButton(onClick = viewModel::logout, enabled = !state.busy) { Text(stringResource(R.string.account_logout)) }
                    }
                    TextButton(onClick = { deleting = true }) { Text(stringResource(R.string.account_delete), color = MaterialTheme.colorScheme.error) }
                }
            }
        }
        item {
            WideCard {
                SectionTitle(stringResource(R.string.backup_title))
                SmallCaption(stringResource(R.string.backup_note))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    FilledTonalButton(onClick = { exporter.launch("qiblio-yedek.json") }, enabled = !state.busy) { Text(stringResource(R.string.backup_export)) }
                    OutlinedButton(onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, enabled = !state.busy) {
                        Text(stringResource(R.string.backup_import))
                    }
                }
            }
        }
        if (viewModel.configured) item {
            WideCard {
                SwitchRow(stringResource(R.string.stats_opt_in), state.prefs?.statsOptIn == true, viewModel::setStatsOptIn,
                    subtitle = stringResource(R.string.stats_opt_in_note))
            }
        }
    }
    if (deleting) {
        var pw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.account_delete)) },
            text = {
                Column {
                    Text(stringResource(R.string.account_delete_warning))
                    OutlinedTextField(pw, { pw = it }, label = { Text(stringResource(R.string.account_password)) }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation())
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.delete(pw); deleting = false }, enabled = pw.isNotEmpty()) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

// ============================================================================ premium
@HiltViewModel
class PremiumViewModel @Inject constructor(
    private val billing: BillingManager,
    platform: PlatformRepository,
    prefs: PlatformPrefs,
) : ViewModel() {
    val billingState = billing.state
    val storeEnabled: StateFlow<Boolean> = billing.storeEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val entitlement: StateFlow<EntitlementDto?> = platform.entitlement.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val features: StateFlow<List<String>> = platform.config.map { it?.premium?.features.orEmpty() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val loggedIn: StateFlow<Boolean> = prefs.state.map { it.accountEmail != null }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    init {
        viewModelScope.launch { billing.loadProducts() }
    }

    fun buy(activity: Activity, product: com.qiblio.app.data.platform.StoreProduct) = viewModelScope.launch { billing.purchase(activity, product) }
    fun restore() = viewModelScope.launch { billing.restore() }
    fun clearMessage() = billing.clearMessage()
}

@Composable
private fun premiumFeatureLabel(key: String): String = when (key) {
    PremiumGate.CLOUD_SYNC -> stringResource(R.string.premium_f_sync)
    PremiumGate.ADVANCED_STATS -> stringResource(R.string.premium_f_stats)
    PremiumGate.MULTI_HATIM -> stringResource(R.string.premium_f_hatim)
    PremiumGate.WORD_MEANINGS -> stringResource(R.string.premium_f_words)
    else -> key
}

@Composable
fun PremiumScreen(onBack: () -> Unit, onOpenAccount: () -> Unit, viewModel: PremiumViewModel = hiltViewModel()) {
    val billing by viewModel.billingState.collectAsStateWithLifecycle()
    val enabled by viewModel.storeEnabled.collectAsStateWithLifecycle()
    val entitlement by viewModel.entitlement.collectAsStateWithLifecycle()
    val features by viewModel.features.collectAsStateWithLifecycle()
    val loggedIn by viewModel.loggedIn.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()
    val uri = LocalUriHandler.current
    PlatformScaffold(stringResource(R.string.premium_title), onBack) {
        item { InfoBanner(stringResource(R.string.premium_free_core), icon = Icons.Rounded.Star) }
        item {
            WideCard {
                SectionTitle(stringResource(R.string.premium_status))
                val e = entitlement
                when {
                    e != null && e.premium && e.source == "manual_grant" -> {
                        val until = e.expiresAt
                        Text(
                            if (until != null && until > 0) stringResource(R.string.premium_active_manual, formatDate(until))
                            else stringResource(R.string.premium_active_manual_open),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    e != null && e.premium -> {
                        Text(stringResource(R.string.premium_active_until, formatDate(e.expiresAt)), style = MaterialTheme.typography.titleMedium)
                        SmallCaption(stringResource(if (e.autoRenewing) R.string.premium_renews else R.string.premium_canceled))
                        if (e.isTest) SmallCaption(stringResource(R.string.premium_test_purchase))
                    }
                    else -> Text(stringResource(R.string.premium_inactive))
                }
            }
        }
        if (!enabled) {
            item { InfoBanner(stringResource(R.string.premium_unavailable), tone = BannerTone.WARNING) }
            return@PlatformScaffold
        }
        if (features.isNotEmpty()) item {
            WideCard {
                SectionTitle(stringResource(R.string.premium_includes))
                features.forEach { Text("•  " + premiumFeatureLabel(it)) }
            }
        }
        if (!loggedIn) item {
            InfoBanner(stringResource(R.string.premium_login_first), actionLabel = stringResource(R.string.account_login), onAction = onOpenAccount)
        }
        items(billing.products, key = { it.id }) { p ->
            WideCard {
                Text(p.title, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.premium_price_period, p.price, periodLabel(p.period)), style = MaterialTheme.typography.bodyLarge)
                FilledTonalButton(onClick = { activity?.let { viewModel.buy(it, p) } }, enabled = loggedIn && activity != null, modifier = Modifier.padding(top = 8.dp)) {
                    Text(stringResource(R.string.premium_subscribe))
                }
            }
        }
        if (billing.loading) item { SmallCaption(stringResource(R.string.loading)) }
        item {
            val message = when (billing.message) {
                BillingMessage.PENDING -> stringResource(R.string.premium_msg_pending)
                BillingMessage.CANCELED -> stringResource(R.string.premium_msg_canceled)
                BillingMessage.ERROR, BillingMessage.UNAVAILABLE -> stringResource(R.string.premium_msg_error)
                BillingMessage.VERIFIED -> stringResource(R.string.premium_msg_verified)
                BillingMessage.NOT_VERIFIED -> stringResource(R.string.premium_msg_not_verified)
                BillingMessage.LOGIN_REQUIRED -> stringResource(R.string.premium_login_first)
                BillingMessage.NONE -> null
            }
            message?.let { InfoBanner(it, tone = if (billing.message == BillingMessage.VERIFIED) BannerTone.SUCCESS else BannerTone.INFO, actionLabel = stringResource(R.string.action_close), onAction = viewModel::clearMessage) }
        }
        item {
            WideCard {
                OutlinedButton(onClick = viewModel::restore, enabled = loggedIn) { Text(stringResource(R.string.premium_restore)) }
                SmallCaption(stringResource(R.string.premium_terms))
                TextButton(onClick = { runCatching { uri.openUri("https://play.google.com/store/account/subscriptions?package=${BuildConfig.APPLICATION_ID}") } }) {
                    Text(stringResource(R.string.premium_manage))
                }
            }
        }
    }
}

@Composable
private fun periodLabel(iso: String): String = when (iso) {
    "P1M" -> stringResource(R.string.period_month)
    "P1Y" -> stringResource(R.string.period_year)
    "P1W" -> stringResource(R.string.period_week)
    else -> iso
}

// ============================================================================ feedback
@HiltViewModel
class FeedbackViewModel @Inject constructor(private val platform: PlatformRepository) : ViewModel() {
    val configured = platform.isConfigured
    private val _result = MutableStateFlow<Result<Unit>?>(null)
    val result: StateFlow<Result<Unit>?> = _result.asStateFlow()
    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending.asStateFlow()

    fun send(kind: String, message: String, contact: String) = viewModelScope.launch {
        _sending.value = true
        _result.value = platform.sendFeedback(kind, message, contact)
        _sending.value = false
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FeedbackScreen(onBack: () -> Unit, viewModel: FeedbackViewModel = hiltViewModel()) {
    val result by viewModel.result.collectAsStateWithLifecycle()
    val sending by viewModel.sending.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf("idea") }
    var message by rememberSaveable { mutableStateOf("") }
    var contact by rememberSaveable { mutableStateOf("") }
    // The form is cleared only after the server confirmed the message (prevents accidental double sending).
    androidx.compose.runtime.LaunchedEffect(result) { if (result?.isSuccess == true) { message = ""; contact = "" } }
    PlatformScaffold(stringResource(R.string.feedback_title), onBack) {
        if (!viewModel.configured) { item { ServerRequiredNotice() }; return@PlatformScaffold }
        result?.let { r ->
            item {
                if (r.isSuccess) InfoBanner(stringResource(R.string.feedback_sent), tone = BannerTone.SUCCESS)
                else InfoBanner(errorText((r.exceptionOrNull() as? PlatformException)?.code), tone = BannerTone.WARNING)
            }
        }
        item {
            WideCard {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Required categories: Dilek, Öneri, Şikâyet, Hata bildirimi (content errors are reported as "Hata bildirimi").
                    listOf("wish" to R.string.feedback_wish, "idea" to R.string.feedback_idea, "complaint" to R.string.feedback_complaint, "bug" to R.string.feedback_bug).forEach { (k, label) ->
                        FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(stringResource(label)) })
                    }
                }
                OutlinedTextField(message, { message = it.take(4000) }, label = { Text(stringResource(R.string.feedback_message)) }, minLines = 5, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(contact, { contact = it.take(200) }, label = { Text(stringResource(R.string.feedback_contact)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                SmallCaption(stringResource(R.string.feedback_privacy))
                FilledTonalButton(onClick = { viewModel.send(kind, message, contact) }, enabled = !sending && message.trim().length >= 3, modifier = Modifier.padding(top = 8.dp)) {
                    Text(stringResource(R.string.action_send))
                }
            }
        }
    }
}

// ============================================================================ announcements
@HiltViewModel
class AnnouncementsViewModel @Inject constructor(cms: CmsDao, private val platform: PlatformRepository, settings: SettingsRepository) : ViewModel() {
    val configured = platform.isConfigured
    val items: StateFlow<List<AnnouncementEntity>> = combine(cms.observeAnnouncements(), settings.settings) { list, s ->
        val now = System.currentTimeMillis() / 1000
        list.filter { (it.lang == "all" || it.lang == s.language.tag) && (it.endsAt == null || it.endsAt >= now) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun refresh() = viewModelScope.launch { platform.refreshAnnouncements() }
    fun markSeen(ids: List<Int>) = viewModelScope.launch { platform.markAnnouncementsSeen(ids) }
}

@Composable
fun AnnouncementsScreen(onBack: () -> Unit, viewModel: AnnouncementsViewModel = hiltViewModel()) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current
    LaunchedEffect(items) { if (items.any { !it.seen }) viewModel.markSeen(items.map { it.id }) }
    PlatformScaffold(stringResource(R.string.announcements_title), onBack, actions = {
        if (viewModel.configured) IconButton(onClick = viewModel::refresh) { Icon(Icons.Rounded.Refresh, stringResource(R.string.action_refresh), tint = LocalQiblioColors.current.onHeader) }
    }) {
        if (!viewModel.configured) item { ServerRequiredNotice() }
        if (items.isEmpty()) item { EmptyState(stringResource(R.string.announcements_empty), stringResource(R.string.announcements_empty_text), Icons.Rounded.Campaign) }
        items(items, key = { it.id }) { a ->
            WideCard {
                Text(a.title, style = MaterialTheme.typography.titleMedium)
                SmallCaption(formatDate(a.startsAt))
                Spacer(Modifier.height(6.dp))
                Text(a.body, style = MaterialTheme.typography.bodyLarge)
                a.link?.takeIf { it.startsWith("https://") }?.let { link -> TextButton(onClick = { runCatching { uri.openUri(link) } }) { Text(stringResource(R.string.announcement_open_link)) } }
            }
        }
    }
}

// ============================================================================ adhan settings
data class AdhanUi(
    val prefs: PlatformState? = null,
    val entries: List<AdhanEntry> = listOf(AdhanCatalog.builtIn),
    val downloaded: Set<String> = emptySet(),
    val downloading: String? = null,
    val error: Boolean = false,
    val tick: Int = 0,
)

@HiltViewModel
class AdhanSettingsViewModel @Inject constructor(
    private val prefs: PlatformPrefs,
    private val files: AdhanRepository,
    private val controller: AdhanController,
    platform: PlatformRepository,
    client: PlatformClient,
) : ViewModel() {
    private val local = MutableStateFlow(AdhanUi())
    val state: StateFlow<AdhanUi> = combine(prefs.state, platform.config, local) { p, config, l ->
        val entries = AdhanCatalog.merge(config?.adhans.orEmpty(), client::absolute)
        l.copy(prefs = p, entries = entries, downloaded = entries.filter { files.isDownloaded(it.id) }.map { it.id }.toSet())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdhanUi())

    fun select(entry: AdhanEntry) = viewModelScope.launch { prefs.setAdhanId(entry.id) }

    fun download(entry: AdhanEntry) = viewModelScope.launch {
        local.update { it.copy(downloading = entry.id, error = false) }
        val result = files.download(entry)
        local.update { it.copy(downloading = null, error = result.isFailure, tick = it.tick + 1) }
    }

    fun delete(entry: AdhanEntry) {
        files.delete(entry.id)
        local.update { it.copy(tick = it.tick + 1) }
    }

    fun preview(entry: AdhanEntry) = controller.preview(files.fileFor(entry.id).absolutePath, state.value.prefs?.adhan?.volume ?: 80)
    fun stop() = controller.stop()
    fun setMode(prayer: Prayer, mode: AdhanMode) = viewModelScope.launch { prefs.setAdhanMode(prayer, mode) }
    fun setVolume(v: Int) = viewModelScope.launch { prefs.setAdhanVolume(v) }
    fun setQuiet(enabled: Boolean, start: Int, end: Int) = viewModelScope.launch { prefs.setQuietHours(enabled, start, end) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdhanSettingsScreen(onBack: () -> Unit, viewModel: AdhanSettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current
    val adhan = state.prefs?.adhan
    var pickTime by remember { mutableIntStateOf(-1) } // 0 = start, 1 = end
    PlatformScaffold(stringResource(R.string.adhan_title), onBack) {
        item { InfoBanner(stringResource(R.string.adhan_intro)) }
        if (state.error) item { InfoBanner(stringResource(R.string.adhan_download_error), tone = BannerTone.WARNING) }
        items(state.entries, key = { it.id }) { e ->
            WideCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = adhan?.adhanId == e.id, onClick = { viewModel.select(e) })
                    Column(Modifier.weight(1f)) {
                        Text(e.title, style = MaterialTheme.typography.titleMedium)
                        SmallCaption(stringResource(R.string.adhan_license_line, e.reciter ?: "—", e.license))
                    }
                }
                SmallCaption(e.attribution)
                TextButton(onClick = { runCatching { uri.openUri(e.sourceUrl) } }) { Text(stringResource(R.string.adhan_source)) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (e.id in state.downloaded) {
                        FilledTonalButton(onClick = { viewModel.preview(e) }) { Text(stringResource(R.string.action_listen)) }
                        OutlinedButton(onClick = viewModel::stop) { Text(stringResource(R.string.action_stop)) }
                        TextButton(onClick = { viewModel.delete(e) }) { Text(stringResource(R.string.action_delete)) }
                    } else {
                        FilledTonalButton(onClick = { viewModel.download(e) }, enabled = state.downloading == null) {
                            Text(if (state.downloading == e.id) stringResource(R.string.loading) else stringResource(R.string.adhan_download))
                        }
                    }
                }
            }
        }
        item {
            WideCard {
                SectionTitle(stringResource(R.string.adhan_per_prayer))
                listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA).forEach { p ->
                    Text(prayerLabel(p.name), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        AdhanMode.entries.forEachIndexed { i, mode ->
                            SegmentedButton(selected = adhan?.modeFor(p) == mode, onClick = { viewModel.setMode(p, mode) }, shape = SegmentedButtonDefaults.itemShape(i, AdhanMode.entries.size)) {
                                Text(stringResource(when (mode) { AdhanMode.ADHAN -> R.string.adhan_mode_adhan; AdhanMode.NOTIFICATION -> R.string.adhan_mode_notification; AdhanMode.SILENT -> R.string.adhan_mode_silent }))
                            }
                        }
                    }
                }
                SmallCaption(stringResource(R.string.adhan_mode_note))
            }
        }
        item {
            WideCard {
                SectionTitle(stringResource(R.string.adhan_volume, adhan?.volume ?: 80))
                var volume by remember(adhan?.volume) { mutableFloatStateOf((adhan?.volume ?: 80).toFloat()) }
                Slider(value = volume, onValueChange = { volume = it }, onValueChangeFinished = { viewModel.setVolume(volume.toInt()) }, valueRange = 0f..100f)
                SmallCaption(stringResource(R.string.adhan_volume_note))
            }
        }
        item {
            WideCard {
                val a = adhan
                SwitchRow(stringResource(R.string.adhan_quiet), a?.quietEnabled == true, { if (a != null) viewModel.setQuiet(it, a.quietStartMinutes, a.quietEndMinutes) },
                    subtitle = a?.let { stringResource(R.string.adhan_quiet_range, hhmm(it.quietStartMinutes), hhmm(it.quietEndMinutes)) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickTime = 0 }) { Text(stringResource(R.string.adhan_quiet_start)) }
                    OutlinedButton(onClick = { pickTime = 1 }) { Text(stringResource(R.string.adhan_quiet_end)) }
                }
                SmallCaption(stringResource(R.string.adhan_quiet_note))
            }
        }
    }
    val a = adhan
    if (pickTime >= 0 && a != null) {
        val initial = if (pickTime == 0) a.quietStartMinutes else a.quietEndMinutes
        val picker = rememberTimePickerState(initialHour = initial / 60, initialMinute = initial % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = -1 },
            text = { TimePicker(state = picker) },
            confirmButton = {
                TextButton(onClick = {
                    val minutes = picker.hour * 60 + picker.minute
                    if (pickTime == 0) viewModel.setQuiet(a.quietEnabled, minutes, a.quietEndMinutes) else viewModel.setQuiet(a.quietEnabled, a.quietStartMinutes, minutes)
                    pickTime = -1
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { pickTime = -1 }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

private fun hhmm(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)

// ============================================================================ display & accessibility
@HiltViewModel
class DisplaySettingsViewModel @Inject constructor(private val prefs: PlatformPrefs) : ViewModel() {
    val fontScale: StateFlow<Float> = prefs.state.map { it.fontScale }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1f)
    fun setScale(scale: Float) = viewModelScope.launch { prefs.setFontScale(scale) }
}

@Composable
fun DisplaySettingsScreen(onBack: () -> Unit, viewModel: DisplaySettingsViewModel = hiltViewModel()) {
    val scale by viewModel.fontScale.collectAsStateWithLifecycle()
    var value by remember(scale) { mutableFloatStateOf(scale) }
    PlatformScaffold(stringResource(R.string.display_title), onBack) {
        item {
            WideCard {
                SectionTitle(stringResource(R.string.display_font_size, "${(value * 100).toInt()}%"))
                Slider(value = value, onValueChange = { value = it }, onValueChangeFinished = { viewModel.setScale(value) }, valueRange = 0.85f..1.4f, steps = 10)
                Text(stringResource(R.string.display_preview), style = MaterialTheme.typography.bodyLarge)
                SmallCaption(stringResource(R.string.display_note))
            }
        }
    }
}
