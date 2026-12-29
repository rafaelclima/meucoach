package com.meucoach.app.ui.review

import com.meucoach.core.domain.review.WeeklyAdherence
import com.meucoach.core.domain.review.WeeklyQuality
import com.meucoach.core.domain.review.WeeklyReadiness
import com.meucoach.core.domain.review.WeeklyReview
import com.meucoach.core.domain.review.WeeklyReviewObservation
import com.meucoach.core.domain.review.WeeklyReviewObservationKind
import com.meucoach.core.domain.review.WeeklyReviewStatus
import com.meucoach.core.domain.review.WeeklySleep
import com.meucoach.core.domain.review.WeeklyVolume
import com.meucoach.core.domain.trends.WeeklyIntensity
import com.meucoach.core.model.DataConfidence
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.LocalDate

class WeeklyReviewFormatTest {
    private val weekStart = LocalDate.of(2026, 10, 19)
    private val weekEnd = LocalDate.of(2026, 10, 25)

    @Test
    fun `formats the closed week range`() {
        val review = review()

        assertThat(WeeklyReviewFormat.dateRange(review)).isEqualTo("Semana de 19/10 a 25/10")
        assertThat(WeeklyReviewFormat.weekRange(review.weekStart)).isEqualTo("19/10–25/10")
    }

    @Test
    fun `formats adherence as fact with evidence detail`() {
        val adherence = WeeklyAdherence(
            planned = 4,
            done = 2,
            verified = 1,
            manual = 1,
            legacy = 0,
            skipped = 2,
        )

        assertThat(WeeklyReviewFormat.adherenceHeadline(adherence)).isEqualTo("2 de 4 sessões concluídas")
        assertThat(WeeklyReviewFormat.adherencePercent(adherence)).isEqualTo("50%")
        assertThat(WeeklyReviewFormat.adherenceDetail(adherence))
            .isEqualTo("1 confirmadas por corrida · 1 sem registro · 2 puladas")
    }

    @Test
    fun `formats minutes without inventing a duration`() {
        assertThat(WeeklyReviewFormat.minutes(45)).isEqualTo("45 min")
        assertThat(WeeklyReviewFormat.minutes(120)).isEqualTo("2h")
        assertThat(WeeklyReviewFormat.minutes(451)).isEqualTo("7h31")
        assertThat(WeeklyReviewFormat.volume(null)).isEqualTo("—")
    }

    @Test
    fun `formats volume and health values with missing sides as dash`() {
        val volume = WeeklyVolume(plannedMin = 150, executedMin = 100, percentOfPlan = 67)
        assertThat(WeeklyReviewFormat.volume(volume.plannedMin)).isEqualTo("2h30")
        assertThat(WeeklyReviewFormat.volume(volume.executedMin)).isEqualTo("1h40")
        assertThat(WeeklyReviewFormat.volumePercent(volume)).isEqualTo("67%")

        val executedOnly = WeeklyVolume(plannedMin = null, executedMin = 30, percentOfPlan = null)
        assertThat(WeeklyReviewFormat.volume(executedOnly.plannedMin)).isEqualTo("—")
        assertThat(WeeklyReviewFormat.volumePercent(executedOnly)).isEqualTo("—")

        val readiness = WeeklyReadiness(measuredDays = 5, averageScore = 48, redDays = 3)
        assertThat(WeeklyReviewFormat.readinessValue(readiness)).isEqualTo("48")
        assertThat(WeeklyReviewFormat.readinessHint(readiness)).isEqualTo("5 de 7 dias")

        val sleep = WeeklySleep(measuredNights = 6, averageMinutes = 451, shortNights = 3)
        assertThat(WeeklyReviewFormat.sleepValue(sleep)).isEqualTo("7h31")
        assertThat(WeeklyReviewFormat.sleepHint(sleep)).isEqualTo("6 noites · 3 curtas")
    }

