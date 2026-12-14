package com.meucoach.core.domain.coach

import com.meucoach.core.domain.briefing.SessionBriefingEngine
import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Pace
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

class CoachApplyWorkoutPackBuilderTest {
    private val date = LocalDate.of(2026, 12, 1)

    @Test
    fun `pack carries stable identity, source label and training sensitivity`() {
        val pack = CoachApplyWorkoutPackBuilder.build(briefing())

        assertThat(pack.id).isEqualTo("prescription:2026-12-01:session-briefing-v2")
        assertThat(pack.kind).isEqualTo(CoachFactKind.DAILY_PRESCRIPTION)
        assertThat(pack.sensitivity).isEqualTo(CoachFactSensitivity.TRAINING)
        assertThat(pack.sourceLabel).isEqualTo("Treino de terça")
        assertThat(pack.text).isNotBlank()
    }

    @Test
    fun `every number printed is in the allow list`() {
        val pack = CoachApplyWorkoutPackBuilder.build(briefing(), reference())

        assertAllNumbersListed(pack)
        assertThat(pack.numbers.minutes).contains(10, 40, 30)
        assertThat(pack.numbers.distancesKm).contains(4.8)
        assertThat(pack.numbers.paces).contains(360, 375, 390)
        assertThat(pack.numbers.heartRates).contains(140, 160, 152)
        assertThat(pack.numbers.counts).contains(5, 6)
    }

    @Test
    fun `start phase drops pace and reference and uses walk-run framing`() {
        val stage = CoachStageContext(com.meucoach.core.model.TrainingStage.START_TO_RUN, startToRunWeek = 1)
        val startBriefing = briefing(
            type = WorkoutType.EASY,
            targets = PrescriptionTargets(rpe = 4, primary = TargetKind.RPE),
        )

        val pack = CoachApplyWorkoutPackBuilder.build(
            startBriefing,
            reference(workoutType = WorkoutType.EASY),
            stage,
        )

        assertThat(pack.id).endsWith(":start:1")
        assertThat(pack.text).contains("FASE ATUAL: Começo", "caminhada-corrida", "esforço percebido 4/10")
        assertThat(pack.text).doesNotContain("REFERÊNCIA", "pace médio", "FC média", "ritmo entre")
        assertThat(pack.numbers.paces).isEmpty()
        assertThat(pack.numbers.heartRates).isEmpty()
        assertAllNumbersListed(pack)
    }

    @Test
    fun `pack copies targets and labels them as targets`() {
        val text = CoachApplyWorkoutPackBuilder.build(briefing()).text

        assertThat(text).contains("ALVOS:")
        assertThat(text).contains("ritmo entre 6:00 e 6:30 por km")
        assertThat(text).contains("FC 140–160 bpm")
        assertThat(text).contains("esforço percebido 6/10")
    }

    @Test
    fun `pack lists the prescribed structure in order`() {
        val text = CoachApplyWorkoutPackBuilder.build(briefing()).text

        assertThat(text).contains("ESTRUTURA (executar nesta ordem):")
        assertThat(text.indexOf("Aqueça 10 min")).isLessThan(text.indexOf("Faça 5 × 3 min"))
        assertThat(text.indexOf("Faça 5 × 3 min")).isLessThan(text.indexOf("Termine com 5 min"))
    }

    @Test
    fun `pack has no calendar digits, GPS, name, raw file or samples`() {
        val text = CoachApplyWorkoutPackBuilder.build(briefing(), reference()).text

        assertThat(text).doesNotMatch("""\d{4}-\d{2}-\d{2}""")
        assertThat(text).doesNotMatch("""\b\d{2}/\d{2}(/\d{2,4})?\b""")
        assertThat(text.lowercase()).doesNotContain(
            "latitude",
            "longitude",
            "gps",
            "arquivo",
            "device",
            "rafael",
            "samples",
            "amostra",
        )
    }

    @Test
    fun `rest day states there is no workout and carries no reference`() {
        val pack = CoachApplyWorkoutPackBuilder.build(
            briefing(
                type = WorkoutType.REST,
                durationMin = null,
                targets = PrescriptionTargets(primary = TargetKind.RPE),
            ),
            reference(workoutType = WorkoutType.REST),
        )

        assertThat(pack.text).contains("SEM TREINO")
        assertThat(pack.text).doesNotContain("ALVOS:")
        assertThat(pack.text).doesNotContain("ESTRUTURA")
        assertThat(pack.text).doesNotContain("REFERÊNCIA")
        assertThat(pack.sourceLabel).isEqualTo("Descanso de terça")
        assertAllNumbersListed(pack)
    }

    @Test
    fun `reference from another workout type is ignored`() {
        val qualityPack = CoachApplyWorkoutPackBuilder.build(
            briefing(type = WorkoutType.QUALITY),
            reference(workoutType = WorkoutType.EASY),
        )
        val withoutReference = CoachApplyWorkoutPackBuilder.build(briefing(type = WorkoutType.QUALITY))

        assertThat(qualityPack.text).doesNotContain("REFERÊNCIA")
        assertThat(qualityPack).isEqualTo(withoutReference)
    }

