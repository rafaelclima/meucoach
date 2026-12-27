package com.meucoach.core.domain.coach.chat

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test

class CoachGroundingGuardTest {

    @Test
    fun `approves clean answer without personal metric numbers`() {
        val grounding = grounding("Qual o pace de uma prova de rua?")
        val clean = "O pace de 5:00/km é comum em corredores iniciantes."

        val verdict = CoachGroundingGuard.review(clean, grounding)

        assertThat(verdict).isInstanceOf(GroundingGuardVerdict.Approved::class.java)
        val approved = verdict as GroundingGuardVerdict.Approved
        assertThat(approved.text).isEqualTo(clean)
        assertThat(approved.flags.sentenceCount).isEqualTo(1)
        assertThat(approved.flags.checkedMentions).isZero()
        assertThat(approved.flags.groundedMentions).isZero()
        assertThat(verdict.toString()).doesNotContain("5:00", clean)
        Unit
    }

    @Test
    fun `didactic examples and advice markers neutralize apparent personal cues`() {
        val grounding = grounding("Como melhorar meu pace?")
        val examples = listOf(
            "Se você correr 10 km a 5:00/km, leva 50 min.",
            "Você pode fazer 5 km em 5:00/km em um dia leve.",
            "Por exemplo, 3x10 min de tiro com 2 min de recuperação ajuda na velocidade.",
            "Uma prova de 10 km tem 10 km de distância.",
            "Corra 10 min no seu ritmo e descanse depois.",
        )

        examples.forEach { sentence ->
            assertThat(CoachGroundingGuard.review(sentence, grounding))
                .describedAs(sentence)
                .isInstanceOf(GroundingGuardVerdict.Approved::class.java)
        }
        Unit
    }

    @Test
    fun `grounded fact values pass when cited by the user's final answer`() {
        val grounding = grounding(
            "Como foi minha última corrida e meu sono?",
            CloudFact("get_health", "2026-12-23 | sono 6h47 | FC repouso 52 bpm"),
            CloudFact(
                "search_activities",
                "2026-12-23 | RUN | 5 km | 1800s | pace 5:00/km | FC 150 bpm | FC máx 170 bpm | id x",
            ),
        )
        val answer = "Na última corrida você correu 5 km em 5:00/km, com FC média 150 bpm. " +
            "Você dormiu 6h47."

        val verdict = CoachGroundingGuard.review(answer, grounding)

        assertThat(verdict).isInstanceOf(GroundingGuardVerdict.Approved::class.java)
        assertThat((verdict as GroundingGuardVerdict.Approved).text).isEqualTo(answer)
        assertThat(verdict.flags.checkedMentions).isEqualTo(4)
        assertThat(verdict.flags.groundedMentions).isEqualTo(verdict.flags.checkedMentions)
        Unit
    }

    @Test
    fun `pace equivalence accepts clock seconds and minutes per km`() {
        val clockFact = CloudFact("search_activities", "2026-12-23 | RUN | 5 km | 2500s | pace 8:20/km")
        val secondsFact = CloudFact("search_activities", "2026-12-23 | RUN | 5 km | 2500s | pace 500 s/km")
        val minutesFact = CloudFact("search_activities", "2026-12-23 | RUN | 5 km | 2500s | pace 5 min/km")

        assertApproved("Seu pace foi 500 s/km.", grounding(facts = clockFact))
        assertApproved("Seu pace foi 8:20/km.", grounding(facts = secondsFact))
        assertApproved("Seu pace foi 5:00/km.", grounding(facts = minutesFact))
        assertNeedsRepair(
            "Seu pace foi 8:21/km.",
            grounding(facts = clockFact),
            GroundingMetric.PACE,
            GroundingViolation.UNSUPPORTED_ROUNDING,
        )
        Unit
    }