    @Test
    fun `writes every observation without technical ids`() {
        val review = review()
        val texts = WeeklyReviewObservationKind.entries.map { kind ->
            WeeklyReviewFormat.observationText(review, observation(kind))
        }

        assertThat(texts).allSatisfy { text ->
            assertThat(text).isNotBlank()
            assertThat(text).doesNotContain("R-")
            assertThat(text).doesNotContain("EV-")
        }
    }

    @Test
    fun `uses the week numbers in each observation`() {
        val review = review()

        assertThat(WeeklyReviewFormat.observationText(review, observation(WeeklyReviewObservationKind.ILLNESS_SIGNAL)))
            .contains("doença ou lesão")
        assertThat(WeeklyReviewFormat.observationText(review, observation(WeeklyReviewObservationKind.SHORT_SLEEP)))
            .contains("3 noites", "6h30")
        assertThat(WeeklyReviewFormat.observationText(review, observation(WeeklyReviewObservationKind.LOW_READINESS)))
            .contains("3 dias")
        assertThat(
            WeeklyReviewFormat.observationText(review, observation(WeeklyReviewObservationKind.ADHERENCE_PARTIAL)),
        )
            .contains("2 de 4")
        assertThat(
            WeeklyReviewFormat.observationText(review, observation(WeeklyReviewObservationKind.VOLUME_BELOW_PLAN)),
        )
            .contains("33% abaixo")
        assertThat(
            WeeklyReviewFormat.observationText(
                review(volume = WeeklyVolume(plannedMin = 100, executedMin = 110, percentOfPlan = 110)),
                observation(WeeklyReviewObservationKind.VOLUME_ABOVE_PLAN),
            ),
        ).contains("10% acima")
        assertThat(
            WeeklyReviewFormat.observationText(
                review,
                observation(WeeklyReviewObservationKind.INTENSITY_ABOVE_EASY_TARGET),
            ),
        ).contains("50%", "80%")
        assertThat(WeeklyReviewFormat.observationText(review, observation(WeeklyReviewObservationKind.NO_ALERTS)))
            .contains("Nenhum alerta")
    }

    @Test
    fun `reports none done without blaming the athlete`() {
        val review = review(
            adherence = WeeklyAdherence(planned = 3, done = 0, verified = 0, manual = 0, legacy = 0, skipped = 3),
        )

        val text = WeeklyReviewFormat.observationText(
            review,
            observation(WeeklyReviewObservationKind.ADHERENCE_NONE),
        )

        assertThat(text).isEqualTo("Nenhuma das 3 sessões planejadas foi concluída.")
    }

    @Test
    fun `keeps singular grammar for a single skipped session or short night`() {
        val adherence = WeeklyAdherence(
            planned = 3,
            done = 2,
            verified = 1,
            manual = 0,
            legacy = 1,
            skipped = 1,
        )

        assertThat(WeeklyReviewFormat.adherenceDetail(adherence))
            .isEqualTo("1 confirmadas por corrida · 1 não verificada · 1 pulada")
        assertThat(WeeklyReviewFormat.sleepHint(WeeklySleep(measuredNights = 6, averageMinutes = 451, shortNights = 1)))
            .isEqualTo("6 noites · 1 curta")

        val single = review(
            adherence = WeeklyAdherence(planned = 1, done = 0, verified = 0, manual = 0, legacy = 0, skipped = 1),
        )
        assertThat(
            WeeklyReviewFormat.observationText(single, observation(WeeklyReviewObservationKind.ADHERENCE_NONE)),
        ).isEqualTo("A única sessão planejada não foi concluída.")
        assertThat(
            WeeklyReviewFormat.observationText(
                review(sleep = WeeklySleep(measuredNights = 6, averageMinutes = 451, shortNights = 1)),
                observation(WeeklyReviewObservationKind.SHORT_SLEEP),
            ),
        ).contains("1 noite,", "abaixo de 6h30")
    }

