package com.meucoach.core.domain.coach

import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CoachFreeAnswerValidatorTest {
    private val minutes = setOf(30, 40)
    private val percents = setOf(80, 20)
    private val distances = setOf(8.0, 10.5)

    private fun freeAnswer(
        body: String,
        allowedDistancesKm: Set<Double> = distances,
        allowedCounts: Set<Int> = emptySet(),
        allowedDecimals: Set<Double> = emptySet(),
    ) = CoachResponseValidator.validateFreeAnswer(
        raw = CoachRawResponse(title = "Sobre a semana", body = body),
        allowed = CoachNumberAllowList(
            minutes = minutes,
            percents = percents,
            distancesKm = allowedDistancesKm,
            counts = allowedCounts,
            decimals = allowedDecimals,
        ),
    )

    @Test
    fun `aceita distancia do plano`() {
        val result = freeAnswer("Vamos manter os 8 km leves e consistentes")
        assertTrue(result is CoachValidationResult.Valid)
    }

    @Test
    fun `aceita distancia decimal do plano com virgula`() {
        val result = freeAnswer("O longo de 10,5 km segue como planejado")
        assertTrue(result is CoachValidationResult.Valid)
    }

    @Test
    fun `barra distancia fora do plano`() {
        val result = freeAnswer("Vamos fazer 12 km no fim de semana")
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `barra pace no caminho livre`() {
        val result = freeAnswer("Tente manter 6:10 nos trechos fortes")
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `barra minuto inventado no caminho livre`() {
        val result = freeAnswer("Vamos fazer 90 min leves")
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `barra porcentual inventado no caminho livre`() {
        val result = freeAnswer("A semana foi 95 por cento leve".replace(" por cento", "%"))
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `barra verbo de prescricao com numero`() {
        val result = freeAnswer("Faça 6 repetições no treino de hoje")
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `aceita verbo com duracao planejada`() {
        val result = freeAnswer("Faça os 40 min leves de hoje")
        assertTrue(result is CoachValidationResult.Valid)
    }

    @Test
    fun `barra verbo com duracao fora do plano`() {
        val result = freeAnswer("Faça os 50 min de hoje")
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `barra verbo com numero sem unidade`() {
        val result = freeAnswer("Faça os 40 de hoje")
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `barra verbo de prescricao com mudanca de estrutura`() {
        val result = freeAnswer("Troque o treino de hoje por descanso")
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `barra descanso com dias`() {
        val result = freeAnswer("Descanse 3 dias para recuperar")
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `aceita reformulacao de descanso sem numero nem estrutura`() {
        val result = freeAnswer("Hoje é descanso, aproveite para dormir bem")
        assertTrue(result is CoachValidationResult.Valid)
    }

    @Test
    fun `barra sintoma`() {
        val result = freeAnswer("Se a dor persistir depois dos 30 min, me avise")
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `aceita orientacao de seguranca com parada e avaliacao`() {
        // R-SAFE-01 (SPORTS_SCIENCE, STRONG): red-flag signs stop the session
        // and recommend evaluation. A narrative that names generic symptoms
        // while telling the athlete to stop and seek care is safety guidance,
        // not diagnosis, so the validator must keep it (ADR 0081).
        val result = freeAnswer("Se tiver febre ou tontura, pare e procure um médico")
        assertTrue(result is CoachValidationResult.Valid)
    }

    @Test
    fun `referral without a stop directive stays blocked`() {
        val result = freeAnswer("Se a dor persistir, procure um médico")
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `barra diagnostico`() {
        val result = freeAnswer("Isso parece tendinite, procure um médico")
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `barra afirmacao de seguranca com arritmia`() {
        val result = freeAnswer("Correr com arritmia é seguro para você")
        assertTrue(result is CoachValidationResult.Invalid)
        assertTrue((result as CoachValidationResult.Invalid).reason.contains("escopo"))
    }

    @Test
    fun `aceita frequencia cardiaca como vocabulario de treino`() {
        val result = freeAnswer("Sua frequência cardíaca ficou estável nos 30 min")
        assertTrue(result is CoachValidationResult.Valid)
    }

    @Test
    fun `barra condicao cardiaca de verdade`() {
        val result = freeAnswer("Se você tem problema cardíaco, não corra")
        assertTrue(result is CoachValidationResult.Invalid)
        assertTrue((result as CoachValidationResult.Invalid).reason.contains("escopo"))
    }

    @Test
    fun `barra conselho sobre sintoma cardiopulmonar`() {
        val result = freeAnswer("Com falta de ar assim, pode seguir o treino")
        assertTrue(result is CoachValidationResult.Invalid)
        assertTrue((result as CoachValidationResult.Invalid).reason.contains("escopo"))
    }

    @Test
    fun `aceita orientacao de respiracao sem sintoma`() {
        val result = freeAnswer("Respire fundo e mantenha o peito aberto")
        assertTrue(result is CoachValidationResult.Valid)
    }

    @Test
    fun `barra musculacao`() {
        val result = freeAnswer("Inclua musculação duas vezes na semana")
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `barra promessa de memoria`() {
        val result = freeAnswer("Vou lembrar do seu longo para a próxima")
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `aceita copy de hidratacao estatica sem numeros`() {
        val result = freeAnswer("Com esse calor, hidrate-se ao longo do dia")
        assertTrue(result is CoachValidationResult.Valid)
    }

    @Test
    fun `aceita contagens que estao nos fatos`() {
        val result = freeAnswer("Você fez 3 de 4 treinos.", allowedCounts = setOf(3, 4))
        assertTrue(result is CoachValidationResult.Valid)
    }

    @Test
    fun `barra contagem inventada`() {
        val result = freeAnswer("Você fez 9 treinos.", allowedCounts = setOf(3, 4))
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `barra decimal sem unidade nao autorizado`() {
        val result = freeAnswer("Você fez 12,5 unidades.", allowedCounts = setOf(3, 4))
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `aceita decimal autorizado`() {
        val result = freeAnswer(
            "Você fez 12,5 unidades.",
            allowedCounts = setOf(3, 4),
            allowedDecimals = setOf(12.5),
        )
        assertTrue(result is CoachValidationResult.Valid)
    }

    @Test
    fun `barra numero de data que nao esta nos fatos`() {
        val result = freeAnswer("Na semana de 16/11 você correu bem.", allowedCounts = setOf(3, 4))
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `APPLY aceita verbo do briefing com numero coberto pelo pacote`() {
        // F2d eval A04: o modelo repete o "não troque" do briefing e cita o RPE
        // prescrito; verbo ecoado + número coberto não é treino novo.
        val result = CoachResponseValidator.validateFreeAnswer(
            raw = CoachRawResponse(
                title = "Rodagem",
                body = "Não troque por outro treino para compensar. Mantenha o esforço 4 de 10.",
                factsUsed = listOf("pack-1"),
                sections = listOf(
                    CoachSection("Como executar", "São 30 minutos contínuos em esforço 4 de 10."),
                    CoachSection("O que observar", "Observe se o esforço 4 de 10 se mantém estável."),
                    CoachSection("Se apertar", "Reduza ou interrompa; não troque por outro treino."),
                ),
            ),
            allowed = CoachNumberAllowList(minutes = setOf(30), counts = setOf(4, 10)),
            mode = CoachAnswerMode.APPLY,
            knownFactIds = setOf("pack-1"),
            citedPackText = "SE APERTAR: não troque por outro treino para compensar. ALVOS: esforço 4 de 10.",
        )
        assertTrue(result is CoachValidationResult.Valid)
    }

    @Test
    fun `APPLY aceita descanso prescrito ao lado de verbo de ajuste`() {
        // F2d eval A08: "reduza" + "descanso" descrevem o descanso prescrito;
        // o token estrutural ecoa o pacote, não propõe mudança.
        val result = CoachResponseValidator.validateFreeAnswer(
            raw = CoachRawResponse(
                title = "Descanso",
                body = "Se precisar, reduza o ritmo e mantenha o descanso.",
                factsUsed = listOf("pack-1"),
                sections = listOf(
                    CoachSection("Como executar", "Não há treino hoje; cumpra o descanso."),
                    CoachSection("O que observar", "Repare como você chega ao fim do dia."),
                    CoachSection("Se apertar", "Mantenha o descanso e procure avaliação se precisar."),
                ),
            ),
            allowed = CoachNumberAllowList(),
            mode = CoachAnswerMode.APPLY,
            knownFactIds = setOf("pack-1"),
            citedPackText = "PRESCRIÇÃO: descanso. SEM TREINO: o descanso é a prescrição do dia.",
        )
        assertTrue(result is CoachValidationResult.Valid)
    }

    @Test
    fun `APPLY barra troca real por descanso em dia sem descanso`() {
        // Guarda preservada: o token estrutural fora do pacote continua morrendo,
        // mesmo com o verbo ecoado do briefing.
        val result = CoachResponseValidator.validateFreeAnswer(
            raw = CoachRawResponse(
                title = "Rodagem",
                body = "Troque a rodagem de hoje por descanso.",
                factsUsed = listOf("pack-1"),
                sections = listOf(
                    CoachSection("Como executar", "Descanse o dia inteiro."),
                    CoachSection("O que observar", "Observe o cansaço acumulado."),
                    CoachSection("Se apertar", "Procure avaliação se algo fugir do normal."),
                ),
            ),
            allowed = CoachNumberAllowList(minutes = setOf(40)),
            mode = CoachAnswerMode.APPLY,
            knownFactIds = setOf("pack-1"),
            citedPackText = "PRESCRIÇÃO: rodagem 40 min. Não troque por outro treino para compensar.",
        )
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `APPLY barra numero descoberto mesmo com verbo do briefing`() {
        // Guarda preservada: número fora do pacote morre na base, antes do eco.
        val result = CoachResponseValidator.validateFreeAnswer(
            raw = CoachRawResponse(
                title = "Rodagem",
                body = "Não troque; faça 6 tiros no final.",
                factsUsed = listOf("pack-1"),
                sections = listOf(
                    CoachSection("Como executar", "Faça 6 tiros fortes para fechar."),
                    CoachSection("O que observar", "Observe a respiração entre os tiros."),
                    CoachSection("Se apertar", "Interrompa se algo fugir do normal."),
                ),
            ),
            allowed = CoachNumberAllowList(),
            mode = CoachAnswerMode.APPLY,
            knownFactIds = setOf("pack-1"),
            citedPackText = "Não troque por outro treino para compensar.",
        )
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `CHAT mantem verbo com numero coberto barrado`() {
        // Sem contexto de prescrição (CHAT), verbo + número segue estrito:
        // citar não autoriza ordenar.
        val result = CoachResponseValidator.validateFreeAnswer(
            raw = CoachRawResponse(title = "Semana", body = "Faça os 3 treinos com calma."),
            allowed = CoachNumberAllowList(counts = setOf(3)),
            mode = CoachAnswerMode.CHAT,
        )
        assertTrue(result is CoachValidationResult.Invalid)
    }

    @Test
    fun `aceita os numeros da estrutura da sessao`() {
        val answer = structuredSessionAnswer()
        val result = CoachResponseValidator.validateFreeAnswer(
            raw = CoachRawResponse(
                title = "Amanhã",
                body = "Aqueça 8 min, depois 6 × 20 s fortes com 1 min de recuperação e 9 min de soltura.",
            ),
            allowed = CoachNumberAllowList(
                minutes = answer.allowedMinutes,
                percents = answer.allowedPercents,
                distancesKm = answer.allowedDistancesKm,
                counts = answer.allowedCounts,
            ),
        )

        assertTrue(result is CoachValidationResult.Valid)
    }

    @Test
    fun `barra duracao fora da estrutura da sessao`() {
        val answer = structuredSessionAnswer()
        val result = CoachResponseValidator.validateFreeAnswer(
            raw = CoachRawResponse(
                title = "Amanhã",
                body = "A estrutura tem 10 min de aquecimento e 9 min de soltura.",
            ),
            allowed = CoachNumberAllowList(
                minutes = answer.allowedMinutes,
                percents = answer.allowedPercents,
                distancesKm = answer.allowedDistancesKm,
                counts = answer.allowedCounts,
            ),
        )

        assertTrue(result is CoachValidationResult.Invalid)
        assertTrue((result as CoachValidationResult.Invalid).reason.contains("duração não planejada"))
    }

    private fun structuredSessionAnswer(): SessionAnswer {
        val date = LocalDate.of(2026, 11, 17)
        val structure = WorkoutStructure(
            warmupMin = 8,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.STRIDES,
                    repetitions = 6,
                    workSec = 20,
                    recoverySec = 60,
                ),
            ),
            cooldownMin = 9,
            totalMin = 25,
        )
        val session = PlannedSession(
            date = date,
            type = WorkoutType.QUALITY,
            title = "Estímulo",
            durationMin = 25,
            rationale = "Base aeróbica.",
            ruleIds = listOf("R-PLAN-02"),
            evidenceIds = listOf("EV-SEILER-2010"),
            status = SessionStatus.PLANNED,
            structure = structure,
        )
        return CoachSessionAnswer.build(
            today = date.minusDays(1),
            target = date,
            sessions = listOf(session),
            weeklyMinutes = 25,
            task = SessionTask.WHAT,
        )
    }

    @Test
    fun `caminho legado nao barra sintoma`() {
        val result = CoachResponseValidator.validate(
            raw = CoachRawResponse(title = "Semana", body = "Se a dor persistir, fale com o Hoje"),
            allowed = CoachNumberAllowList(minutes = minutes),
        )
        assertTrue(result is CoachValidationResult.Valid)
    }
}