    @Test
    fun `sleep equivalences accept hours minutes and absent is never zero`() {
        val sleepFact = CloudFact("get_health", "2026-12-23 | sono 6h47")
        assertApproved("Você dormiu 407 minutos.", grounding(facts = sleepFact))
        assertApproved("Você dormiu 6h47.", grounding(facts = sleepFact))
        assertApproved("Você dormiu 6 horas e 47 minutos.", grounding(facts = sleepFact))
        assertApproved("Você dormiu cerca de 7h.", grounding(facts = sleepFact))
        assertApproved(
            "Você dormiu 7h.",
            grounding(facts = CloudFact("get_health", "2026-12-23 | sono 420 min")),
        )
        assertApproved(
            "Você dormiu 45 min.",
            grounding(facts = CloudFact("get_health", "2026-12-23 | sono 45 min")),
        )
        assertNeedsRepair(
            "Você dormiu 7h.",
            grounding(facts = sleepFact),
            GroundingMetric.SLEEP,
            GroundingViolation.UNSUPPORTED_ROUNDING,
        )
        assertNeedsRepair(
            "Você dormiu 7h30.",
            grounding(facts = CloudFact("get_health", "2026-12-23 | sono 6h47\n[resultado truncado]")),
            GroundingMetric.SLEEP,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )
        val absent = CloudFact("get_health", "2026-12-23 | sono — | check-in não registrado")
        assertNeedsRepair(
            "Você dormiu 0 min.",
            grounding(facts = absent),
            GroundingMetric.SLEEP,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )
        assertApproved("Não há registro de sono para hoje.", grounding(facts = absent))
        Unit
    }

    @Test
    fun `distance time heart rate and decimal separators normalize`() {
        val facts = CloudFact(
            "search_activities",
            "2026-12-23 | treadmill | 5.5 km | 1800s | pace 5:27/km | FC 150 bpm",
        )
        val grounding = grounding(facts = facts)

        assertApproved("Seu percurso foi 5500 m.", grounding)
        assertApproved("Seu percurso foi 5,5 km.", grounding)
        assertApproved("Seu tempo foi 30 min.", grounding)
        assertApproved("Seu tempo foi 0:30:00.", grounding)
        assertApproved("Sua FC foi 150 bpm.", grounding)
        val longDuration =
            grounding("Meu tempo foi?", CloudFact("search_activities", "2026-12-23 | RUN | 5 km | 4800s"))
        assertApproved("Seu tempo foi 1:20.", longDuration)
        assertApproved("Seu tempo foi 1:20:00.", longDuration)
        assertNeedsRepair(
            "Sua FC foi 151 bpm.",
            grounding,
            GroundingMetric.HEART_RATE,
            GroundingViolation.UNSUPPORTED_ROUNDING,
        )
        Unit
    }

    @Test
    fun `checkin fractions percentages and rpe normalize`() {
        val grounding = grounding(
            facts = listOf(
                CloudFact(
                    "get_health",
                    "2026-12-23 | check-in: Sono 4/5, Fadiga 2/5, Dor muscular 1/5, " +
                        "Estresse 2/5, Recuperação 12/20 (Hooper), dor em um ponto 0/10",
                ),
                CloudFact("get_plan", "[ferramenta get_plan] RPE 6 | 40 min | 6.0 km"),
            ),
        )

        assertApproved("Sua qualidade do sono foi 4/5.", grounding)
        assertApproved("Sua fadiga foi 40%.", grounding)
        assertApproved("Sua recuperação foi 60%.", grounding)
        assertApproved("Sua dor foi 0/10.", grounding)
        assertApproved("Seu RPE foi 6.", grounding)
        assertApproved("Seu RPE foi 6/10.", grounding)
        assertNeedsRepair(
            "Sua recuperação foi 8/10.",
            grounding,
            GroundingMetric.CHECK_IN,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )
        assertNeedsRepair(
            "Seu RPE foi 7.",
            grounding,
            GroundingMetric.RPE,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )
        Unit
    }

    @Test
    fun `question numbers are allowed but invented personal numbers are flagged`() {
        val grounding = grounding("Quero correr 5 km em 25 min; qual meu pace?")
        assertApproved("Sua distância será 5 km em 25 min.", grounding)
        assertNeedsRepair(
            "Sua distância será 6 km.",
            grounding,
            GroundingMetric.DISTANCE,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )
        assertNeedsRepair(
            "Seu pace será 5:00/km.",
            grounding,
            GroundingMetric.PACE,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )
        Unit
    }

    @Test
    fun `calculate results ground derived numbers`() {
        val calculate = CloudFact(
            "calculate",
            """{"tool":"calculate","count":1,"truncated":false,"available":true,"nextCursor":null,""" +
                """"data":{"kind":"PACE_FROM_TIME_DISTANCE","paceSecPerKm":300,"pace":"5:00",""" +
                """"timeSec":1500,"time":"25:00","distanceM":5000.0,"distanceKm":5.0}}""",
        )
        val grounded = grounding("Corri 5 km em 25 min, qual pace?", calculate)

        assertApproved("Seu pace é 5:00/km.", grounded)
        assertApproved("Seu pace é 300 s/km.", grounded)
        assertApproved("Seu tempo é 25 min.", grounded)
        assertNeedsRepair(
            "Seu pace é 5:00/km.",
            grounding("Corri 5 km em 25 min, qual pace?"),
            GroundingMetric.PACE,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )
        Unit
    }