    @Test
    fun `states an honest empty state`() {
        assertThat(WeeklyReviewFormat.emptyDescription())
            .isEqualTo(
                "Semana sem plano ou registro. Sem relógio, o tempo, as sessões concluídas, o maior tempo contínuo e o esforço já contam; ritmo e FC só aparecem quando houver uma fonte.",
            )
    }

    @Test
    fun `formats a kept quality without blame`() {
        assertThat(
            WeeklyReviewFormat.qualityLine(
                WeeklyQuality(planned = 1, kept = 1, downgraded = 0, firstDowngradeDetail = null),
            ),
        )
            .isEqualTo("Treino forte: 1 planejado, 1 mantida")
    }

    @Test
    fun `formats a downgraded quality with the day reason`() {
        assertThat(
            WeeklyReviewFormat.qualityLine(
                WeeklyQuality(planned = 1, kept = 0, downgraded = 1, firstDowngradeDetail = "check-in de hoje ausente"),
            ),
        ).isEqualTo("Treino forte: 1 planejado, 1 ajustado para fácil (check-in de hoje ausente)")
    }

    @Test
    fun `formats mixed qualities with plural grammar`() {
        assertThat(
            WeeklyReviewFormat.qualityLine(
                WeeklyQuality(planned = 2, kept = 1, downgraded = 1, firstDowngradeDetail = "ACWR 1,62 > 1,50"),
            ),
        ).isEqualTo("Treino forte: 2 planejados, 1 mantida, 1 ajustado para fácil (ACWR 1,62 > 1,50)")
    }

    @Test
    fun `describes extra training without inventing volume`() {
        assertThat(WeeklyReviewFormat.volumeExtra(28))
            .isEqualTo("Inclui 28 min de treino fora do plano — contou para o volume.")
        assertThat(WeeklyReviewFormat.volumeExtra(null)).isNull()
        assertThat(WeeklyReviewFormat.volumeExtra(0)).isNull()
    }

    @Test
    fun `describes low-impact walks outside the run volume`() {
        assertThat(WeeklyReviewFormat.volumeLowImpact(45))
            .isEqualTo("Inclui 45 min de caminhada de baixo impacto — fora do volume de corrida.")
        assertThat(WeeklyReviewFormat.volumeLowImpact(null)).isNull()
        assertThat(WeeklyReviewFormat.volumeLowImpact(0)).isNull()
    }

    @Test
    fun `never fabricates zero counts or percents when a section is absent`() {
        val missing = WeeklyReview(
            weekStart = weekStart,
            weekEnd = weekEnd,
            status = WeeklyReviewStatus.EMPTY_NO_DATA,
            adherence = null,
            volume = null,
            intensity = null,
            intensitySessions = 0,
            readiness = null,
            sleep = null,
            observations = emptyList(),
            ruleIds = emptyList(),
            evidenceIds = emptyList(),
            confidence = DataConfidence.LOW,
        )

        val sleepText = WeeklyReviewFormat.observationText(
            missing,
            observation(WeeklyReviewObservationKind.SHORT_SLEEP),
        )
        assertThat(sleepText).contains("Sono curto", "6h30").doesNotContain("0 noite")
        assertThat(sleepText).isEqualTo(
            "Sono curto, abaixo de 6h30. A recomendação é não aumentar o volume até o sono normalizar.",
        )

        val readinessText = WeeklyReviewFormat.observationText(
            missing,
            observation(WeeklyReviewObservationKind.LOW_READINESS),
        )
        assertThat(readinessText).contains("Prontidão baixa").doesNotContain("0 dia")
        assertThat(readinessText).isEqualTo("Prontidão baixa. A semana pediu mais recuperação.")

        val partialText = WeeklyReviewFormat.observationText(
            missing,
            observation(WeeklyReviewObservationKind.ADHERENCE_PARTIAL),
        )
        assertThat(partialText).contains("sessões planejadas").doesNotContain("0 de 0")
        assertThat(partialText).isEqualTo("Parte das sessões planejadas foi concluída.")

        val noneText = WeeklyReviewFormat.observationText(
            missing,
            observation(WeeklyReviewObservationKind.ADHERENCE_NONE),
        )
        assertThat(noneText).contains("Nenhuma das sessões planejadas").doesNotContain("0")
        assertThat(noneText).isEqualTo("Nenhuma das sessões planejadas foi concluída.")

        val belowText = WeeklyReviewFormat.observationText(
            missing,
            observation(WeeklyReviewObservationKind.VOLUME_BELOW_PLAN),
        )
        assertThat(belowText).isEqualTo("O volume ficou abaixo do planejado.")

        val aboveText = WeeklyReviewFormat.observationText(
            missing,
            observation(WeeklyReviewObservationKind.VOLUME_ABOVE_PLAN),
        )
        assertThat(aboveText).isEqualTo("O volume ficou acima do planejado.")

        val intensityText = WeeklyReviewFormat.observationText(
            missing,
            observation(WeeklyReviewObservationKind.INTENSITY_ABOVE_EASY_TARGET),
        )
        assertThat(intensityText).isEqualTo("O tempo fácil ficou abaixo dos 80% do total.")
    }

