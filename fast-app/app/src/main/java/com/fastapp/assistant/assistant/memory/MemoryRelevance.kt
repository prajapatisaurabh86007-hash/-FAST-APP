package com.fastapp.assistant.assistant.memory

import java.util.Locale

data class RelevantMemory(
    val memory: AiMemory,
    val matchingTerms: Set<String>
)

fun findRelevantMemories(
    question: String,
    memories: List<AiMemory>,
    limit: Int = 3
): List<RelevantMemory> {
    if (question.isBlank() || memories.isEmpty() || limit <= 0) return emptyList()
    val queryTerms = meaningfulTerms(question)
    if (queryTerms.isEmpty()) return emptyList()

    return memories.mapNotNull { memory ->
        val matching = queryTerms.intersect(meaningfulTerms(memory.content))
        if (matching.isEmpty()) null else RelevantMemory(memory, matching)
    }
        .sortedWith(
            compareByDescending<RelevantMemory> { it.matchingTerms.size }
                .thenByDescending { it.memory.updatedAt }
        )
        .take(limit)
}

private fun meaningfulTerms(text: String): Set<String> =
    WORD_PATTERN.findAll(text.lowercase(Locale.ROOT))
        .map { it.value }
        .filter { it.length >= MIN_TERM_LENGTH && it !in COMMON_TERMS }
        .toSet()

private val WORD_PATTERN = Regex("[\\p{L}\\p{N}]+")
private const val MIN_TERM_LENGTH = 3
private val COMMON_TERMS = setOf(
    "and", "are", "for", "from", "have", "how", "that", "the", "this", "was", "what", "when", "where", "with", "you", "your"
)