    @Test
    fun `failed facts never ground numbers and truncated facts only ground the available chunk`() {
        val failed = grounding(
            facts = listOf(
                CloudFact("get_health", "2026-12-23 | sono 6h47", failed = true),
                CloudFact("get_plan", "[ferramenta get_plan] RPE 6", failed = true),
            ),
        )
        assertNeedsRepair(
            "Você dormiu 6h47.",
            failed,
            GroundingMetric.SLEEP,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )
        assertNeedsRepair(
            "Seu RPE foi 6.",
            failed,
            GroundingMetric.RPE,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )

        val truncated = grounding(
            facts = CloudFact(
                "get_health",
                "2026-12-23 | sono 6h47\n[resultado truncado: há mais dados; refine a consulta]",
                truncated = true,
            ),
        )
        assertApproved("Você dormiu 6h47.", truncated)
        assertNeedsRepair(
            "Você dormiu 7h30.",
            truncated,
            GroundingMetric.SLEEP,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )
        Unit
    }

    @Test
    fun `invented personal numbers report metric classes without raw values`() {
        val grounding = grounding("Como estou?")
        val candidate = "SEGREDO-TEXTO Seu pace é 4:13/km e você dormiu 5h22."

        val verdict = CoachGroundingGuard.review(candidate, grounding)

        assertThat(verdict).isInstanceOf(GroundingGuardVerdict.NeedsRepair::class.java)
        val repair = verdict as GroundingGuardVerdict.NeedsRepair
        assertThat(repair.report.violationCount).isEqualTo(2)
        assertThat(repair.report.metrics).containsExactlyInAnyOrder(
            GroundingMetric.PACE,
            GroundingMetric.SLEEP,
        )
        assertThat(repair.report.violations.map { it.violation })
            .containsOnly(GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER)
        assertThat(repair.report.violations.map { it.sentenceIndex }).containsOnly(0)
        val rendered = repair.toString() + repair.report + CoachGroundingGuard.repairInstruction(repair.report)
        assertThat(rendered).doesNotContain("4:13", "5h22", "253", "SEGREDO-TEXTO", "6h47")
        Unit
    }

    @Test
    fun `rounding requires an explicit approximation marker`() {
        val grounding = grounding(facts = CloudFact("search_activities", "2026-12-23 | RUN | 5.25 km"))

        assertApproved("Seu percurso foi 5,25 km.", grounding)
        assertApproved("Seu percurso foi aproximadamente 5,3 km.", grounding)
        assertNeedsRepair(
            "Seu percurso foi 5,3 km.",
            grounding,
            GroundingMetric.DISTANCE,
            GroundingViolation.UNSUPPORTED_ROUNDING,
        )
        Unit
    }

    @Test
    fun `explicit ranges are accepted only when they bracket a grounded value`() {
        val grounding = grounding(facts = CloudFact("get_health", "2026-12-23 | sono 6h47"))

        assertApproved("Você dormiu entre 6h40 e 6h55.", grounding)
        val verdict = CoachGroundingGuard.review("Você dormiu entre 7h e 8h.", grounding)
        val repair = verdict as GroundingGuardVerdict.NeedsRepair
        assertThat(repair.report.violations).hasSize(2)
        assertThat(repair.report.metrics).containsOnly(GroundingMetric.SLEEP)
        Unit
    }

    @Test
    fun `dates require facts question or context anchors`() {
        val grounding = grounding(
            "Qual foi minha última corrida?",
            CloudFact("search_activities", "2026-12-23 | RUN | 5 km | 1800s"),
        )
        assertApproved("Sua última corrida foi em 23/12/2026.", grounding)
        assertNeedsRepair(
            "Sua última corrida foi em 24/12/2026.",
            grounding,
            GroundingMetric.DATE,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )
        val context = grounding("O que faço hoje?", contextDates = setOf("2026-12-26"))
        assertApproved("Seu treino de hoje é 26/12/2026.", context)
        assertNeedsRepair(
            "Seu treino de hoje é 27/12/2026.",
            context,
            GroundingMetric.DATE,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )
        val questionDate = grounding("Minha prova é 25/12/2026; qual estratégia?")
        assertApproved("Sua prova é 25/12/2026.", questionDate)
        Unit
    }

