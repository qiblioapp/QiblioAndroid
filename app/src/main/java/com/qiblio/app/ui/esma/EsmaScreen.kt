package com.qiblio.app.ui.esma

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.R
import com.qiblio.app.data.catalog.EsmaCatalog
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.ui.components.ArabicText
import com.qiblio.app.ui.components.AyahNumberBadge
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.QiblioTopBar
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class EsmaViewModel @Inject constructor(settingsRepository: SettingsRepository) : ViewModel() {
    val language: StateFlow<AppLanguage> = settingsRepository.settings.map { it.language }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLanguage.DEFAULT)
}

@Composable
fun EsmaScreen(onBack: () -> Unit, viewModel: EsmaViewModel = hiltViewModel()) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val hasOwnMeaning = language == AppLanguage.TURKISH || language == AppLanguage.ENGLISH || language == AppLanguage.ARABIC

    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.esma_title), subtitle = stringResource(R.string.esma_subtitle), onBack = onBack)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    InfoBanner(stringResource(R.string.esma_source_note))
                    if (!hasOwnMeaning) {
                        Spacer(Modifier.height(8.dp))
                        InfoBanner(stringResource(R.string.esma_meaning_language_notice), tone = BannerTone.WARNING)
                    }
                }
            }
            items(EsmaCatalog.names, key = { it.number }) { name ->
                QiblioCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AyahNumberBadge(name.number, size = 34.dp)
                    }
                    Spacer(Modifier.height(6.dp))
                    ArabicText(name.arabic, scale = 1.1f, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary)
                    Text(
                        if (language == AppLanguage.TURKISH) name.transliterationTr else name.transliterationEn,
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (language != AppLanguage.ARABIC) {
                        Text(
                            if (language == AppLanguage.TURKISH) name.meaningTr else name.meaningEn,
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Normal),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