    @Test
    fun `keeps the no-alerts copy aligned with the three covered dimensions`() {
        val review = review()
        assertThat(WeeklyReviewFormat.observationText(review, observation(WeeklyReviewObservationKind.NO_ALERTS)))
            .isEqualTo("Nenhum alerta de recuperação, adesão ou intensidade nesta semana.")
    }

    @Test
    fun `writes the exact observation copy for every kind with data`() {
        val sample = review()

        assertThat(WeeklyReviewFormat.observationText(sample, observation(WeeklyReviewObservationKind.ILLNESS_SIGNAL)))
            .isEqualTo(
                "Um check-in registrou doença ou lesão. O app não inicia recuperação automática; " +
                    "procure avaliação se o sinal persistir.",
            )
        assertThat(WeeklyReviewFormat.observationText(sample, observation(WeeklyReviewObservationKind.SHORT_SLEEP)))
            .isEqualTo(
                "Sono curto em 3 noites, abaixo de 6h30. " +
                    "A recomendação é não aumentar o volume até o sono normalizar.",
            )
        assertThat(WeeklyReviewFormat.observationText(sample, observation(WeeklyReviewObservationKind.LOW_READINESS)))
            .isEqualTo("Prontidão baixa em 3 dias. A semana pediu mais recuperação.")
        assertThat(
            WeeklyReviewFormat.observationText(sample, observation(WeeklyReviewObservationKind.ADHERENCE_PARTIAL)),
        ).isEqualTo("2 de 4 sessões planejadas foram concluídas.")
        assertThat(
            WeeklyReviewFormat.observationText(sample, observation(WeeklyReviewObservationKind.ADHERENCE_NONE)),
        ).isEqualTo("Nenhuma das 4 sessões planejadas foi concluída.")
        assertThat(
            WeeklyReviewFormat.observationText(sample, observation(WeeklyReviewObservationKind.VOLUME_BELOW_PLAN)),
        ).isEqualTo("O volume ficou 33% abaixo do planejado.")
        assertThat(
            WeeklyReviewFormat.observationText(
                review(volume = WeeklyVolume(plannedMin = 100, executedMin = 110, percentOfPlan = 110)),
                observation(WeeklyReviewObservationKind.VOLUME_ABOVE_PLAN),
            ),
        ).isEqualTo("O volume ficou 10% acima do planejado.")
        assertThat(
            WeeklyReviewFormat.observationText(
                sample,
                observation(WeeklyReviewObservationKind.INTENSITY_ABOVE_EASY_TARGET),
            ),
        ).isEqualTo("O tempo fácil ficou em 50% do total, abaixo dos 80%.")
        assertThat(WeeklyReviewFormat.observationText(sample, observation(WeeklyReviewObservationKind.NO_ALERTS)))
            .isEqualTo("Nenhum alerta de recuperação, adesão ou intensidade nesta semana.")
    }