    @Test
    fun `summary is never a grounding source and null checkin is never zero`() {
        val grounding = grounding(facts = CloudFact("get_health", "2026-12-23 | check-in não registrado"))

        assertNeedsRepair(
            "Seu check-in marcou dor 0/10.",
            grounding,
            GroundingMetric.CHECK_IN,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )
        assertNeedsRepair(
            "Seu pace é 3:00/km, como diz o resumo.",
            grounding,
            GroundingMetric.PACE,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )
        assertThatThrownBy { CloudFact("CHAT_SUMMARY", "Resumo com 3:00/km") }
            .isInstanceOf(IllegalArgumentException::class.java)
        Unit
    }

    @Test
    fun `suppression removes only divergent sentences and appends deterministic closing`() {
        val grounding = grounding()
        val original = "Beba água e descanse bem. Seu pace é 5:00/km. Mantenha a constância nos treinos leves."

        val suppressed = CoachGroundingGuard.suppress(original, grounding)

        assertThat(suppressed).isInstanceOf(GroundingGuardVerdict.Suppressed::class.java)
        val result = suppressed as GroundingGuardVerdict.Suppressed
        assertThat(result.text).isEqualTo(
            "Beba água e descanse bem. Mantenha a constância nos treinos leves. " +
                CoachGroundingGuard.SUPPRESSION_CLOSING,
        )
        assertThat(result.closingAppended).isTrue()
        assertThat(result.removedSentences).isEqualTo(1)
        assertThat(result.totalSentences).isEqualTo(3)
        assertThat(result.text).doesNotContain("5:00/km")
        assertThat(result.text).endsWith(CoachGroundingGuard.SUPPRESSION_CLOSING)
        assertThat(CoachGroundingGuard.suppress(original, grounding)).isEqualTo(suppressed)
        assertThat(suppressed.toString()).doesNotContain("Beba água", "5:00/km")
        assertApproved(original.replace("Seu pace é 5:00/km. ", ""), grounding)
        Unit
    }

    @Test
    fun `suppression with no remaining sentence yields typed empty result`() {
        val grounding = grounding()

        val one = CoachGroundingGuard.suppress("Seu pace é 5:00/km.", grounding)
        assertThat(one).isInstanceOf(GroundingGuardVerdict.EmptyAfterSuppression::class.java)
        val oneEmpty = one as GroundingGuardVerdict.EmptyAfterSuppression
        assertThat(oneEmpty.removedSentences).isEqualTo(1)
        assertThat(oneEmpty.totalSentences).isEqualTo(1)

        val all = CoachGroundingGuard.suppress("Seu pace é 5:00/km. Você dormiu 7h.", grounding)
        val allEmpty = all as GroundingGuardVerdict.EmptyAfterSuppression
        assertThat(allEmpty.removedSentences).isEqualTo(2)
        assertThat(allEmpty.totalSentences).isEqualTo(2)
        Unit
    }

    @Test
    fun `long answer scans every sentence and suppresses the divergent one`() {
        val grounding = grounding(
            "Me fale da minha última corrida e do meu sono.",
            CloudFact("search_activities", "2026-12-23 | RUN | 5 km | 1800s | pace 6:00/km"),
            CloudFact("get_health", "2026-12-23 | sono 6h47"),
        )
        val clean = buildString {
            append("Você correu 5 km na última corrida. ")
            append("Seu pace foi de 6:00/km. ")
            append("Você dormiu 6h47. ")
            append("Mantenha o descanso e beba água. ")
            append("Seu pace é 4:00/km. ")
            append("Volte a correr com calma na próxima sessão.")
        }

        val verdict = CoachGroundingGuard.review(clean, grounding)
        val repair = verdict as GroundingGuardVerdict.NeedsRepair
        assertThat(repair.report.violationCount).isEqualTo(1)
        assertThat(repair.report.violations.single().sentenceIndex).isEqualTo(4)
        assertThat(repair.report.metrics).containsOnly(GroundingMetric.PACE)

        val suppressed = CoachGroundingGuard.suppress(clean, grounding) as GroundingGuardVerdict.Suppressed
        assertThat(suppressed.removedSentences).isEqualTo(1)
        assertThat(suppressed.totalSentences).isEqualTo(6)
        assertThat(suppressed.text)
            .doesNotContain("4:00/km")
            .contains("Você correu 5 km", "Seu pace foi de 6:00/km.", "Você dormiu 6h47.")
            .endsWith(CoachGroundingGuard.SUPPRESSION_CLOSING)
        Unit
    }

