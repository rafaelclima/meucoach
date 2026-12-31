package com.meucoach.app.ui.coach

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.meucoach.app.coach.litert.CoachLivreErrorKind
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.coach.chat.CoachChatRole
import com.meucoach.core.domain.coach.chat.CoachTraceEntry
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoachLivreScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val zone: ZoneId = ZoneId.of("America/Sao_Paulo")
    private val today: LocalDate = LocalDate.of(2026, 12, 23)

    private fun instant(localDateTime: String): Instant =
        java.time.LocalDateTime.parse(localDateTime).atZone(zone).toInstant()

    private fun user(id: String, body: String, at: String) = CoachLivreMessage(
        id = id,
        role = CoachChatRole.USER,
        body = body,
        createdAt = instant(at),
    )

    private fun assistant(id: String, body: String, at: String, trace: List<CoachTraceEntry> = emptyList()) =
        CoachLivreMessage(
            id = id,
            role = CoachChatRole.ASSISTANT,
            body = body,
            createdAt = instant(at),
            trace = trace,
        )

    /**
     * Renders the Coach screen in Coach Livre mode. Returns the state holder
     * so tests can walk Preparing → Tool → Generating → Done. Tall by default
     * so whole timelines compose without lazy scrolling; scroll tests pass a
     * bounded viewport ([height]) to force real lazy measurement.
     */
    private fun setLivreContent(
        initial: CoachLivreUiState,
        height: Dp = 2400.dp,
        onSend: (String) -> Unit = {},
        onCancel: () -> Unit = {},
        onRetry: () -> Unit = {},
        onClear: () -> Unit = {},
        onToday: () -> Unit = {},
        onTrends: () -> Unit = {},
        onReplanRequest: () -> Unit = {},
        onRetryAttachment: () -> Unit = {},
        initialDraft: String? = null,
        onInitialDraftConsumed: () -> Unit = {},
    ): MutableState<CoachLivreUiState> {
        val state = mutableStateOf(initial)
        compose.setContent {
            McTheme(darkTheme = true) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(height),
                ) {
                    CoachScreen(
                        today = today,
                        zoneId = zone,
                        onClearHistory = onClear,
                        onNextToday = onToday,
                        onProgressTrends = onTrends,
                        onReplanRequest = onReplanRequest,
                        livreState = state.value,
                        onSendLivreText = onSend,
                        onCancelLivreAnswer = onCancel,
                        onRetryLivreAnswer = onRetry,
                        onRetryLivreAttachment = onRetryAttachment,
                        initialDraft = initialDraft,
                        onInitialDraftConsumed = onInitialDraftConsumed,
                    )
                }
            }
        }
        compose.waitForIdle()
        return state
    }

    @Test
    fun `vazia mostra saudacao do perfil atalhos e nada do feed legado`() {
        var todayClicks = 0
        var trendsClicks = 0
        val state = setLivreContent(
            CoachLivreUiState(athleteName = "Marina"),
            onToday = { todayClicks++ },
            onTrends = { trendsClicks++ },
        )

        compose.onNodeWithTag("coach-livre-feed").assertExists()
        compose.onNodeWithTag("coach-feed").assertDoesNotExist()
        compose.onNodeWithText("Oi, Marina!", substring = true).assertExists()
        compose.onNodeWithText(CoachLivreLabels.EMPTY_HINT, substring = true).assertExists()
        compose.onNodeWithTag("coach-livre-send").assertIsNotEnabled()

        compose.onNodeWithTag("coach-livre-shortcut-today").performClick()
        compose.onNodeWithTag("coach-livre-shortcut-trends").performClick()
        assertThat(todayClicks).isEqualTo(1)
        assertThat(trendsClicks).isEqualTo(1)

        // Nameless profile: greeting without any placeholder name.
        state.value = CoachLivreUiState(athleteName = null)
        compose.waitForIdle()
        compose.onNodeWithText("Oi! Me pergunta dos seus treinos", substring = true).assertExists()
        compose.onNodeWithText("Oi, Marina!", substring = true).assertDoesNotExist()
    }

    @Test
    fun `timeline continua com divisores de dia no fuso e horarios`() {
        setLivreContent(
            CoachLivreUiState(
                messages = listOf(
                    user("m1", "Como corro hoje?", "2026-12-21T22:00:00"),
                    assistant("m2", "Corra tranquilo hoje.", "2026-12-21T22:01:00"),
                    user("m3", "E amanhã?", "2026-12-22T08:00:00"),
                    assistant("m4", "Amanhã é leve.", "2026-12-22T08:01:00"),
                    user("m5", "Valeu!", "2026-12-23T09:00:00"),
                ),
            ),
        )

        // Lazy timeline opens at the tail (today); older days compose on scroll.
        compose.onNodeWithText("Hoje").assertExists()
        compose.onNodeWithTag("coach-livre-user-m5").assertExists()
        compose.onNodeWithText("09:00", substring = true).assertExists()

        compose.onNodeWithTag("coach-livre-feed").performScrollToIndex(1)
        compose.waitForIdle()
        compose.onNodeWithText("21/12/2026").assertExists()
        compose.onNodeWithTag("coach-livre-user-m1").assertExists()
        compose.onNodeWithTag("coach-livre-assistant-m2").assertExists()
        compose.onNodeWithText("22:00", substring = true).assertExists()

        compose.onNodeWithTag("coach-livre-feed").performScrollToIndex(4)
        compose.waitForIdle()
        compose.onNodeWithText("Ontem").assertExists()
    }

    @Test
    fun `dados usados fechado por padrao expande com ferramenta contagem e periodo`() {
        setLivreContent(
            CoachLivreUiState(
                messages = listOf(
                    user("m1", "Como dormi?", "2026-12-23T09:00:00"),
                    assistant(
                        "m2",
                        "Você dormiu bem essa noite.",
                        "2026-12-23T09:01:00",
                        trace = listOf(
                            CoachTraceEntry("get_health", 3, "2026-12"),
                            CoachTraceEntry("search_activities", 1, null),
                        ),
                    ),
                ),
            ),
        )

        compose.onNodeWithTag("coach-livre-trace-toggle-m2")
            .assertTextContains(CoachLivreLabels.TRACE_TITLE)
        compose.onNodeWithTag("coach-livre-trace-entry-m2-get_health").assertDoesNotExist()

        compose.onNodeWithTag("coach-livre-trace-toggle-m2").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("coach-livre-trace-entry-m2-get_health")
            .assertTextContains("saúde, sono e check-ins: 3 registros · 12/2026")
        compose.onNodeWithTag("coach-livre-trace-entry-m2-search_activities")
            .assertTextContains("suas corridas: 1 registro")
        // Raw tool identifiers never reach the surface.
        compose.onNodeWithText("get_health", substring = true).assertDoesNotExist()

        compose.onNodeWithTag("coach-livre-trace-toggle-m2").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-trace-entry-m2-get_health").assertDoesNotExist()
    }

    @Test
    fun `done ao vivo mostra texto trace e truncamento e some quando persiste`() {
        val done = CoachLivreAnswerState.Done(
            text = "Resposta pronta sobre sua semana.",
            trace = listOf(CoachTraceEntry("get_plan", 2, "2026-12")),
            factsTruncated = true,
        )
        val question = user("m1", "Minha semana?", "2026-12-23T09:00:00")
        val state = setLivreContent(CoachLivreUiState(messages = listOf(question), answer = done))

        compose.onNodeWithTag("coach-livre-done")
            .assertTextContains("Resposta pronta sobre sua semana.")
        compose.onNodeWithTag("coach-livre-trace-toggle-done").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-trace-entry-done-get_plan")
            .assertTextContains("seu plano: 2 registros · 12/2026")
        compose.onNodeWithTag("coach-livre-trace-truncated-done")
            .assertTextContains(CoachLivreLabels.TRACE_TRUNCATED)

        // Once persisted, the timeline message replaces the live Done row.
        val persisted = assistant(
            "m2",
            "Resposta pronta sobre sua semana.",
            "2026-12-23T09:01:00",
            trace = listOf(CoachTraceEntry("get_plan", 2, "2026-12")),
        )
        state.value = CoachLivreUiState(messages = listOf(question, persisted), answer = done)
        compose.waitForIdle()

        compose.onNodeWithTag("coach-livre-done").assertDoesNotExist()
        compose.onNodeWithTag("coach-livre-assistant-m2").assertExists()
        compose.onAllNodesWithTag("coach-livre-assistant-m2").assertCountEquals(1)
    }

    @Test
    fun `preparando planejando ferramenta e streaming com parar`() {
        var cancels = 0
        val question = user("m1", "Analise minha semana.", "2026-12-23T09:00:00")
        val state = setLivreContent(
            CoachLivreUiState(messages = listOf(question)),
            onCancel = { cancels++ },
        )

        state.value = CoachLivreUiState(
            messages = listOf(question),
            answer = CoachLivreAnswerState.Preparing,
        )
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-preparing-bubble")
            .assertTextContains(CoachLivreLabels.PREPARING)

        state.value = CoachLivreUiState(
            messages = listOf(question),
            answer = CoachLivreAnswerState.Planning(round = 2),
        )
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-planning-bubble")
            .assertTextContains(CoachLivreLabels.PLANNING)

        state.value = CoachLivreUiState(
            messages = listOf(question),
            answer = CoachLivreAnswerState.ConsultingTool(tool = "get_health"),
        )
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-tool-bubble")
            .assertTextContains("Consultando saúde, sono e check-ins…")
        compose.onNodeWithText("get_health", substring = true).assertDoesNotExist()
        val toolNode = compose.onNodeWithTag("coach-livre-tool").fetchSemanticsNode()
        assertThat(toolNode.config[SemanticsProperties.LiveRegion])
            .isEqualTo(LiveRegionMode.Polite)

        state.value = CoachLivreUiState(
            messages = listOf(question),
            answer = CoachLivreAnswerState.Generating(partialText = ""),
        )
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-generating-bubble")
            .assertTextContains("Escrevendo…")

        state.value = CoachLivreUiState(
            messages = listOf(question),
            answer = CoachLivreAnswerState.Generating(partialText = "Comecei a responder…"),
        )
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-streaming")
            .assertTextContains("Comecei a responder…")
        compose.onNodeWithTag("coach-livre-send").assertDoesNotExist()
        compose.onNodeWithTag("coach-livre-stop")
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertThat(cancels).isEqualTo(1)
    }

    @Test
    fun `cancelado e cada erro tipado mostram copy honesta com retry`() {
        var retries = 0
        val question = user("m1", "Pergunta longa aqui.", "2026-12-23T09:00:00")
        val state = setLivreContent(
            CoachLivreUiState(
                messages = listOf(question),
                answer = CoachLivreAnswerState.Cancelled,
            ),
            onRetry = { retries++ },
        )

        compose.onNodeWithText(CoachLivreLabels.CANCELLED, substring = true).assertExists()
        compose.onNodeWithTag("coach-livre-retry").performClick()
        assertThat(retries).isEqualTo(1)

        CoachLivreErrorKind.entries.forEach { kind ->
            state.value = CoachLivreUiState(
                messages = listOf(question),
                answer = CoachLivreAnswerState.Error(kind),
            )
            compose.waitForIdle()
            compose.onNodeWithText(CoachLivreLabels.errorCopy(kind), substring = true)
                .assertExists()
            compose.onNodeWithTag("coach-livre-retry").performClick()
        }
        assertThat(retries).isEqualTo(1 + CoachLivreErrorKind.entries.size)
    }

    @Test
    fun `envio longo sem teto e texto livre de saude sem recusa`() {
        val sent = mutableListOf<String>()
        setLivreContent(CoachLivreUiState(), onSend = { sent += it })

        val longText = buildString {
            repeat(80) { append("treino progressivo ") }
            append("com dor leve no joelho")
        }
        assertThat(longText.length).isGreaterThan(500)
        compose.onNodeWithTag("coach-livre-input").performTextInput(longText)
        compose.onNodeWithTag("coach-livre-send").performClick()
        assertThat(sent).containsExactly(longText.trim())

        val healthText = "Tenho dor na canela e estou cansado, o que faço hoje?"
        compose.onNodeWithTag("coach-livre-input").performTextInput(healthText)
        compose.onNodeWithTag("coach-livre-send").performClick()
        assertThat(sent).containsExactly(longText.trim(), healthText)
    }

    @Test
    fun `branco nao envia e durante a resposta o enviar vira parar`() {
        val sent = mutableListOf<String>()
        val state = setLivreContent(CoachLivreUiState(), onSend = { sent += it })

        compose.onNodeWithTag("coach-livre-input").performTextInput("   ")
        compose.onNodeWithTag("coach-livre-send").assertIsNotEnabled()

        compose.onNodeWithTag("coach-livre-input").performTextClearance()
        compose.onNodeWithTag("coach-livre-input").performTextInput("oi")
        compose.onNodeWithTag("coach-livre-send").assertIsEnabled()

        state.value = CoachLivreUiState(
            messages = listOf(user("m1", "oi", "2026-12-23T09:00:00")),
            answer = CoachLivreAnswerState.Generating(partialText = "respondendo…"),
        )
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-send").assertDoesNotExist()
        compose.onNodeWithTag("coach-livre-stop").assertExists()
        assertThat(sent).isEmpty()
    }

    @Test
    fun `quick prompt envia texto natural fixo e ajustar abre o fluxo de replan`() {
        val sent = mutableListOf<String>()
        var replanRequests = 0
        setLivreContent(
            CoachLivreUiState(),
            onSend = { sent += it },
            onReplanRequest = { replanRequests++ },
        )

        compose.onNodeWithTag("coach-livre-quick-last-run").performScrollTo().performClick()
        assertThat(sent).containsExactly(CoachLivreQuickPrompts.LAST_RUN)

        compose.onNodeWithTag("coach-livre-quick-adjust").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-adjust-sheet").assertExists()
        compose.onNodeWithTag("coach-adjust-generic").performClick()
        compose.waitForIdle()
        assertThat(replanRequests).isEqualTo(1)
    }

    @Test
    fun `apagar conversa pede confirmacao antes de limpar`() {
        var clears = 0
        setLivreContent(
            CoachLivreUiState(
                messages = listOf(user("m1", "Olá", "2026-12-23T09:00:00")),
            ),
            onClear = { clears++ },
        )

        compose.onNodeWithTag("coach-livre-clear").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-clear-dialog").assertExists()
        assertThat(clears).isEqualTo(0)

        compose.onNodeWithTag("coach-livre-clear-cancel").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-clear-dialog").assertDoesNotExist()
        assertThat(clears).isEqualTo(0)

        compose.onNodeWithTag("coach-livre-clear").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-clear-confirm").performClick()
        compose.waitForIdle()
        assertThat(clears).isEqualTo(1)
        compose.onNodeWithTag("coach-livre-clear-dialog").assertDoesNotExist()
    }

    @Test
    fun `apagar conversa pela ajuda tambem pede confirmacao`() {
        var clears = 0
        setLivreContent(
            CoachLivreUiState(
                messages = listOf(user("m1", "Olá", "2026-12-23T09:00:00")),
            ),
            onClear = { clears++ },
        )

        compose.onNodeWithTag("coach-chat-info").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-info-clear").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("coach-livre-clear-dialog").assertExists()
        assertThat(clears).isEqualTo(0)

        compose.onNodeWithTag("coach-livre-clear-confirm").performClick()
        compose.waitForIdle()
        assertThat(clears).isEqualTo(1)
        compose.onNodeWithTag("coach-livre-clear-dialog").assertDoesNotExist()
    }

    @Test
    fun `resumo da conversa aparece como contexto e nao como fala`() {
        setLivreContent(
            CoachLivreUiState(
                messages = listOf(
                    CoachLivreMessage(
                        id = "s1",
                        role = CoachChatRole.SUMMARY,
                        body = "Conversamos sobre a prova de fevereiro.",
                        createdAt = instant("2026-12-22T20:00:00"),
                    ),
                    user("m1", "Retomando: e a prova?", "2026-12-23T09:00:00"),
                ),
            ),
        )

        compose.onNodeWithTag("coach-livre-summary-s1").assertExists()
        compose.onNodeWithText("Resumo da conversa").assertExists()
        compose.onNodeWithText("Conversamos sobre a prova de fevereiro.", substring = true)
            .assertExists()
        compose.onNodeWithTag("coach-livre-assistant-s1").assertDoesNotExist()
    }

    private fun longConversation(): List<CoachLivreMessage> = (1..18).map { index ->
        if (index % 2 == 1) {
            user(
                "m$index",
                "Pergunta longa número $index sobre o treino da semana e a recuperação.",
                "2026-12-23T09:00:00",
            )
        } else {
            assistant(
                "m$index",
                "Resposta número $index sobre o treino, com orientação e contexto para o dia.",
                "2026-12-23T09:01:00",
            )
        }
    }

    private fun scrollAxisValue(): Float = compose.onNodeWithTag("coach-livre-feed")
        .fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.VerticalScrollAxisRange)
        ?.value()
        ?: error("feed sem eixo de rolagem")

    private fun assertTailRowVisible(rowTag: String) {
        val feed = compose.onNodeWithTag("coach-livre-feed").fetchSemanticsNode().boundsInRoot
        val row = compose.onNodeWithTag(rowTag).fetchSemanticsNode().boundsInRoot
        val tolerance = with(compose.density) { 32.dp.toPx() }
        assertThat(row.bottom).isLessThanOrEqualTo(feed.bottom + 1f)
        assertThat(feed.bottom - row.bottom).isLessThanOrEqualTo(tolerance)
        compose.onNodeWithTag(rowTag).assertIsDisplayed()
    }

    @Test
    fun `abertura rola para o fim da conversa sem animar o historico`() {
        setLivreContent(CoachLivreUiState(messages = longConversation()), height = 380.dp)
        compose.waitForIdle()

        compose.onNodeWithTag("coach-livre-row-m18").assertIsDisplayed()
        compose.onNodeWithTag("coach-livre-row-m1").assertDoesNotExist()
        assertTailRowVisible("coach-livre-row-m18")
    }

    @Test
    fun `ultima mensagem maior que a viewport abre mostrando o fim do texto`() {
        val body = buildString {
            append("INÍCIO-DA-RESPOSTA\n")
            repeat(60) { append("Parágrafo $it com detalhes suficientes para ocupar várias linhas da tela.\n") }
            append("FIM-DA-RESPOSTA")
        }
        val messages = listOf(
            user("m1", "Pergunta", "2026-12-23T09:00:00"),
            assistant("m2", body, "2026-12-23T09:01:00"),
        )
        setLivreContent(CoachLivreUiState(messages = messages), height = 380.dp)
        compose.waitForIdle()

        assertTailRowVisible("coach-livre-row-m2")
        compose.onNodeWithText("FIM-DA-RESPOSTA", substring = true).assertIsDisplayed()
    }

    @Test
    fun `historico que chega depois do primeiro frame nao pisca vazio e abre no fim`() {
        val state = setLivreContent(CoachLivreUiState(historyLoaded = false), height = 380.dp)
        compose.waitForIdle()

        compose.onNodeWithTag("coach-livre-empty").assertDoesNotExist()
        compose.onNodeWithTag("coach-livre-greeting").assertDoesNotExist()

        state.value = CoachLivreUiState(messages = longConversation(), historyLoaded = true)
        compose.waitForIdle()

        compose.onNodeWithTag("coach-livre-empty").assertDoesNotExist()
        assertTailRowVisible("coach-livre-row-m18")
    }

    @Test
    fun `streaming em andamento mantem a cauda visivel a cada delta`() {
        val state = setLivreContent(CoachLivreUiState(messages = longConversation()), height = 380.dp)
        compose.waitForIdle()

        state.value = state.value.copy(
            answer = CoachLivreAnswerState.Generating(partialText = "Resposta em andamento. ".repeat(40)),
        )
        compose.waitForIdle()
        assertTailRowVisible("coach-livre-live-row")

        state.value = state.value.copy(
            answer = CoachLivreAnswerState.Generating(partialText = "Resposta em andamento. ".repeat(120)),
        )
        compose.waitForIdle()
        assertTailRowVisible("coach-livre-live-row")
    }

    @Test
    fun `rolar para cima solta o acompanhamento e voltar ao fim religa`() {
        val state = setLivreContent(
            CoachLivreUiState(
                messages = longConversation(),
                answer = CoachLivreAnswerState.Generating(partialText = "Início."),
            ),
            height = 380.dp,
        )
        compose.waitForIdle()
        assertTailRowVisible("coach-livre-live-row")
        val atTail = scrollAxisValue()

        compose.onNodeWithTag("coach-livre-feed").performTouchInput { swipeDown() }
        compose.waitForIdle()
        assertThat(scrollAxisValue()).isLessThan(atTail)

        state.value = state.value.copy(
            answer = CoachLivreAnswerState.Generating(partialText = "Delta novo. ".repeat(60)),
        )
        compose.waitForIdle()
        assertThat(scrollAxisValue()).isLessThan(atTail)

        // A short live row lets the semantics scroll reach the true end.
        state.value = state.value.copy(answer = CoachLivreAnswerState.Generating(partialText = "Fim."))
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-feed").performScrollToIndex(19)
        compose.waitForIdle()
        assertTailRowVisible("coach-livre-live-row")

        state.value = state.value.copy(
            answer = CoachLivreAnswerState.Generating(partialText = "Resposta longa. ".repeat(120)),
        )
        compose.waitForIdle()
        assertTailRowVisible("coach-livre-live-row")
    }

    @Test
    fun `enviar nova pergunta com a conversa rolada para cima volta ao fim`() {
        val state = setLivreContent(CoachLivreUiState(messages = longConversation()), height = 380.dp)
        compose.waitForIdle()
        val atTail = scrollAxisValue()

        compose.onNodeWithTag("coach-livre-feed").performTouchInput { swipeDown() }
        compose.waitForIdle()
        assertThat(scrollAxisValue()).isLessThan(atTail)

        state.value = state.value.copy(
            messages = longConversation() + user("m19", "Nova pergunta", "2026-12-23T09:02:00"),
        )
        compose.waitForIdle()

        assertTailRowVisible("coach-livre-row-m19")
    }

    @Test
    fun `alvos e descricoes de acessibilidade do composer e da conclusao`() {
        setLivreContent(
            CoachLivreUiState(
                messages = listOf(
                    user("m1", "Como foi a semana?", "2026-12-23T09:00:00"),
                    assistant("m2", "Semana consistente, com descanso bom.", "2026-12-23T09:01:00"),
                ),
            ),
        )

        compose.onNodeWithContentDescription("Escreve sua mensagem para o Coach").assertExists()
        compose.onNodeWithContentDescription("Enviar mensagem")
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
        compose.onNodeWithContentDescription("Apagar conversa do Coach Livre").assertExists()

        val conclusion = compose.onNodeWithTag("coach-livre-assistant-m2").fetchSemanticsNode()
        assertThat(conclusion.config[SemanticsProperties.LiveRegion])
            .isEqualTo(LiveRegionMode.Polite)
    }

    @Test
    fun `markdown leve formata negrito titulos listas e codigo`() {
        val bold = livreMarkdown("oi **tudo** bem")
        assertThat(bold.text).isEqualTo("oi tudo bem")
        assertThat(bold.spanStyles.single().item.fontWeight).isEqualTo(FontWeight.Bold)
        assertThat(bold.spanStyles.single().start).isEqualTo(3)
        assertThat(bold.spanStyles.single().end).isEqualTo(7)

        val structured = livreMarkdown("# Título\n- primeiro item\n* segundo")
        assertThat(structured.text).isEqualTo("Título\n• primeiro item\n• segundo")
        assertThat(structured.spanStyles.first().item.fontWeight).isEqualTo(FontWeight.Bold)

        val code = livreMarkdown("use `get_plan` aqui")
        assertThat(code.text).isEqualTo("use get_plan aqui")
        assertThat(code.spanStyles.single().item.fontFamily).isEqualTo(FontFamily.Monospace)
    }

    @Test
    fun `markdown leve mantem marcador nao fechado como texto literal`() {
        assertThat(livreMarkdown("oi **tudo").text).isEqualTo("oi **tudo")
        assertThat(livreMarkdown("um `codigo").text).isEqualTo("um `codigo")
        assertThat(livreMarkdown("").text).isEqualTo("")
    }

    @Test
    fun `rotulos de ferramenta sao amigaveis e desconhecida vira generica`() {
        assertThat(CoachLivreLabels.toolLabel("get_health"))
            .isEqualTo("saúde, sono e check-ins")
        assertThat(CoachLivreLabels.toolLabel("search_activities")).isEqualTo("suas corridas")
        assertThat(CoachLivreLabels.toolLabel("calculate")).isEqualTo("a calculadora")
        assertThat(CoachLivreLabels.toolLabel("get_plan")).isEqualTo("seu plano")
        assertThat(CoachLivreLabels.toolLabel("ferramenta_nova")).isEqualTo("seus dados")
        assertThat(CoachLivreLabels.consulting("get_races")).isEqualTo("Consultando suas provas…")
    }

    @Test
    fun `copias de erro sao distintas honestas e sem codigo tecnico`() {
        val copies = CoachLivreErrorKind.entries.map { CoachLivreLabels.errorCopy(it) }
        assertThat(copies).doesNotHaveDuplicates()
        assertThat(copies).allSatisfy { copy ->
            assertThat(copy).isNotBlank()
            assertThat(copy).doesNotContain("{")
            assertThat(copy).doesNotContain("MODEL_")
            assertThat(copy).doesNotContain("BUSY")
        }
        assertThat(CoachLivreLabels.errorCopy(CoachLivreErrorKind.MODEL_UNAVAILABLE))
            .contains("não está instalado")
        assertThat(CoachLivreLabels.errorCopy(CoachLivreErrorKind.CONTEXT_OVERFLOW))
            .contains("conversa ficou longa")
    }

    @Test
    fun `rotulos de dia periodo contagem e saudacao seguem o contrato`() {
        assertThat(CoachLivreLabels.dayLabel(today, today)).isEqualTo("Hoje")
        assertThat(CoachLivreLabels.dayLabel(today.minusDays(1), today)).isEqualTo("Ontem")
        assertThat(CoachLivreLabels.dayLabel(LocalDate.of(2026, 12, 21), today))
            .isEqualTo("21/12/2026")

        assertThat(CoachLivreLabels.traceLine(CoachTraceEntry("get_health", 1, "2026-12")))
            .isEqualTo("saúde, sono e check-ins: 1 registro · 12/2026")
        assertThat(CoachLivreLabels.traceLine(CoachTraceEntry("get_health", 0, null)))
            .isEqualTo("saúde, sono e check-ins: 0 registros")
        assertThat(CoachLivreLabels.periodLabel("2026-12")).isEqualTo("12/2026")

        assertThat(CoachLivreLabels.greeting("Marina")).startsWith("Oi, Marina!")
        assertThat(CoachLivreLabels.greeting(null)).startsWith("Oi! Me pergunta")
        assertThat(CoachLivreLabels.greeting("  ")).startsWith("Oi! Me pergunta")
    }

    private fun weekPlanFixture(): WeeklyPlan = WeeklyPlan(
        weekStart = LocalDate.of(2026, 12, 21),
        sessions = listOf(
            PlannedSession(
                date = LocalDate.of(2026, 12, 22),
                type = WorkoutType.EASY,
                title = "Fácil",
                durationMin = 120,
                rationale = "Base",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        ),
        weeklyMinutes = 120,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana base: volume controlado.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = LocalDate.of(2026, 12, 21),
    )

    @Test
    fun `anexo deterministico aparece uma vez sob a resposta persistida`() {
        setLivreContent(
            CoachLivreUiState(
                messages = listOf(
                    user("m1", CoachLivreQuickPrompts.EXPLAIN_WEEK, "2026-12-23T09:00:00"),
                    assistant("m2", "Semana base e consistente.", "2026-12-23T09:01:00"),
                ),
                answer = CoachLivreAnswerState.Done("Semana base e consistente.", emptyList(), false),
                attachment = CoachLivreAttachmentState.ReadyExplainWeek(plan = weekPlanFixture()),
            ),
        )

        compose.onNodeWithTag("coach-livre-attachment-explain").assertExists()
        compose.onAllNodesWithTag("coach-livre-attachment-explain").assertCountEquals(1)
        compose.onNodeWithText("Semana base: volume controlado.").assertExists()
        compose.onNodeWithText("120 min planejados na semana.").assertExists()
        // The live Done bubble is suppressed by the persisted ASSISTANT (CL-05 dedup).
        compose.onNodeWithText("Semana base e consistente.").assertExists()
    }

    @Test
    fun `anexo carregando aparece na linha ao vivo durante a geracao`() {
        setLivreContent(
            CoachLivreUiState(
                messages = listOf(
                    user("m1", CoachLivreQuickPrompts.LAST_RUN, "2026-12-23T09:00:00"),
                ),
                answer = CoachLivreAnswerState.Generating("Quase lá"),
                attachment = CoachLivreAttachmentState.Loading(CoachLivreAttachmentKind.LAST_RUN),
            ),
        )

        compose.onNodeWithTag("coach-livre-streaming").assertExists()
        compose.onNodeWithTag("coach-livre-attachment-loading").assertExists()
        compose.onNodeWithText("Lendo sua última corrida…").assertExists()
    }

    @Test
    fun `anexo vazio honesto nao finge dado e erro oferece retry do anexo`() {
        var attachmentRetries = 0
        val state = setLivreContent(
            CoachLivreUiState(
                messages = listOf(
                    user("m1", CoachLivreQuickPrompts.LAST_RUN, "2026-12-23T09:00:00"),
                ),
                answer = CoachLivreAnswerState.Done("Ainda sem corridas.", emptyList(), false),
                attachment = CoachLivreAttachmentState.Empty(
                    CoachLivreAttachmentKind.LAST_RUN,
                    "Nenhuma corrida registrada ainda.",
                ),
            ),
            onRetryAttachment = { attachmentRetries++ },
        )

        compose.onNodeWithTag("coach-livre-attachment-empty-copy").assertExists()
        compose.onNodeWithText("Nenhuma corrida registrada ainda.").assertExists()
        compose.onNodeWithTag("coach-run-analysis-card").assertDoesNotExist()

        state.value = CoachLivreUiState(
            messages = listOf(
                user("m1", CoachLivreQuickPrompts.LAST_RUN, "2026-12-23T09:00:00"),
            ),
            answer = CoachLivreAnswerState.Done("Ainda sem corridas.", emptyList(), false),
            attachment = CoachLivreAttachmentState.Error(
                CoachLivreAttachmentKind.LAST_RUN,
                "Não consegui carregar sua última corrida. Tenta de novo?",
            ),
        )
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-attachment-retry").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("coach-livre-attachment-retry").performClick()
        assertThat(attachmentRetries).isEqualTo(1)
    }

    @Test
    fun `cancelado nao renderiza anexo orfao`() {
        setLivreContent(
            CoachLivreUiState(
                messages = listOf(
                    user("m1", CoachLivreQuickPrompts.LAST_RUN, "2026-12-23T09:00:00"),
                ),
                answer = CoachLivreAnswerState.Cancelled,
                attachment = CoachLivreAttachmentState.ReadyExplainWeek(plan = weekPlanFixture()),
            ),
        )

        compose.onNodeWithTag("coach-livre-cancelled").assertExists()
        compose.onNodeWithTag("coach-livre-attachment-explain").assertDoesNotExist()
    }

    @Test
    fun `cabecalho e preparando sao neutros e ajuda explica os dois modos`() {
        setLivreContent(CoachLivreUiState())

        compose.onNodeWithText("Conversa livre").assertExists()
        compose.onNodeWithText("Coach no aparelho").assertDoesNotExist()
        assertThat(CoachLivreLabels.PREPARING).doesNotContain("aparelho")
        assertThat(CoachLivreLabels.EMPTY_HINT).doesNotContain("só neste aparelho")

        compose.onNodeWithTag("coach-chat-info").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-livre-how-it-works-sheet").assertExists()
        compose.onNodeWithText("No modo Preferir no aparelho, nada sai do aparelho.", substring = true)
            .assertExists()
        compose.onNodeWithText("retenção no provedor", substring = true).assertExists()
        compose.onNodeWithText("O Coach roda neste aparelho", substring = true).assertDoesNotExist()
    }

    @Test
    fun `matcher e copies do anexo seguem o contrato visual`() {
        assertThat(CoachLivreAttachmentCopy.loadingTitle(CoachLivreAttachmentKind.LAST_RUN))
            .isEqualTo("Lendo sua última corrida…")
        assertThat(CoachLivreAttachmentCopy.emptyCopy(CoachLivreAttachmentKind.APPLY_TODAY))
            .contains("Não encontrei uma prescrição para hoje")
        assertThat(CoachLivreAttachmentCopy.errorCopy(CoachLivreAttachmentKind.PROGRESS))
            .contains("carregar sua evolução")
        CoachLivreAttachmentKind.entries.forEach { kind ->
            assertThat(CoachLivreAttachmentCopy.loadingTitle(kind)).isNotBlank()
            assertThat(CoachLivreAttachmentCopy.emptyCopy(kind)).isNotBlank()
            assertThat(CoachLivreAttachmentCopy.errorCopy(kind)).isNotBlank()
        }
    }

    @Test
    fun `initialDraft preenche o composer sem enviar`() {
        val sent = mutableListOf<String>()
        var consumed = 0
        setLivreContent(
            CoachLivreUiState(),
            onSend = { sent += it },
            initialDraft = "Por que meu treino de hoje foi prescrito assim?",
            onInitialDraftConsumed = { consumed++ },
        )

        compose.onNodeWithTag("coach-livre-input")
            .assertTextContains("Por que meu treino de hoje foi prescrito assim?")
        compose.onNodeWithTag("coach-livre-send").assertIsEnabled()
        // Sem mensagem criada: a conversa continua vazia e nada foi enviado.
        compose.onNodeWithTag("coach-livre-empty").assertExists()
        assertThat(sent).isEmpty()
        assertThat(consumed).isEqualTo(1)
    }

    @Test
    fun `sem initialDraft o composer comeca vazio e nada e consumido`() {
        var consumed = 0
        setLivreContent(
            CoachLivreUiState(),
            onInitialDraftConsumed = { consumed++ },
        )

        compose.onNodeWithTag("coach-livre-send").assertIsNotEnabled()
        assertThat(consumed).isEqualTo(0)
    }
}
