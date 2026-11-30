package com.qiblio.app.ui.platform

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.R
import androidx.compose.foundation.layout.fillMaxWidth
import com.qiblio.app.domain.learning.CurriculumOutline
import com.qiblio.app.data.learning.LearningRepository
import com.qiblio.app.data.learning.Lesson
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.domain.quran.QuranMeta
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.components.SmallCaption
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Offline curriculum overview: number of bundled lessons per section. */
@HiltViewModel
class LessonListViewModel @Inject constructor(savedState: SavedStateHandle, repository: LearningRepository) : ViewModel() {
    val category: String = savedState.get<String>("category").orEmpty()
    val lessons: StateFlow<List<Lesson>> = repository.lessons()
        .map { list -> list.filter { it.category == category } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@Composable
fun LessonListScreen(onBack: () -> Unit, onOpenLesson: (String) -> Unit, viewModel: LessonListViewModel = hiltViewModel()) {
    val lessons by viewModel.lessons.collectAsStateWithLifecycle()
    PlatformScaffold(categoryLabel(viewModel.category), onBack, subtitle = stringResource(R.string.edu_offline_title)) {
        items(lessons, key = { it.id }) { lesson ->
            WideCard(onClick = { onOpenLesson(lesson.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(lesson.title, style = MaterialTheme.typography.titleMedium)
                        if (lesson.summary.isNotBlank()) SmallCaption(lesson.summary)
                    }
                }
            }
        }
    }
}

data class LessonUi(val lesson: Lesson? = null, val appLanguage: String = "tr", val loaded: Boolean = false)

@HiltViewModel
class LessonViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repository: LearningRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val id: String = savedState.get<String>("id").orEmpty()
    private val _state = MutableStateFlow(LessonUi())
    val state: StateFlow<LessonUi> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.value = LessonUi(repository.lesson(id), settings.current().language.tag, loaded = true)
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun LessonScreen(onBack: () -> Unit, onOpenAyah: (Int, Int) -> Unit, viewModel: LessonViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lesson = state.lesson
    PlatformScaffold(lesson?.title ?: stringResource(R.string.edu_title), onBack, subtitle = lesson?.let { categoryLabel(it.category) }) {
        if (lesson == null) {
            if (state.loaded) item { InfoBanner(stringResource(R.string.edu_none_yet)) }
            return@PlatformScaffold
        }
        if (lesson.lang != state.appLanguage) item { LanguageNotice(lesson.lang, machineTranslation = false) }
        // §8: symbolic cover (geometric, no figures) on prophet pages
        CurriculumOutline.prophets.firstOrNull { it.lessonId == lesson.id }?.let { prophet ->
            item {
                com.qiblio.app.ui.components.Constrained {
                    ProphetCover(prophet, Modifier.fillMaxWidth().height(160.dp))
                }
            }
        }
        item {
            WideCard {
                if (lesson.summary.isNotBlank()) {
                    Text(lesson.summary, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                }
                MarkupText(lesson.body)
            }
        }
        pendingHeadings(lesson)?.let { missing -> if (missing.isNotEmpty()) item { PendingHeadingsCard(missing) } }
        if (lesson.madhhabNote.isNotBlank()) item {
            WideCard {
                // ilmihal lessons carry madhhab notes; history and prophet pages carry certainty notes (§8, §9, §11)
                SectionTitle(stringResource(if (lesson.category.startsWith("ilmihal")) R.string.edu_madhhab_note else R.string.edu_certainty_note))
                Text(lesson.madhhabNote, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (lesson.quranRefs.isNotEmpty()) item {
            WideCard {
                SectionTitle(stringResource(R.string.edu_related_ayahs))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                    lesson.quranRefs.forEach { (s, a) ->
                        AssistChip(onClick = { onOpenAyah(s, a) }, label = { Text("${QuranMeta.turkishNames.getOrElse(s - 1) { "" }} $s:$a") })
                    }
                }
            }
        }
        item {
            WideCard {
                SectionTitle(stringResource(R.string.sources_title))
                lesson.sources.forEach { src ->
                    Text("• " + src.title + if (src.note.isNotBlank()) " (${src.note})" else "", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(6.dp))
                SmallCaption(stringResource(R.string.edu_offline_review_note))
            }
        }
    }
}
