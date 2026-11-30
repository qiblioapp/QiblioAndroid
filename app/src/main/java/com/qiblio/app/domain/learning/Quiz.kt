package com.qiblio.app.domain.learning

import kotlin.random.Random

/** The eight quiz sections required for the Education Center (stable keys, labels are localised). */
enum class QuizCategory(val key: String) {
    QURAN("quran"),
    PROPHETS("prophets"),
    HISTORY("history"),
    WORSHIP("worship"),
    HADITH("hadith"),
    SIYER("siyer"),
    BASICS("basics"),
    AKHLAQ("ahlak");

    companion object {
        fun fromKey(key: String?): QuizCategory? = entries.firstOrNull { it.key == key }

        /** Older panel questions used the article sections; map them onto the quiz sections. */
        fun fromAnyKey(key: String?): QuizCategory? = fromKey(key) ?: when (key) {
            "ilmihal", "guides" -> WORSHIP
            "sahabe" -> HISTORY
            "concepts", "faq", "kids" -> BASICS
            else -> null
        }
    }
}

/** Where a question comes from: bundled with the app, generated from verified metadata, or the panel. */
enum class QuizOrigin { BUNDLED, GENERATED, PANEL }

/**
 * One multiple-choice question. Every question has exactly four options and one correct answer;
 * [source] names the reference the answer can be checked against.
 */
data class QuizQuestion(
    val id: String,
    val category: QuizCategory,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val source: String,
    val lang: String,
    val origin: QuizOrigin,
) {
    val isValid: Boolean
        get() = options.size == OPTION_COUNT && correctIndex in options.indices &&
            options.map { it.trim().lowercase() }.distinct().size == OPTION_COUNT &&
            prompt.isNotBlank() && source.isNotBlank()

    companion object {
        const val OPTION_COUNT = 4
    }
}

/** Builds a test: balanced across sections, unseen questions first, options shuffled. */
object QuizSelector {
    const val QUESTIONS_PER_TEST = 20

    /**
     * @param recentlyAsked question ids from the most recent attempts, newest first; questions in it
     * are only used when the unseen pool of a section runs out (oldest first).
     */
    fun buildTest(
        pool: List<QuizQuestion>,
        recentlyAsked: List<String>,
        random: Random,
        size: Int = QUESTIONS_PER_TEST,
        categories: Set<QuizCategory> = QuizCategory.entries.toSet(),
    ): List<QuizQuestion> {
        val valid = pool.filter { it.isValid && it.category in categories }.distinctBy { it.id }
        if (valid.isEmpty()) return emptyList()
        val recentRank = recentlyAsked.withIndex().associate { (i, id) -> id to i }
        val byCategory = valid.groupBy { it.category }.mapValues { (_, list) ->
            val unseen = list.filter { it.id !in recentRank }.shuffled(random)
            // Seen questions: the ones asked longest ago come first.
            val seen = list.filter { it.id in recentRank }.sortedByDescending { recentRank[it.id] }
            ArrayDeque(unseen + seen)
        }
        val result = mutableListOf<QuizQuestion>()
        val prompts = mutableSetOf<String>()
        // Round-robin over sections in random order keeps every test balanced.
        val order = byCategory.keys.shuffled(random)
        while (result.size < size && byCategory.values.any { it.isNotEmpty() }) {
            for (category in order) {
                if (result.size >= size) break
                val queue = byCategory[category] ?: continue
                // Never ask the same wording twice in one test.
                while (queue.isNotEmpty()) {
                    val q = queue.removeFirst()
                    if (prompts.add(q.prompt.trim().lowercase())) {
                        result += q
                        break
                    }
                }
            }
        }
        return result.shuffled(random).map { shuffleOptions(it, random) }
    }

    fun shuffleOptions(q: QuizQuestion, random: Random): QuizQuestion {
        val indices = q.options.indices.shuffled(random)
        return q.copy(options = indices.map { q.options[it] }, correctIndex = indices.indexOf(q.correctIndex))
    }

    /** 5 points per correct answer in a 20-question test (100 max); scaled for other sizes. */
    fun score(correct: Int, total: Int): Int = if (total <= 0) 0 else (correct * 100 + total / 2) / total

    fun percent(correct: Int, total: Int): Int = if (total <= 0) 0 else (correct * 100 + total / 2) / total
}
