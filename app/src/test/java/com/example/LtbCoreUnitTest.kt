package com.example

import com.example.core.AppLanguage
import com.example.core.NotificationHelper
import com.example.core.isValidGeminiApiKeyFormat
import com.example.core.normalizeGeminiApiKey
import com.example.data.model.AiMessage
import com.example.data.model.AiSearchDateFilter
import com.example.data.model.AiSearchQuery
import com.example.data.model.ChatConversation
import com.example.data.model.AiSearchRoleFilter
import com.example.data.model.AiSearchTypeFilter
import com.example.data.model.AiSession
import com.example.data.model.AiStudyMode
import com.example.data.model.AnnouncementCategory
import com.example.data.model.AppAccentPalette
import com.example.data.model.AppFontStyle
import com.example.data.model.AppWallpaperStyle
import com.example.data.model.EuropeanSeason
import com.example.data.model.SchoolAnnouncement
import com.example.data.model.SeasonalEffectMode
import com.example.data.repository.AiRepository
import com.example.data.repository.CachedDirectRoute
import com.example.data.repository.ChatTurn
import com.example.data.repository.DirectEndpoint
import com.example.data.model.AiMemoryItem
import com.example.data.repository.DirectGeminiClient
import com.example.tools.AiToolEngine
import com.example.tools.EnvironmentMediaHelper
import com.example.tools.IndustrialCircuitEngine
import com.example.tools.IndustrialCircuitState
import com.example.tools.IndustrialStarterType
import com.example.tools.MotorCoupling
import com.example.tools.MotorDirection
import com.example.tools.SmartCalculatorEngine
import com.example.tools.extractNextSpeakableSentence
import com.example.tools.stripMarkdownForSpeech
import com.example.ui.components.AiMessageBlock
import com.example.ui.components.AiTextNormalizer
import com.example.ui.components.cleanMarkdownForCopy
import com.example.ui.components.parseAiDiagramJson
import com.example.ui.components.parseAiMessageBlocks
import com.example.viewmodel.AiAssistantViewModel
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

    @Test
    fun notificationDetection_seedsBaselineAndNotifiesOnlyNewUnfocusedIncomingMessages() {
        val me = "user_me"
        val alice = "user_alice"
        val bob = "user_bob"
        val oldChat = ChatConversation(
            id = "c1",
            title = "Alice",
            lastMessageSenderId = alice,
            lastMessageText = "Ancien message",
            lastMessageAt = Timestamp(1000, 0)
        )

        // Initial snapshot only seeds baseline (no alert for old messages)
        val initial = NotificationHelper.detectNewIncomingChats(
            previousSignatures = null,
            chats = listOf(oldChat),
            currentUserId = me,
            suppressedChatId = null
        )
        assertTrue(initial.chatsToNotify.isEmpty())

        // Own outgoing message is ignored
        val ownReply = oldChat.copy(lastMessageSenderId = me, lastMessageText = "Salut", lastMessageAt = Timestamp(1010, 0))
        val afterOwn = NotificationHelper.detectNewIncomingChats(
            previousSignatures = initial.updatedSignatures,
            chats = listOf(ownReply),
            currentUserId = me,
            suppressedChatId = null
        )
        assertTrue(afterOwn.chatsToNotify.isEmpty())

        // Incoming message in currently open chat is suppressed (still updates signature)
        val aliceReply = oldChat.copy(lastMessageSenderId = alice, lastMessageText = "Tu es là ?", lastMessageAt = Timestamp(1020, 0))
        val whileOpen = NotificationHelper.detectNewIncomingChats(
            previousSignatures = afterOwn.updatedSignatures,
            chats = listOf(aliceReply),
            currentUserId = me,
            suppressedChatId = "c1"
        )
        assertTrue(whileOpen.chatsToNotify.isEmpty())

        // Leaving that chat does not replay the suppressed message
        val afterLeaving = NotificationHelper.detectNewIncomingChats(
            previousSignatures = whileOpen.updatedSignatures,
            chats = listOf(aliceReply),
            currentUserId = me,
            suppressedChatId = null
        )
        assertTrue(afterLeaving.chatsToNotify.isEmpty())

        // Brand-new incoming chat notifies even with earlier server timestamp (clock skew safe)
        val bobChat = ChatConversation(
            id = "c2",
            title = "Bob",
            lastMessageSenderId = bob,
            lastMessageText = "Bonjour !",
            lastMessageAt = Timestamp(995, 0)
        )
        val afterBob = NotificationHelper.detectNewIncomingChats(
            previousSignatures = afterLeaving.updatedSignatures,
            chats = listOf(aliceReply, bobChat),
            currentUserId = me,
            suppressedChatId = "c1"
        )
        assertEquals(listOf("c2"), afterBob.chatsToNotify.map { it.id })
    }

    @Test
    fun richAiMessage_parsesBlocksDiagramsAndCleansCopyText() {
        val sample = """
            ### Cycle de l'eau
            Voici **un résumé** simple avec `F = m * a`.

            - Évaporation
            - Condensation

            1. Pluie
            2. Ruissellement

            | Étape | Effet |
            | --- | --- |
            | Chaleur | Vapeur |

            ---

            ```diagram
            {"type":"cycle","title":"Cycle de l'eau","items":[{"label":"Évaporation","detail":"Mer -> air"},{"label":"Pluie","detail":"Retour"}]}
            ```

            ```kotlin
            val x = 2 * 3
            ```
        """.trimIndent()

        val blocks = parseAiMessageBlocks(sample, isStreaming = false)
        assertTrue(blocks.any { it is AiMessageBlock.Heading && it.level == 3 && it.text == "Cycle de l'eau" })
        assertTrue(blocks.any { it is AiMessageBlock.BulletItem && it.text == "Évaporation" })
        assertTrue(blocks.any { it is AiMessageBlock.NumberedItem && it.number == "1" && it.text == "Pluie" })
        assertTrue(blocks.any { it is AiMessageBlock.TableBlock && it.headers == listOf("Étape", "Effet") && it.rows.size == 1 })
        assertTrue(blocks.any { it is AiMessageBlock.Divider })
        assertTrue(blocks.any { it is AiMessageBlock.DiagramBlock && it.spec.type == "cycle" && it.spec.nodes.size == 2 })
        assertTrue(blocks.any { it is AiMessageBlock.CodeBlock && it.language == "kotlin" && it.code.contains("val x = 2 * 3") })

        val streamingDiagram = parseAiMessageBlocks("Voici:\n```diagram\n{\"type\":\"bar\",\"title\":\"Test", isStreaming = true)
        assertTrue(streamingDiagram.any { it is AiMessageBlock.DiagramLoading })

        val copied = cleanMarkdownForCopy("### Titre\nVoici **du gras** et `F = m * a`.")
        assertFalse(copied.contains("###"))
        assertFalse(copied.contains("**"))
        assertFalse(copied.contains("`"))
        assertTrue(copied.contains("Titre"))
        assertTrue(copied.contains("du gras"))
        assertTrue(copied.contains("m * a"))
    }

    @Test
    fun diagramParser_acceptsValidSpecsAndRejectsInvalidJson() {
        val bar = parseAiDiagramJson(
            """{"type":"bar","title":"Ventes","unit":"%","items":[{"label":"A","value":40},{"label":"B","value":60}]}"""
        )
        assertEquals("bar", bar?.type)
        assertEquals("Ventes", bar?.title)
        assertEquals("%", bar?.unit)
        assertEquals(2, bar?.nodes?.size)
        assertEquals(40.0, bar?.nodes?.first()?.value ?: 0.0, 1e-6)

        assertNull(parseAiDiagramJson("not json"))
        assertNull(parseAiDiagramJson("""{"type":"bar","items":[]}"""))
    }

    @Test
    fun imageGenerationIntent_routesImagesWithoutHijackingDiagrams() {
        assertTrue(AiAssistantViewModel.isExplicitImageGenerationPrompt("Génère une image d'un chat sous la neige"))
        assertTrue(AiAssistantViewModel.isExplicitImageGenerationPrompt("Dessine un paysage d'hiver"))
        assertTrue(AiAssistantViewModel.isExplicitImageGenerationPrompt("Generate an image of a solar system"))
        assertFalse(AiAssistantViewModel.isExplicitImageGenerationPrompt("Fais-moi un schéma du cycle de l'eau"))
        assertFalse(AiAssistantViewModel.isExplicitImageGenerationPrompt("Crée un diagramme en barres"))
        assertFalse(AiAssistantViewModel.isExplicitImageGenerationPrompt("Explique la loi d'Ohm"))

        assertTrue(
            AiAssistantViewModel.isExplicitImageGenerationPrompt(
                "Corrige cette image en améliorant la lumière",
                hasAttachedImage = true
            )
        )
        assertFalse(
            AiAssistantViewModel.isExplicitImageGenerationPrompt(
                "Corrige cette image en améliorant la lumière",
                hasAttachedImage = false
            )
        )
    }

    @Test
    fun appearanceEnums_mapKeysAndFallbackSafely() {
        assertEquals(AppAccentPalette.EMERALD, AppAccentPalette.fromKey("emerald"))
        assertEquals(AppAccentPalette.COBALT, AppAccentPalette.fromKey("unknown"))
        assertEquals(AppAccentPalette.COBALT, AppAccentPalette.fromKey(null))

        assertEquals(AppFontStyle.EDITORIAL, AppFontStyle.fromKey("editorial"))
        assertEquals(AppFontStyle.MONO, AppFontStyle.fromKey("mono"))
        assertEquals(AppFontStyle.MODERN, AppFontStyle.fromKey("unknown"))

        assertEquals(AppWallpaperStyle.STARRY_NIGHT, AppWallpaperStyle.fromKey("starry_night"))
        assertEquals(AppWallpaperStyle.STUDY_GRID, AppWallpaperStyle.fromKey("study_grid"))
        assertEquals(AppWallpaperStyle.SEASONAL, AppWallpaperStyle.fromKey("invalid"))
    }

    @Test
    fun electricalCircuitDiagram_parsesSpecAndAppearsInSystemInstruction() {
        val circuit = parseAiDiagramJson(
            """{"type":"circuit","title":"Circuit série","items":[{"label":"BATTERY","detail":"12V"},{"label":"RESISTOR","detail":"100Ω"},{"label":"LAMP","detail":"L1"}]}"""
        )
        assertEquals("circuit", circuit?.type)
        assertEquals("Circuit série", circuit?.title)
        assertEquals(3, circuit?.nodes?.size)
        assertEquals("BATTERY", circuit?.nodes?.first()?.label)

        val instruction = DirectGeminiClient.buildTutorSystemInstruction(
            language = AppLanguage.FR,
            studyMode = AiStudyMode.COACH
        )
        assertTrue(instruction.contains("circuit"))
    }

    @Test
    fun environmentMediaHelper_formatsDurationsSizesAndMimes() {
        assertEquals("0:00", EnvironmentMediaHelper.formatDuration(0L))
        assertEquals("0:05", EnvironmentMediaHelper.formatDuration(5_000L))
        assertEquals("3:27", EnvironmentMediaHelper.formatDuration(207_000L))

        assertEquals("0 KB", EnvironmentMediaHelper.formatSize(0L))
        assertEquals("512 B", EnvironmentMediaHelper.formatSize(512L))
        assertEquals("10 KB", EnvironmentMediaHelper.formatSize(10_240L))
        assertEquals("2.00 MB", EnvironmentMediaHelper.formatSize(2L * 1024L * 1024L))

        assertEquals("audio/mpeg", EnvironmentMediaHelper.resolveAudioMime("", "cours.mp3"))
        assertEquals("audio/mp4", EnvironmentMediaHelper.resolveAudioMime("application/octet-stream", "memo.m4a"))
        assertEquals("audio/wav", EnvironmentMediaHelper.resolveAudioMime("audio/wav", "test.bin"))
        assertEquals("audio/flac", EnvironmentMediaHelper.resolveAudioMime("", "track.flac"))
    }

    @Test
    fun announcementCategory_mapsKeysAndDefaultsToAdmin() {
        assertEquals(AnnouncementCategory.URGENT, AnnouncementCategory.fromKey("URGENT"))
        assertEquals(AnnouncementCategory.EXAMS, AnnouncementCategory.fromKey("examens"))
        assertEquals(AnnouncementCategory.SCHEDULE, AnnouncementCategory.fromKey("EMPLOI_DU_TEMPS"))
        assertEquals(AnnouncementCategory.EVENT, AnnouncementCategory.fromKey("EVENEMENT"))
        assertEquals(AnnouncementCategory.COURSE, AnnouncementCategory.fromKey("COURS"))
        assertEquals(AnnouncementCategory.ADMIN, AnnouncementCategory.fromKey("unknown"))
        assertEquals(AnnouncementCategory.ADMIN, AnnouncementCategory.fromKey(null))
    }

    @Test
    fun industrialCircuitEngine_enforcesInterlocksTimersAndThermalFault() {
        // 1. Direct 1-way (DOL)
        var dol = IndustrialCircuitState(starterType = IndustrialStarterType.DOL_1, q1Closed = false)
        dol = IndustrialCircuitEngine.pressStartS1(dol)
        assertFalse(dol.isMotorRunning)
        dol = IndustrialCircuitEngine.toggleQ1(dol)
        dol = IndustrialCircuitEngine.pressStartS1(dol)
        assertTrue(dol.km1)
        assertEquals(MotorDirection.FORWARD, dol.motorDirection)
        assertEquals(MotorCoupling.DIRECT, dol.coupling)

        // Thermal fault trips motor and lights red lamp H2
        dol = IndustrialCircuitEngine.toggleThermalFaultF1(dol)
        assertFalse(dol.isMotorRunning)
        assertTrue(dol.h2FaultRed)
        dol = IndustrialCircuitEngine.pressStartS1(dol)
        assertFalse(dol.isMotorRunning)
        dol = IndustrialCircuitEngine.toggleThermalFaultF1(dol)
        assertFalse(dol.h2FaultRed)

        // 2. Direct 2-way (REV_2) cross-interlock blocks simultaneous KM1 & KM2
        var rev = IndustrialCircuitState(starterType = IndustrialStarterType.REV_2, q1Closed = true)
        rev = IndustrialCircuitEngine.pressStartS1(rev)
        assertEquals(MotorDirection.FORWARD, rev.motorDirection)
        rev = IndustrialCircuitEngine.pressStartS2(rev)
        assertTrue(rev.km1)
        assertFalse(rev.km2)
        rev = IndustrialCircuitEngine.pressStopS0(rev)
        rev = IndustrialCircuitEngine.pressStartS2(rev)
        assertTrue(rev.km2)
        assertEquals(MotorDirection.REVERSE, rev.motorDirection)

        // 3. Star-Delta Y -> Delta transition after KT1 expires
        var yd = IndustrialCircuitState(starterType = IndustrialStarterType.STAR_DELTA, q1Closed = true, timerDurationSec = 2.0f)
        yd = IndustrialCircuitEngine.pressStartS1(yd)
        assertEquals(MotorCoupling.STAR, yd.coupling)
        assertTrue(yd.km2)
        assertFalse(yd.km3)
        yd = IndustrialCircuitEngine.stepTimer(yd, 1.0f)
        assertEquals(MotorCoupling.STAR, yd.coupling)
        yd = IndustrialCircuitEngine.stepTimer(yd, 1.2f)
        assertEquals(MotorCoupling.DELTA, yd.coupling)
        assertFalse(yd.km2)
        assertTrue(yd.km3)

        // 4. Stator Resistor shunt after KT1 expires
        var sr = IndustrialCircuitState(starterType = IndustrialStarterType.STATOR_RES, q1Closed = true, timerDurationSec = 1.5f)
        sr = IndustrialCircuitEngine.pressStartS1(sr)
        assertEquals(MotorCoupling.RESISTOR, sr.coupling)
        sr = IndustrialCircuitEngine.stepTimer(sr, 2.0f)
        assertEquals(MotorCoupling.DIRECT, sr.coupling)
        assertTrue(sr.km2)
    }

    @Test
    fun announcementNotificationDetection_onlyAlertsNewOfficialOrUrgentFromOthers() {
        val me = "user_me"
        val existing = SchoolAnnouncement(id = "a1", authorId = "admin", verifiedOfficial = true, title = "Old")
        val initial = NotificationHelper.detectNewAnnouncements(null, listOf(existing), me)
        assertTrue(initial.announcementsToNotify.isEmpty())

        val ownUrgent = SchoolAnnouncement(id = "a2", authorId = me, category = "URGENT", title = "Mine")
        val peerNormal = SchoolAnnouncement(id = "a3", authorId = "bob", category = "COURS", verifiedOfficial = false)
        val peerOfficial = SchoolAnnouncement(id = "a4", authorId = "admin", verifiedOfficial = true, title = "Examens")
        val check = NotificationHelper.detectNewAnnouncements(
            previousIds = initial.updatedIds,
            announcements = listOf(existing, ownUrgent, peerNormal, peerOfficial),
            currentUserId = me
        )
        assertEquals(listOf("a4"), check.announcementsToNotify.map { it.id })
    }

    @Test
    fun aiToolEngine_buildsMemoryContextParsesTablesAndDetectsTools() {
        val memories = listOf(
            AiMemoryItem(
                id = "m_temp",
                title = "Note temporaire",
                content = "Rappel TP vendredi",
                category = "task",
                persistence = "temporary"
            ),
            AiMemoryItem(
                id = "m_perm",
                title = "Classe",
                content = "Terminale F3 LTB Bangui",
                category = "preference",
                persistence = "persistent"
            )
        )
        val promptCtx = AiToolEngine.buildMemoryContextPrompt(memories)
        assertTrue(promptCtx.contains("Terminale F3"))
        assertTrue(promptCtx.indexOf("Classe") < promptCtx.indexOf("Note temporaire"))

        val mdRows = AiToolEngine.parseTableRows(
            """
            | Matière | Note |
            | --- | --- |
            | Maths | 16 |
            | Physique | 14 |
            """.trimIndent()
        )
        assertEquals(3, mdRows.size)
        assertEquals(listOf("Matière", "Note"), mdRows[0])
        assertEquals(listOf("Maths", "16"), mdRows[1])

        val csvRows = AiToolEngine.parseTableRows("Nom;Age\nSonia;17\nAlice;18")
        assertEquals(3, csvRows.size)
        assertEquals(listOf("Sonia", "17"), csvRows[1])

        val memCalls = AiToolEngine.detectLocalToolCalls("Retiens que je suis en Terminale F3 au LTB.")
        assertEquals(1, memCalls.size)
        assertEquals("save_memory", memCalls.first().name)
        assertTrue(memCalls.first().args["content"].orEmpty().contains("Terminale F3"))

        val excelCalls = AiToolEngine.detectLocalToolCalls("Crée un fichier Excel de mon budget mensuel")
        assertEquals(1, excelCalls.size)
        assertEquals("queue_task", excelCalls.first().name)
        assertEquals("excel", excelCalls.first().args["taskType"])

        val pdfCalls = AiToolEngine.detectLocalToolCalls("Prépare un rapport PDF sur le démarrage étoile-triangle")
        assertEquals("pdf", pdfCalls.firstOrNull()?.args?.get("taskType"))

        assertEquals(0, AiToolEngine.validateTaskProgress(-10))
        assertEquals(100, AiToolEngine.validateTaskProgress(150))
    }

    @Test
    fun aiTextNormalizer_cleansLatexAndTagsWhilePreservingCurrenciesAccentsAndCode() {
        // Real currencies preserved (French & US styles)
        val currencies = AiTextNormalizer.normalizeProse(
            "Le livre coûte 15 €, un téléphone à 120 $, entre \$10 et \$20, et prix : 25,50 €."
        )
        assertTrue(currencies.contains("15 €"))
        assertTrue(currencies.contains("120 $"))
        assertTrue(currencies.contains("\$10"))
        assertTrue(currencies.contains("\$20"))
        assertTrue(currencies.contains("25,50 €"))

        // Inline LaTeX formulas converted to clean Unicode without stray $ or \
        val inlineMath = AiTextNormalizer.normalizeProse(
            "On utilise \$\\frac{U}{R}\$, \$\\sqrt{x}\$, \$100\\ \\Omega\$ et \\(x^2 + 1 = 0\\)."
        )
        assertFalse(inlineMath.contains("$"))
        assertFalse(inlineMath.contains("\\"))
        assertTrue(inlineMath.contains("Ω"))
        assertTrue(inlineMath.contains("√"))
        assertTrue(inlineMath.contains("²"))

        // Display formula parsed into FormulaBlock
        val withFormula = "Voici la loi d'Ohm :\n\$\$U = R \\times I\$\$\nElle est essentielle en électricité ⚡."
        val formulaBlocks = parseAiMessageBlocks(withFormula, isStreaming = false)
        assertTrue(formulaBlocks.any { it is AiMessageBlock.FormulaBlock && it.formula.contains("×") && !it.formula.contains("$") && !it.formula.contains("\\") })
        assertTrue(formulaBlocks.any { it is AiMessageBlock.Paragraph && it.text.contains("électricité ⚡") })

        // Decorative runs, <think>, HTML tags & entities cleaned
        val raw = "<think>raisonnement interne secret</think>\n<b>Bonjour</b>&nbsp;!<br>Ceci est ***important***.\n\$\$\$\n€€€"
        val prepared = AiTextNormalizer.prepareRawMessage(raw, isStreaming = false)
        val cleanedBlocks = parseAiMessageBlocks(prepared, isStreaming = false)
        val copy = cleanMarkdownForCopy(raw)
        assertFalse(copy.contains("secret"))
        assertFalse(copy.contains("<think>"))
        assertFalse(copy.contains("<b>"))
        assertFalse(copy.contains("<br>"))
        assertFalse(copy.contains("$$$"))
        assertFalse(copy.contains("€€€"))
        assertFalse(copy.contains("***"))
        assertTrue(copy.contains("Bonjour"))
        assertTrue(copy.contains("important"))
        assertTrue(cleanedBlocks.any { it is AiMessageBlock.Divider })

        // Unclosed <think> stripped during streaming
        val streaming = AiTextNormalizer.prepareRawMessage("Début\n<think>réflexion en cours", isStreaming = true)
        assertFalse(streaming.contains("réflexion"))

        // NFD French accents normalized to NFC & emojis preserved
        val nfd = "e\u0301lectricite\u0301, franc\u0327ais, lec\u0327on, œuf, café 😊"
        val nfc = AiTextNormalizer.prepareRawMessage(nfd, isStreaming = false)
        assertTrue(nfc.contains("électricité"))
        assertTrue(nfc.contains("français"))
        assertTrue(nfc.contains("leçon"))
        assertTrue(nfc.contains("œuf"))
        assertTrue(nfc.contains("café 😊"))

        // Code blocks preserve literal $total and HTML tags untouched
        val withCode = """
            Exemple :
            ```php
            ${'$'}total = 10 + 5;
            echo "<b>${'$'}total</b>";
            ```
        """.trimIndent()
        val codeBlocks = parseAiMessageBlocks(withCode, isStreaming = false)
        val codeBlock = codeBlocks.filterIsInstance<AiMessageBlock.CodeBlock>().first()
        assertTrue(codeBlock.code.contains("\$total = 10 + 5;"))
        assertTrue(codeBlock.code.contains("<b>\$total</b>"))

        // Speech output also unwraps LaTeX cleanly
        val spoken = stripMarkdownForSpeech("La formule est \$U = R \\times I\$ et le coût est 25 €.")
        assertFalse(spoken.contains("$"))
        assertFalse(spoken.contains("\\"))
        assertTrue(spoken.contains("25 €"))
    }
}