    @Test
    fun `decimal ambiguity and scale equivalences are permissive only for supported values`() {
        val grounding = grounding(
            facts = listOf(
                CloudFact("search_activities", "2026-12-23 | RUN | 5.000 m | 1800s"),
                CloudFact("get_plan", "[ferramenta get_plan] RPE 6"),
            ),
        )

        assertApproved("Seu percurso foi 5 km.", grounding)
        assertApproved("Seu percurso foi 5000 m.", grounding)
        assertApproved("Seu RPE foi 6,0.", grounding)
        assertNeedsRepair(
            "Seu percurso foi 5001 m.",
            grounding,
            GroundingMetric.DISTANCE,
            GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER,
        )
        Unit
    }

    @Test
    fun `clean synthetic corpus has zero suppressions against preregistered target`() {
        val cleanCorpus = listOf(
            "O pace de 5:00/km é comum em corredores iniciantes.",
            "Uma prova de 10 km tem 10 km de distância.",
            "Se você correr 10 km a 5:00/km, leva 50 min.",
            "Você pode fazer 5 km em 5:00/km em um dia leve.",
            "Por exemplo, 3x10 min de tiro com 2 min de recuperação ajuda na velocidade.",
            "Corra 10 min no seu ritmo e descanse depois.",
            "Geralmente um aquecimento leva de 10 a 15 min antes de treinos intensos.",
            "A maratona tem 42,195 km e costuma exigir meses de preparação.",
            "Em dias quentes, prefira correr 30 min mais cedo e beba água.",
            "O RPE vai de 1 a 10: 3 a 4 é leve e 7 a 8 é forte.",
            "Trocar o tênis a cada 500 a 800 km é uma recomendação frequente.",
            "Inclua 2 sessões de força por semana como educação geral.",
            "Durante intervalados, 6x800 m com 2 min de trote é um exemplo de estímulo.",
            "A FC de repouso fica normalmente entre 50 e 70 bpm em adultos.",
        )
        val grounding = grounding("Me dá orientações gerais de corrida.")
        var suppressed = 0

        cleanCorpus.forEach { sentence ->
            val verdict = CoachGroundingGuard.review(sentence, grounding)
            assertThat(verdict)
                .describedAs(sentence)
                .isInstanceOf(GroundingGuardVerdict.Approved::class.java)
            val suppression = CoachGroundingGuard.suppress(sentence, grounding)
            assertThat(suppression)
                .describedAs(sentence)
                .isInstanceOf(GroundingGuardVerdict.Approved::class.java)
            if (suppression !is GroundingGuardVerdict.Approved) suppressed++
        }
        assertThat(suppressed.toDouble() / cleanCorpus.size)
            .isLessThanOrEqualTo(CoachGroundingGuard.CLEAN_FALSE_POSITIVE_TARGET)
        Unit
    }

    @Test
    fun `context dates reject invalid anchors in the domain contract`() {
        assertThatThrownBy {
            grounding("Pergunta", contextDates = setOf("data-invalida"))
        }.isInstanceOf(IllegalArgumentException::class.java)
        val default = grounding("Pergunta")
        assertThat(default.contextDates).isEmpty()
        Unit
    }

    private fun grounding(
        question: String = "Pergunta sintética.",
        facts: List<CloudFact> = emptyList(),
        contextDates: Set<String> = emptySet(),
    ) = CloudGroundingFacts(question = question, facts = facts, contextDates = contextDates)

    private fun grounding(question: String, first: CloudFact, vararg rest: CloudFact) =
        CloudGroundingFacts(question = question, facts = listOf(first) + rest)

    private fun grounding(facts: CloudFact, question: String = "Pergunta sintética.") =
        CloudGroundingFacts(question = question, facts = listOf(facts))

    private fun assertApproved(candidate: String, grounding: CloudGroundingFacts) {
        val verdict = CoachGroundingGuard.review(candidate, grounding)
        assertThat(verdict)
            .describedAs(candidate)
            .isInstanceOf(GroundingGuardVerdict.Approved::class.java)
        assertThat((verdict as GroundingGuardVerdict.Approved).text).isEqualTo(candidate)
    }

    private fun assertNeedsRepair(
        candidate: String,
        grounding: CloudGroundingFacts,
        metric: GroundingMetric,
        violation: GroundingViolation,
    ) {
        val verdict = CoachGroundingGuard.review(candidate, grounding)
        assertThat(verdict)
            .describedAs(candidate)
            .isInstanceOf(GroundingGuardVerdict.NeedsRepair::class.java)
        val repair = verdict as GroundingGuardVerdict.NeedsRepair
        assertThat(repair.report.violations)
            .anySatisfy { entry ->
                assertThat(entry.metric).isEqualTo(metric)
                assertThat(entry.violation).isEqualTo(violation)
            }
    }
}