    @Test
    fun `writes exact singular observation copy for one night and one day`() {
        assertThat(
            WeeklyReviewFormat.observationText(
                review(sleep = WeeklySleep(measuredNights = 6, averageMinutes = 451, shortNights = 1)),
                observation(WeeklyReviewObservationKind.SHORT_SLEEP),
            ),
        ).isEqualTo(
            "Sono curto em 1 noite, abaixo de 6h30. " +
                "A recomendação é não aumentar o volume até o sono normalizar.",
        )
        assertThat(
            WeeklyReviewFormat.observationText(
                review(readiness = WeeklyReadiness(measuredDays = 5, averageScore = 48, redDays = 1)),
                observation(WeeklyReviewObservationKind.LOW_READINESS),
            ),
        ).isEqualTo("Prontidão baixa em 1 dia. A semana pediu mais recuperação.")
    }

    @Test
    fun `avoids fabricated zeros for zero-plan and zero-short-night sections`() {
        val noPlan = WeeklyAdherence(
            planned = 0,
            done = 0,
            verified = 0,
            manual = 0,
            legacy = 0,
            skipped = 0,
        )
        assertThat(WeeklyReviewFormat.adherencePercent(noPlan)).isNull()
        assertThat(
            WeeklyReviewFormat.observationText(
                review(adherence = noPlan),
                observation(WeeklyReviewObservationKind.ADHERENCE_NONE),
            ),
        ).isEqualTo("Nenhuma das sessões planejadas foi concluída.")

        val sleep = WeeklySleep(measuredNights = 7, averageMinutes = null, shortNights = 0)
        assertThat(WeeklyReviewFormat.sleepHint(sleep)).isEqualTo("7 noites")
        assertThat(WeeklyReviewFormat.sleepHint(sleep)).doesNotContain("curta")
        assertThat(WeeklyReviewFormat.sleepValue(sleep)).isEqualTo("—")

        val readiness = WeeklyReadiness(measuredDays = 5, averageScore = null, redDays = 0)
        assertThat(WeeklyReviewFormat.readinessValue(readiness)).isEqualTo("—")
        assertThat(WeeklyReviewFormat.readinessHint(readiness)).isEqualTo("5 de 7 dias")
    }

    private fun review(
        adherence: WeeklyAdherence = WeeklyAdherence(
            planned = 4,
            done = 2,
            verified = 1,
            manual = 1,
            legacy = 0,
            skipped = 2,
        ),
        volume: WeeklyVolume = WeeklyVolume(plannedMin = 150, executedMin = 100, percentOfPlan = 67),
        intensity: WeeklyIntensity = WeeklyIntensity(weekStart, easySec = 3_600, moderateSec = 1_800, hardSec = 1_800),
        readiness: WeeklyReadiness = WeeklyReadiness(measuredDays = 5, averageScore = 48, redDays = 3),
        sleep: WeeklySleep = WeeklySleep(measuredNights = 6, averageMinutes = 451, shortNights = 3),
    ) = WeeklyReview(
        weekStart = weekStart,
        weekEnd = weekEnd,
        status = WeeklyReviewStatus.AVAILABLE,
        adherence = adherence,
        volume = volume,
        intensity = intensity,
        intensitySessions = 4,
        readiness = readiness,
        sleep = sleep,
        observations = emptyList(),
        ruleIds = listOf("R-REVIEW-01"),
        evidenceIds = emptyList(),
        confidence = DataConfidence.MEDIUM,
    )

    private fun observation(kind: WeeklyReviewObservationKind) = WeeklyReviewObservation(
        kind = kind,
        ruleId = "R-REVIEW-01",
        evidenceIds = emptyList(),
        confidence = DataConfidence.MEDIUM,
    )
}
