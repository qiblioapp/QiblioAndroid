package com.qiblio.app.ui.platform

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.R
import com.qiblio.app.data.learning.AnswerRow
import com.qiblio.app.data.learning.LearningRepository
import com.qiblio.app.data.learning.QuizAttemptEntity
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.domain.learning.QuizCategory
import com.qiblio.app.domain.learning.QuizQuestion
import com.qiblio.app.domain.learning.QuizSelector
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.components.SmallCaption
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

/** What the quiz screen is showing. */
sealed interface QuizPhase {
    data object Loading : QuizPhase
    data class Start(val poolSize: Int, val categories: Set<QuizCategory>) : QuizPhase
    data class InTest(
        val questions: List<QuizQuestion>,
        val index: Int,
        val answers: List<Int>,
        val selected: Int?,
        val startedAt: Long,
    ) : QuizPhase
    data class Result(val rows: List<AnswerRow>, val correct: Int, val total: Int) : QuizPhase
    data class Review(val attempt: QuizAttemptEntity, val rows: List<AnswerRow>) : QuizPhase
}

data class QuizScreenState(val phase: QuizPhase = QuizPhase.Loading, val lang: String = "tr", val appLanguage: String = "tr")

@HiltViewModel
class QuizViewModel @Inject constructor(
    private val repository: LearningRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(QuizScreenState())
    val state: StateFlow<QuizScreenState> = _state.asStateFlow()
    val history: StateFlow<List<QuizAttemptEntity>> =
        repository.recentAttempts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        loadStart()
    }

    fun loadStart() = viewModelScope.launch {
        _state.update { it.copy(phase = QuizPhase.Loading) }
        val appLanguage = settings.current().language.tag
        val pool = repository.quizPool(appLanguage)
        _state.value = QuizScreenState(
            phase = QuizPhase.Start(pool.size, pool.map { it.category }.toSet()),
            lang = repository.quizLanguage(appLanguage),
            appLanguage = appLanguage,
        )
    }

    fun startTest() = viewModelScope.launch {
        _state.update { it.copy(phase = QuizPhase.Loading) }
        val questions = repository.newTest(_state.value.appLanguage)
        _state.update {
            it.copy(phase = if (questions.isEmpty()) QuizPhase.Start(0, emptySet())
            else QuizPhase.InTest(questions, 0, emptyList(), null, System.currentTimeMillis()))
        }
    }

    fun answer(option: Int) = _state.update { s ->
        val p = s.phase as? QuizPhase.InTest ?: return@update s
        if (p.selected != null) s else s.copy(phase = p.copy(selected = option, answers = p.answers + option))
    }

    fun next() = viewModelScope.launch {
        val s = _state.value
        val p = s.phase as? QuizPhase.InTest ?: return@launch
        if (p.selected == null) return@launch
        if (p.index + 1 < p.questions.size) {
            _state.update { it.copy(phase = p.copy(index = p.index + 1, selected = null)) }
            return@launch
        }
        val id = repository.saveAttempt(s.lang, p.startedAt, p.questions, p.answers)
        val rows = repository.answers(id)
        _state.update { it.copy(phase = QuizPhase.Result(rows, rows.count { r -> r.isCorrect }, rows.size)) }
    }

    fun openAttempt(attempt: QuizAttemptEntity) = viewModelScope.launch {
        val rows = repository.answers(attempt.id)
        _state.update { it.copy(phase = QuizPhase.Review(attempt, rows)) }
    }
}

@Composable
fun quizCategoryLabel(category: QuizCategory?): String = when (category) {
    QuizCategory.QURAN -> stringResource(R.string.quizcat_quran)
    QuizCategory.PROPHETS -> stringResource(R.string.quizcat_prophets)
    QuizCategory.HISTORY -> stringResource(R.string.quizcat_history)
    QuizCategory.WORSHIP -> stringResource(R.string.quizcat_worship)
    QuizCategory.HADITH -> stringResource(R.string.quizcat_hadith)
    QuizCategory.SIYER -> stringResource(R.string.quizcat_siyer)
    QuizCategory.BASICS -> stringResource(R.string.quizcat_basics)
    QuizCategory.AKHLAQ -> stringResource(R.string.quizcat_ahlak)
    null -> ""
}

