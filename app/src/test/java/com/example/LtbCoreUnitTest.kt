package com.example

import com.example.core.AppLanguage
import com.example.core.isValidGeminiApiKeyFormat
import com.example.core.normalizeGeminiApiKey
import com.example.data.model.AiMessage
import com.example.data.model.AiSearchDateFilter
import com.example.data.model.AiSearchQuery
import com.example.data.model.AiSearchRoleFilter
import com.example.data.model.AiSearchTypeFilter
import com.example.data.model.AiSession
import com.example.data.model.AiStudyMode
import com.example.data.model.EuropeanSeason
import com.example.data.model.SeasonalEffectMode
import com.example.data.repository.AiRepository
import com.example.data.repository.CachedDirectRoute
import com.example.data.repository.ChatTurn
import com.example.data.repository.DirectEndpoint
import com.example.data.repository.DirectGeminiClient
import com.example.tools.SmartCalculatorEngine
import com.example.tools.extractNextSpeakableSentence
import com.example.tools.stripMarkdownForSpeech
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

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

    @Test
    fun aiStudyMode_fromKeyMapsKnownAndDefaultsToCoach() {
        assertEquals(AiStudyMode.FAST, AiStudyMode.fromKey("fast"))
        assertEquals(AiStudyMode.COACH, AiStudyMode.fromKey("coach"))
        assertEquals(AiStudyMode.DETAILED, AiStudyMode.fromKey("detailed"))
        assertEquals(AiStudyMode.COACH, AiStudyMode.fromKey("unknown"))
        assertEquals(AiStudyMode.COACH, AiStudyMode.fromKey(null))
    }

    @Test
    fun cachedDirectRoute_roundTripsValidAndRejectsInvalid() {
        val route = CachedDirectRoute("abcdef0123456789", DirectEndpoint.INTERACTIONS, "gemini-3.5-flash", true)
        assertEquals(route, CachedDirectRoute.parse(route.serialize()))

        assertNull(CachedDirectRoute.parse(null))
        assertNull(CachedDirectRoute.parse(""))
        assertNull(CachedDirectRoute.parse("short|INTERACTIONS|gemini-3.5-flash|true"))
        assertNull(CachedDirectRoute.parse("abcdef0123456789|UNKNOWN|gemini-3.5-flash|true"))
        assertNull(CachedDirectRoute.parse("abcdef0123456789|INTERACTIONS|../bad-model|true"))
        assertNull(CachedDirectRoute.parse("abcdef0123456789|INTERACTIONS|gpt-4|true"))
        assertNull(CachedDirectRoute.parse("abcdef0123456789|INTERACTIONS|gemini-3.5-flash"))
    }

    @Test
    fun directGeminiClient_fingerprintIsDeterministicAndHidesRawKey() {
        val key = "AQ.SecretExampleKey9876543210"
        val fp1 = DirectGeminiClient.fingerprintKey(key)
        val fp2 = DirectGeminiClient.fingerprintKey(key)
        assertEquals(fp1, fp2)
        assertEquals(16, fp1.length)
        assertTrue(fp1.all { it in '0'..'9' || it in 'a'..'f' })
        assertFalse(fp1.contains("Secret", ignoreCase = true))
        assertFalse(fp1.contains("AQ."))
    }

    @Test
    fun directGeminiClient_extractsSseDataAndNormalizesTurns() {
        assertEquals("hello", DirectGeminiClient.extractSseDataPayload("data: hello"))
        assertEquals("{\"ok\":true}", DirectGeminiClient.extractSseDataPayload("data:{\"ok\":true}"))
        assertNull(DirectGeminiClient.extractSseDataPayload("data:   "))
        assertNull(DirectGeminiClient.extractSseDataPayload(""))
        assertNull(DirectGeminiClient.extractSseDataPayload(": keep-alive"))
        assertNull(DirectGeminiClient.extractSseDataPayload("event: step.delta"))

        val normalized = DirectGeminiClient.normalizeAlternatingTurns(
            listOf(
                ChatTurn("model", "orphan welcome"),
                ChatTurn("user", "  First part "),
                ChatTurn("user", "Second part"),
                ChatTurn("model", "Answer"),
                ChatTurn("user", "   "),
                ChatTurn("model", "Follow-up")
            )
        )
        assertEquals(2, normalized.size)
        assertEquals(ChatTurn("user", "First part\n\nSecond part"), normalized[0])
        assertEquals(ChatTurn("model", "Answer\n\nFollow-up"), normalized[1])
    }

    @Test
    fun tutorSystemInstruction_includesModeLanguageLevelAndTransparencyBoundaries() {
        val prompt = DirectGeminiClient.buildTutorSystemInstruction(
            language = AppLanguage.FR,
            studyMode = AiStudyMode.COACH,
            learnerLevel = "Terminale\nS\r"
        )
        assertTrue(prompt.contains("French"))
        assertTrue(prompt.contains("Terminale S"))
        assertFalse(prompt.contains("Terminale\nS"))
        assertTrue(prompt.contains("Guided Study Coach"))
        assertTrue(prompt.contains("AI software tool"))
        assertTrue(prompt.contains("Never claim or pretend to have consciousness"))
        assertTrue(prompt.contains("parent"))

        val fastPrompt = DirectGeminiClient.buildTutorSystemInstruction(AppLanguage.EN, AiStudyMode.FAST)
        assertTrue(fastPrompt.contains("Fast & Direct"))
        assertTrue(fastPrompt.contains("English"))

        val detailedPrompt = DirectGeminiClient.buildTutorSystemInstruction(AppLanguage.EN, AiStudyMode.DETAILED)
        assertTrue(detailedPrompt.contains("In-Depth Lesson"))
    }

    @Test
    fun europeanSeason_mapsAllMonthsAndResolvesModes() {
        assertEquals(EuropeanSeason.WINTER, EuropeanSeason.forMonth(Calendar.DECEMBER))
        assertEquals(EuropeanSeason.WINTER, EuropeanSeason.forMonth(Calendar.JANUARY))
        assertEquals(EuropeanSeason.WINTER, EuropeanSeason.forMonth(Calendar.FEBRUARY))
        assertEquals(EuropeanSeason.SPRING, EuropeanSeason.forMonth(Calendar.MARCH))
        assertEquals(EuropeanSeason.SPRING, EuropeanSeason.forMonth(Calendar.APRIL))
        assertEquals(EuropeanSeason.SPRING, EuropeanSeason.forMonth(Calendar.MAY))
        assertEquals(EuropeanSeason.SUMMER, EuropeanSeason.forMonth(Calendar.JUNE))
        assertEquals(EuropeanSeason.SUMMER, EuropeanSeason.forMonth(Calendar.JULY))
        assertEquals(EuropeanSeason.SUMMER, EuropeanSeason.forMonth(Calendar.AUGUST))
        assertEquals(EuropeanSeason.AUTUMN, EuropeanSeason.forMonth(Calendar.SEPTEMBER))
        assertEquals(EuropeanSeason.AUTUMN, EuropeanSeason.forMonth(Calendar.OCTOBER))
        assertEquals(EuropeanSeason.AUTUMN, EuropeanSeason.forMonth(Calendar.NOVEMBER))

        val dec17Paris = Calendar.getInstance(TimeZone.getTimeZone("Europe/Paris")).apply {
            set(2026, Calendar.DECEMBER, 17, 12, 0, 0)
        }.timeInMillis
        assertEquals(EuropeanSeason.WINTER, SeasonalEffectMode.AUTO.resolve(dec17Paris))
        assertEquals(EuropeanSeason.SPRING, SeasonalEffectMode.SPRING.resolve(dec17Paris))
        assertEquals(EuropeanSeason.SUMMER, SeasonalEffectMode.SUMMER.resolve(dec17Paris))
        assertEquals(EuropeanSeason.AUTUMN, SeasonalEffectMode.AUTUMN.resolve(dec17Paris))
        assertNull(SeasonalEffectMode.OFF.resolve(dec17Paris))

        assertEquals(SeasonalEffectMode.AUTO, SeasonalEffectMode.fromKey(null))
        assertEquals(SeasonalEffectMode.AUTO, SeasonalEffectMode.fromKey("invalid"))
        assertEquals(SeasonalEffectMode.WINTER, SeasonalEffectMode.fromKey("winter"))
        assertEquals(SeasonalEffectMode.OFF, SeasonalEffectMode.fromKey("off"))
    }

    @Test
    fun voiceSpeechHelpers_stripMarkdownAndExtractStreamingSentences() {
        val cleaned = stripMarkdownForSpeech(
            "### Bonjour !\n- Voici **la loi** de [Newton](https://example.com) et `F = m * a`.\n1. Garde _ton calme_."
        )
        assertEquals("Bonjour! Voici la loi de Newton et F = m * a. Garde ton calme.", cleaned)
        assertEquals("", stripMarkdownForSpeech("   ```\n   ```  "))

        // Preserves decimal numbers and waits for trailing whitespace after punctuation
        assertNull(extractNextSpeakableSentence("Pi vaut 3.14 environ", 0))
        val first = extractNextSpeakableSentence("Pi vaut 3.14 environ. Et ensuite ?", 0)
        assertEquals("Pi vaut 3.14 environ.", first?.first)
        assertTrue((first?.second ?: 0) > 0)

        // Does not split on numbered list markers like "1. "
        val listText = "1. Première étape importante.\n2. Deuxième étape."
        val step1 = extractNextSpeakableSentence(listText, 0)
        assertEquals("Première étape importante.", step1?.first)

        // Soft-splits long streaming text without sentence punctuation at comma/whitespace
        val longClause = "Cette explication est très détaillée pour bien comprendre la notion, " +
            "alors nous avançons tranquillement afin que chaque mot reste parfaitement clair et fluide pendant l'écoute."
        val chunk = extractNextSpeakableSentence(longClause, 0, softChunkLimit = 100)
        assertTrue(chunk != null && chunk.first.length <= 105 && chunk.first.isNotBlank())
    }
}