    @Test
    fun `same type reference carries executed pace and heart rate`() {
        val text = CoachApplyWorkoutPackBuilder.build(
            briefing(type = WorkoutType.QUALITY),
            reference(workoutType = WorkoutType.QUALITY),
        ).text

        assertThat(text).contains("REFERÊNCIA (ÚLTIMA CORRIDA DO MESMO TIPO): terça")
        assertThat(text).contains("4,8 km")
        assertThat(text).contains("30 min")
        assertThat(text).contains("pace médio 6:15/km")
        assertThat(text).contains("FC média 152 bpm")
        assertThat(text).contains("RPE 5")
    }

    @Test
    fun `absence of a reference is declared`() {
        val text = CoachApplyWorkoutPackBuilder.build(briefing(type = WorkoutType.QUALITY)).text

        assertThat(text).contains("sem referência recente do mesmo tipo")
    }

    @Test
    fun `building twice yields the same stable facts`() {
        val pack = CoachApplyWorkoutPackBuilder.build(briefing(), reference())
        val again = CoachApplyWorkoutPackBuilder.build(briefing(), reference())

        assertThat(again).isEqualTo(pack)
    }

    private fun briefing(
        type: WorkoutType = WorkoutType.QUALITY,
        durationMin: Int? = 40,
        targets: PrescriptionTargets = targets(),
    ) = requireNotNull(
        SessionBriefingEngine().brief(
            DailyPrescription(
                date = date,
                plannedSessionId = "plan-$date",
                plannedType = type,
                plannedTitle = "Intervalado",
                plannedDurationMin = durationMin,
                prescribedType = type,
                title = if (type == WorkoutType.REST) "Descanso" else "Intervalado",
                prescribedDurationMin = durationMin,
                targets = targets,
                adjustment = PrescriptionAdjustment.KEEP,
                rationale = "Plano mantido: Intervalado, 40 min.",
                ruleIds = listOf("R-PRESC-01"),
                evidenceIds = listOf("EV-DANIELS-2014"),
                confidence = DataConfidence.MEDIUM,
                engineVersion = "daily-prescription-v10",
                inputsHash = "inputs-hash",
                structure = if (type == WorkoutType.REST) null else structure(totalMin = requireNotNull(durationMin)),
            ),
            SessionStatus.PLANNED,
        ),
    )

    private fun targets() = PrescriptionTargets(
        pace = PaceTarget(
            fast = Pace.fromSecondsPerKm(360),
            slow = Pace.fromSecondsPerKm(390),
        ),
        heartRate = HeartRateTarget(minBpm = 140, maxBpm = 160),
        distanceKm = 4.8,
        rpe = 6,
        primary = TargetKind.PACE,
    )

    private fun structure(totalMin: Int) = WorkoutStructure(
        warmupMin = 10,
        blocks = listOf(
            WorkoutBlock(
                kind = BlockKind.WORK,
                repetitions = 5,
                workSec = 180,
                recoverySec = 120,
                target = "I",
            ),
        ),
        cooldownMin = 5,
        totalMin = totalMin,
    )

    private fun reference(workoutType: WorkoutType = WorkoutType.QUALITY) = CoachApplyReference(
        date = date.minusDays(7),
        workoutType = workoutType,
        distanceKm = 4.8,
        durationSec = 1_800,
        averagePace = Pace.fromSecondsPerKm(375),
        averageHeartRate = 152,
        rpe = 5,
    )

    private fun assertAllNumbersListed(pack: CoachFactPack) {
        val text = pack.text
        val typed = mutableListOf<IntRange>()

        val minutes = CoachNumberPatterns.minutes.findAll(text).toList()
        typed += minutes.map { it.range }
        assertThat(minutes.map { it.groupValues[1].toInt() }.toSet())
            .isSubsetOf(pack.numbers.minutes)

        val percents = CoachNumberPatterns.percent.findAll(text).toList()
        typed += percents.map { it.range }
        assertThat(percents.map { it.groupValues[1].toInt() }.toSet())
            .isSubsetOf(pack.numbers.percents)

        val distances = CoachNumberPatterns.distanceKm.findAll(text).toList()
        typed += distances.map { it.range }
        distances.forEach { match ->
            val value = match.groupValues[1].replace(',', '.').toDouble()
            assertThat(pack.numbers.distancesKm.any { abs(it - value) < 1e-9 }).isTrue()
        }

        val paces = CoachNumberPatterns.pace.findAll(text).toList()
        typed += paces.map { it.range }
        paces.forEach { match ->
            val seconds = match.groupValues[1].toInt() * 60 + match.groupValues[2].toInt()
            assertThat(pack.numbers.paces).contains(seconds)
        }

        val heartRates = CoachNumberPatterns.bpm.findAll(text).toList()
        typed += heartRates.map { it.range }
        heartRates.forEach { match ->
            assertThat(pack.numbers.heartRates).contains(match.groupValues[1].toInt())
        }

        CoachNumberPatterns.bareNumber.findAll(text)
            .filterNot { match -> typed.any { range -> match.range.first in range && match.range.last in range } }
            .forEach { match ->
                val value = match.value.replace(',', '.').toDouble()
                if (value == value.toInt().toDouble()) {
                    assertThat(pack.numbers.counts).contains(value.toInt())
                } else {
                    assertThat(pack.numbers.decimals).contains(value)
                }
            }

        assertThat(pack.numbers.paces).allMatch { it > 0 }
        assertThat(pack.numbers.heartRates).allMatch { it in 30..250 }
        assertThat(pack.numbers.counts).allMatch { it >= 0 }
        assertThat(pack.numbers.counts.size).isPositive()
    }
}