@Composable
fun QuizScreen(onBack: () -> Unit, viewModel: QuizViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val phase = state.phase
    val back: () -> Unit = when (phase) {
        is QuizPhase.Review, is QuizPhase.Result -> ({ viewModel.loadStart() })
        else -> onBack
    }
    PlatformScaffold(stringResource(R.string.quiz_title), back) {
        when (phase) {
            QuizPhase.Loading -> item { SmallCaption(stringResource(R.string.loading)) }
            is QuizPhase.Start -> startContent(phase, state, history, viewModel)
            is QuizPhase.InTest -> testContent(phase, viewModel)
            is QuizPhase.Result -> {
                item { ResultCard(phase.correct, phase.total) }
                answerTable(phase.rows)
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = viewModel::startTest) { Text(stringResource(R.string.quiz_new_test)) }
                        OutlinedButton(onClick = viewModel::loadStart) { Text(stringResource(R.string.quiz_history_title)) }
                    }
                }
            }
            is QuizPhase.Review -> {
                item {
                    WideCard {
                        SectionTitle(stringResource(R.string.quiz_review_title))
                        SmallCaption(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(phase.attempt.finishedAt)))
                        Spacer(Modifier.height(6.dp))
                        ResultLines(phase.attempt.correct, phase.attempt.total)
                    }
                }
                answerTable(phase.rows)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.startContent(
    phase: QuizPhase.Start,
    state: QuizScreenState,
    history: List<QuizAttemptEntity>,
    viewModel: QuizViewModel,
) {
    item {
        WideCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Quiz, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.quiz_intro, QuizSelector.QUESTIONS_PER_TEST), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            SmallCaption(stringResource(R.string.quiz_pool_size, phase.poolSize))
            if (phase.categories.isNotEmpty()) {
                SmallCaption(QuizCategory.entries.filter { it in phase.categories }.map { quizCategoryLabel(it) }.joinToString(" · "))
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = viewModel::startTest, enabled = phase.poolSize >= QuizSelector.QUESTIONS_PER_TEST) {
                Text(stringResource(R.string.quiz_start))
            }
        }
    }
    if (state.appLanguage != "tr") item { InfoBanner(stringResource(R.string.quiz_language_note)) }
    if (phase.poolSize == 0) item { InfoBanner(stringResource(R.string.quiz_empty_title), tone = BannerTone.WARNING) }
    item {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Icon(Icons.Rounded.History, null, tint = LocalQiblioColors.current.gold)
            Spacer(Modifier.width(8.dp))
            SectionTitle(stringResource(R.string.quiz_history_title))
        }
    }
    if (history.isEmpty()) item { SmallCaption(stringResource(R.string.quiz_history_empty)) }
    items(history, key = { it.id }) { attempt ->
        WideCard(onClick = { viewModel.openAttempt(attempt) }) {
            Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(attempt.finishedAt)), style = MaterialTheme.typography.titleSmall)
            SmallCaption(
                stringResource(
                    R.string.quiz_history_row, attempt.total, attempt.correct, attempt.wrong,
                    QuizSelector.percent(attempt.correct, attempt.total), attempt.score,
                ),
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.testContent(phase: QuizPhase.InTest, viewModel: QuizViewModel) {
    val q = phase.questions[phase.index]
    item {
        Column {
            Text(stringResource(R.string.quiz_progress, phase.index + 1, phase.questions.size), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(progress = { (phase.index + 1f) / phase.questions.size }, modifier = Modifier.fillMaxWidth())
        }
    }
    item {
        WideCard {
            SmallCaption(quizCategoryLabel(q.category), color = LocalQiblioColors.current.gold)
            Text(q.prompt, style = MaterialTheme.typography.titleMedium)
        }
    }
    items(q.options.indices.toList(), key = { "${q.id}_$it" }) { i ->
        val selected = phase.selected
        val brand = LocalQiblioColors.current
        val border = when {
            selected == null -> null
            i == q.correctIndex -> BorderStroke(2.dp, brand.success)
            i == selected -> BorderStroke(2.dp, MaterialTheme.colorScheme.error)
            else -> null
        }
        OutlinedButton(
            onClick = { viewModel.answer(i) },
            enabled = selected == null,
            border = border ?: BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(q.options[i], modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                if (selected != null && i == q.correctIndex) Icon(Icons.Rounded.CheckCircle, stringResource(R.string.quiz_correct), tint = brand.success)
                if (selected != null && i == selected && i != q.correctIndex) Icon(Icons.Rounded.Cancel, stringResource(R.string.quiz_wrong), tint = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (phase.selected != null) {
        item {
            val right = phase.selected == q.correctIndex
            WideCard {
                Text(
                    stringResource(if (right) R.string.quiz_correct else R.string.quiz_wrong),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (right) LocalQiblioColors.current.success else MaterialTheme.colorScheme.error,
                )
                if (q.explanation.isNotBlank()) Text(q.explanation, style = MaterialTheme.typography.bodyMedium)
                SmallCaption(stringResource(R.string.quiz_source, q.source))
                Spacer(Modifier.height(8.dp))
                Button(onClick = viewModel::next) {
                    Text(stringResource(if (phase.index + 1 < phase.questions.size) R.string.quiz_next else R.string.quiz_see_result))
                }
            }
        }
    }
}

@Composable
private fun ResultCard(correct: Int, total: Int) {
    WideCard {
        SectionTitle(stringResource(R.string.quiz_result_title))
        ResultLines(correct, total)
    }
}

@Composable
private fun ResultLines(correct: Int, total: Int) {
    Text(stringResource(R.string.quiz_result_summary, total, correct, total - correct), style = MaterialTheme.typography.bodyLarge)
    Text(
        stringResource(R.string.quiz_percent_score, QuizSelector.percent(correct, total), QuizSelector.score(correct, total)),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = LocalQiblioColors.current.gold,
    )
}

private fun androidx.compose.foundation.lazy.LazyListScope.answerTable(rows: List<AnswerRow>) {
    items(rows, key = { "row_${it.position}" }) { row ->
        WideCard {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    if (row.isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                    contentDescription = stringResource(if (row.isCorrect) R.string.quiz_correct else R.string.quiz_wrong),
                    tint = if (row.isCorrect) LocalQiblioColors.current.success else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.quiz_question_no, row.position + 1) + " · " + quizCategoryLabel(row.category), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(row.prompt, style = MaterialTheme.typography.bodyMedium)
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    val chosen = row.options.getOrNull(row.chosenIndex) ?: stringResource(R.string.quiz_no_answer)
                    Text(stringResource(R.string.quiz_your_answer, chosen), style = MaterialTheme.typography.bodySmall, color = if (row.isCorrect) LocalQiblioColors.current.success else MaterialTheme.colorScheme.error)
                    if (!row.isCorrect) Text(stringResource(R.string.quiz_correct_answer, row.options.getOrNull(row.correctIndex).orEmpty()), style = MaterialTheme.typography.bodySmall, color = Color.Unspecified)
                    SmallCaption(stringResource(R.string.quiz_source, row.source))
                }
            }
        }
    }
}
