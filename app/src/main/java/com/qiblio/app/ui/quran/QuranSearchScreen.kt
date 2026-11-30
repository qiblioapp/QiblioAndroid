package com.qiblio.app.ui.quran

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qiblio.app.R
import com.qiblio.app.ui.components.ArabicText
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.EmptyState
import com.qiblio.app.ui.components.LoadingState
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.QiblioTopBar

@Composable
fun QuranSearchScreen(
    onBack: () -> Unit,
    onOpenAyah: (Int, Int) -> Unit,
    viewModel: QuranSearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.search_ayah), onBack = onBack)
        Constrained(Modifier.padding(16.dp)) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.search_ayah_hint)) },
                shape = MaterialTheme.shapes.large,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        }
        when {
            !state.ready -> LoadingState(message = stringResource(R.string.quran_download_waiting))
            state.searching -> LoadingState()
            state.query.trim().length >= 2 && state.results.isEmpty() ->
                EmptyState(stringResource(R.string.no_results), stringResource(R.string.no_results_message), Icons.Rounded.Search)
            else -> LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.results.isNotEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.search_result_count, state.results.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                }
                items(state.results, key = { it.ayah.global }) { hit ->
                    Constrained(Modifier.padding(horizontal = 16.dp)) {
                        QiblioCard(onClick = { onOpenAyah(hit.ayah.surah, hit.ayah.number) }) {
                            Text(
                                "${state.surahNames[hit.ayah.surah] ?: stringResource(R.string.surah_number_label, hit.ayah.surah)} ${hit.ayah.surah}:${hit.ayah.number}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(6.dp))
                            ArabicText(hit.ayah.arabic, scale = 0.85f)
                            hit.ayah.translation?.let {
                                Spacer(Modifier.height(6.dp))
                                Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}
