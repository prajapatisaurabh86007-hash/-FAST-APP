package com.fastapp.assistant.assistant.memory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryRelevanceTest {
    @Test
    fun retrievesRelevantUserApprovedMemoryWithoutReorderingSourceData() {
        val memory = AiMemory("m1", "I prefer simple battery explanations", "user", 10L)

        val result = findRelevantMemories(
            "Explain my battery status simply",
            listOf(memory)
        )

        assertEquals(1, result.size)
        assertEquals(memory, result.single().memory)
        assertTrue("battery" in result.single().matchingTerms)
    }

    @Test
    fun doesNotReturnUnrelatedMemoriesOrBlankQueries() {
        val memories = listOf(AiMemory("m1", "Use concise cooking recipes", "user", 10L))

        assertTrue(findRelevantMemories("Why is storage full?", memories).isEmpty())
        assertTrue(findRelevantMemories("   ", memories).isEmpty())
    }

    @Test
    fun limitsAndRanksMatchesBySharedTermsThenRecency() {
        val older = AiMemory("older", "I prefer short battery answers", "user", 1L)
        val newer = AiMemory("newer", "I prefer short battery explanations", "user", 2L)

        val result = findRelevantMemories(
            "Give a short battery explanation",
            listOf(older, newer),
            limit = 1
        )

        assertEquals("newer", result.single().memory.id)
    }
}
