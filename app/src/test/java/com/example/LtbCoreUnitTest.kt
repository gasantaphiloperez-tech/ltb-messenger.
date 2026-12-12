package com.example

import com.example.core.isValidGeminiApiKeyFormat
import com.example.core.normalizeGeminiApiKey
import com.example.data.model.AiMessage
import com.example.data.model.AiSearchDateFilter
import com.example.data.model.AiSearchQuery
import com.example.data.model.AiSearchRoleFilter
import com.example.data.model.AiSearchTypeFilter
import com.example.data.model.AiSession
import com.example.data.repository.AiRepository
import com.example.tools.SmartCalculatorEngine
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class LtbCoreUnitTest {
    @Test
    fun calculator_evaluatesScientificExpressions() {
        val r1 = SmartCalculatorEngine.evaluate("2*(3+4)^2").getOrThrow()
        assertEquals(98.0, r1, 1e-6)

        val r2 = SmartCalculatorEngine.evaluate("sqrt(144) + sin(30)*2").getOrThrow()
        assertEquals(13.0, r2, 1e-6)

        val r3 = SmartCalculatorEngine.evaluate("5!").getOrThrow()
        assertEquals(120.0, r3, 1e-6)
    }

    @Test
    fun aiSearch_filtersByKeywordsRoleTypeAndDate() {
        val now = Date()
        val oldDate = Date(now.time - 45L * 24L * 60L * 60L * 1000L)
        val sessions = listOf(
            AiSession(id = "s1", title = "Physique Terminale"),
            AiSession(id = "s2", title = "Histoire Afrique")
        )
        val messages = listOf(
            AiMessage(
                id = "m1",
                sessionId = "s1",
                sessionTitle = "Physique Terminale",
                role = "user",
                text = "Explique la loi d'Ohm U = R * I",
                attachmentType = "math",
                createdAt = Timestamp(now)
            ),
            AiMessage(
                id = "m2",
                sessionId = "s1",
                sessionTitle = "Physique Terminale",
                role = "model",
                text = "La loi d'Ohm relie la tension U à l'intensité I via la résistance R.",
                attachmentType = "math",
                createdAt = Timestamp(now)
            ),
            AiMessage(
                id = "m3",
                sessionId = "s2",
                sessionTitle = "Histoire Afrique",
                role = "model",
                text = "Résumé du document PDF sur l'indépendance.",
                attachmentName = "cours.pdf",
                attachmentType = "pdf",
                createdAt = Timestamp(oldDate)
            )
        )

        val byKeyword = AiRepository.searchHistory(
            allMessages = messages,
            sessions = sessions,
            query = AiSearchQuery(keywords = "résistance", roleFilter = AiSearchRoleFilter.MODEL)
        )
        assertEquals(1, byKeyword.size)
        assertEquals("m2", byKeyword.first().message.id)

        val byDocRecent = AiRepository.searchHistory(
            allMessages = messages,
            sessions = sessions,
            query = AiSearchQuery(
                keywords = "",
                typeFilter = AiSearchTypeFilter.DOCS,
                dateFilter = AiSearchDateFilter.LAST_30_DAYS
            )
        )
        assertTrue(byDocRecent.isEmpty())

        val byDocAllTime = AiRepository.searchHistory(
            allMessages = messages,
            sessions = sessions,
            query = AiSearchQuery(
                keywords = "independance",
                typeFilter = AiSearchTypeFilter.DOCS,
                dateFilter = AiSearchDateFilter.ALL
            )
        )
        assertEquals(1, byDocAllTime.size)
        assertEquals("m3", byDocAllTime.first().message.id)
    }

    @Test
    fun apiKeyFormat_acceptsAqAndAizaKeysAndTrimsQuotes() {
        assertTrue(isValidGeminiApiKeyFormat("AQ.Ab8RN6ExampleKey1234567890"))
        assertTrue(isValidGeminiApiKeyFormat("  \"AIzaSyExampleKey1234567890abcd\" "))
        assertEquals("AQ.Ab8RN6ExampleKey1234567890", normalizeGeminiApiKey(" 'AQ.Ab8RN6ExampleKey1234567890' "))
        assertFalse(isValidGeminiApiKeyFormat("AQ.short"))
        assertFalse(isValidGeminiApiKeyFormat("sk-invalid12345678901234567890"))
    }
}
