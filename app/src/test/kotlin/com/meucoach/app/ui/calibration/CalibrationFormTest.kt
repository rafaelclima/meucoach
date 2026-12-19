package com.meucoach.app.ui.calibration

import com.meucoach.app.ui.common.TargetTimeParts
import com.meucoach.app.ui.common.TargetTimeUnit
import com.meucoach.core.domain.calibration.CalibrationSessionLink
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CalibrationFormTest {
    private val today = LocalDate.of(2026, 10, 30)

    @Test
    fun `accepts a valid race`() {
        val form = CalibrationForm(
            distanceKm = "5",
            timeParts = TargetTimeParts(minutes = "30", seconds = "59"),
            date = "24102026",
            averageHeartRate = "181",
        )

        assertThat(CalibrationFormValidator.validate(form, today).isValid).isTrue()
        val performance = CalibrationFormValidator.toPerformance(form, today)
        assertThat(performance.distanceM).isEqualTo(5_000.0)
        assertThat(performance.durationSec).isEqualTo(1_859)
        assertThat(performance.averageHeartRate).isEqualTo(181)
    }

    @Test
    fun `accepts comma decimals and long efforts`() {
        val form = CalibrationForm(
            distanceKm = "21,1",
            timeParts = TargetTimeParts(hours = "1", minutes = "30", seconds = "00"),
            timeUnit = TargetTimeUnit.HOURS,
            date = "24102026",
        )

        val performance = CalibrationFormValidator.toPerformance(form, today)

        assertThat(performance.distanceM).isEqualTo(21_100.0)
        assertThat(performance.durationSec).isEqualTo(5_400)
        assertThat(performance.averageHeartRate).isNull()
    }

    @Test
    fun `rejects invalid distance, time, date and heart rate`() {
        val base = CalibrationForm(
            distanceKm = "5",
            timeParts = TargetTimeParts(minutes = "30", seconds = "59"),
            date = "24102026",
        )

        assertThat(CalibrationFormValidator.validate(base.copy(distanceKm = "0"), today).distance).isNotNull()
        assertThat(CalibrationFormValidator.validate(base.copy(distanceKm = "101"), today).distance).isNotNull()
        assertThat(CalibrationFormValidator.validate(base.copy(distanceKm = "abc"), today).distance).isNotNull()
        assertThat(
            CalibrationFormValidator.validate(
                base.copy(timeParts = TargetTimeParts(minutes = "10", seconds = "99")),
                today,
            ).time,
        ).isNotNull()
        assertThat(
            CalibrationFormValidator.validate(
                base.copy(timeParts = TargetTimeParts(minutes = "5", seconds = "00")),
                today,
            ).time,
        ).isNotNull()
        assertThat(
            CalibrationFormValidator.validate(
                base.copy(
                    timeParts = TargetTimeParts(hours = "4", minutes = "00", seconds = "00"),
                    timeUnit = TargetTimeUnit.HOURS,
                ),
                today,
            ).time,
        ).isNotNull()
        assertThat(
            CalibrationFormValidator.validate(
                base.copy(timeParts = TargetTimeParts(minutes = "0", seconds = "00")),
                today,
            ).time,
        ).isNotNull()
        assertThat(
            CalibrationFormValidator.validate(base.copy(date = "31/02/2026"), today).date,
        ).isNotNull()
        assertThat(
            CalibrationFormValidator.validate(base.copy(date = "31/10/2026"), today).date,
        ).isNotNull()
        assertThat(
            CalibrationFormValidator.validate(base.copy(averageHeartRate = "20"), today).heartRate,
        ).isNotNull()
        assertThat(
            CalibrationFormValidator.validate(base.copy(averageHeartRate = "300"), today).heartRate,
        ).isNotNull()
    }

    @Test
    fun `requires all mandatory fields`() {
        val errors = CalibrationFormValidator.validate(CalibrationForm(), today)

        assertThat(errors.isValid).isFalse()
        assertThat(errors.distance).isNull() // 5 km is the default
        assertThat(errors.time).isNotNull()
        assertThat(errors.date).isNotNull()
    }

    @Test
    fun `refuses to build a performance from an invalid form`() {
        assertThatThrownBy {
            CalibrationFormValidator.toPerformance(CalibrationForm(), today)
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `formats effort times`() {
        assertThat(CalibrationFormValidator.formatTime(1_859)).isEqualTo("30:59")
        assertThat(CalibrationFormValidator.formatTime(5_400)).isEqualTo("1:30:00")
    }

    @Test
    fun `counts recent efforts with heart rate and pace`() {
        val activities = listOf(
            activity(daysAgo = 10, heartRate = 150, pace = 360),
            activity(daysAgo = 20, heartRate = 155, pace = 350),
            activity(daysAgo = 30, heartRate = null, pace = 350),
            activity(daysAgo = 40, heartRate = 150, pace = null),
            activity(daysAgo = 80, heartRate = 150, pace = 360),
            activity(daysAgo = -1, heartRate = 150, pace = 360),
        )

        assertThat(recentEffortCount(activities, ZoneId.of("America/Sao_Paulo"), today)).isEqualTo(2)
    }

    @Test
    fun `maps recent efforts and drops summaries without distance`() {
        val zoneId = ZoneId.of("America/Sao_Paulo")
        val activities = listOf(
            activity(daysAgo = 10, heartRate = 150, pace = 360),
            activity(daysAgo = 20, heartRate = 155, pace = 350, distanceM = 0.0),
        )

        val efforts = recentEffortActivities(activities, zoneId, today).toCalibrationEfforts(zoneId)

        assertThat(efforts).hasSize(1)
        assertThat(efforts.single().distanceM).isEqualTo(5_000.0)
        assertThat(efforts.single().durationSec).isEqualTo(1_800)
        assertThat(efforts.single().date).isEqualTo(today.minusDays(10))
        assertThat(efforts.single().averageHeartRate).isEqualTo(150)
    }

    @Test
    fun `maps the declared modality into the calibration efforts`() {
        val zoneId = ZoneId.of("America/Sao_Paulo")
        val activities = listOf(
            activity(daysAgo = 10, heartRate = 150, pace = 360),
            activity(
                daysAgo = 20,
                heartRate = 145,
                pace = 400,
                sport = Sport.TREADMILL,
                modality = ActivityModality.TREADMILL,
            ),
            activity(daysAgo = 30, heartRate = 155, pace = 350, modality = ActivityModality.UNKNOWN),
        )

        val efforts = recentEffortActivities(activities, zoneId, today).toCalibrationEfforts(zoneId)

        assertThat(efforts.map { it.modality }).containsExactly(
            ActivityModality.OUTDOOR,
            ActivityModality.TREADMILL,
            ActivityModality.UNKNOWN,
        )
    }

    @Test
    fun `explains modality exclusions with correct pluralization`() {
        assertThat(modalityExclusionText(treadmill = 2, unknown = 1)).isEqualTo(
            "3 treinos recentes ficaram fora da estimativa: 2 de esteira e 1 sem modalidade declarada.",
        )
        assertThat(modalityExclusionText(treadmill = 1, unknown = 0)).isEqualTo(
            "1 treino recente ficou fora da estimativa: 1 de esteira.",
        )
        assertThat(modalityExclusionText(treadmill = 0, unknown = 2)).isEqualTo(
            "2 treinos recentes ficaram fora da estimativa: 2 sem modalidade declarada.",
        )
        assertThat(modalityExclusionText(treadmill = 0, unknown = 0)).isNull()
    }

    @Test
    fun `maps the linked planned session into the calibration effort`() {
        val zoneId = ZoneId.of("America/Sao_Paulo")
        val summary = activity(daysAgo = 10, heartRate = 164, pace = 376)
        val planned = PlannedSession(
            date = today.minusDays(10),
            type = WorkoutType.QUALITY,
            title = "Pace de prova 5K",
            durationMin = 30,
            rationale = "Qualidade planejada.",
            ruleIds = listOf("R-PER-03"),
            evidenceIds = listOf("EV-DANIELS-2014"),
            qualityKind = QualityKind.RACE_PACE,
        )

        val effort = listOf(summary)
            .toCalibrationEfforts(zoneId, mapOf(summary.id to planned))
            .single()

        assertThat(effort.linkedSession?.type).isEqualTo(WorkoutType.QUALITY)
        assertThat(effort.linkedSession?.qualityKind).isEqualTo(QualityKind.RACE_PACE)
        assertThat(effort.linkedSession?.isStructured).isTrue()
    }

    @Test
    fun `formats structured exclusion copy with pluralization`() {
        assertThat(structuredExclusionText(0)).isNull()
        assertThat(structuredExclusionText(1)).isEqualTo(
            "1 treino recente ligado a uma sessão planejada de qualidade ou longão ficou fora da estimativa.",
        )
        assertThat(structuredExclusionText(2)).isEqualTo(
            "2 treinos recentes ligados a sessões planejadas de qualidade ou longão ficaram fora da estimativa.",
        )
    }

    @Test
    fun `formats structured prefill warnings from the linked session`() {
        assertThat(structuredPrefillWarning(null)).isNull()
        assertThat(structuredPrefillWarning(CalibrationSessionLink(WorkoutType.EASY))).isNull()

        val quality = structuredPrefillWarning(
            CalibrationSessionLink(WorkoutType.QUALITY, QualityKind.RACE_PACE),
        )
        val long = structuredPrefillWarning(CalibrationSessionLink(WorkoutType.LONG))

        assertThat(quality).contains("treino planejado de qualidade (ritmo de prova)")
        assertThat(quality).contains("não é um teste contínuo")
        assertThat(quality).contains("esforço máximo e contínuo de 25 a 35 min")
        assertThat(long).contains("longão planejado")
        assertThat(long).contains("não é um teste contínuo")
    }

    private fun activity(
        daysAgo: Int,
        heartRate: Int?,
        pace: Int?,
        distanceM: Double = 5_000.0,
        sport: Sport = Sport.RUNNING,
        modality: ActivityModality = ActivityModality.OUTDOOR,
    ) = ActivitySummary(
        id = "activity-$daysAgo-$heartRate-$pace-$sport-$modality",
        source = ActivitySource.FIT,
        sport = sport,
        startTime = today.minusDays(daysAgo.toLong()).atTime(8, 0).atZone(ZoneId.of("America/Sao_Paulo")).toInstant(),
        durationSec = 1_800,
        distance = Distance(distanceM),
        averageHeartRate = heartRate,
        averagePace = pace?.let { Pace.fromSecondsPerKm(it) },
        modality = modality,
        modalitySource = if (modality == ActivityModality.UNKNOWN) null else ModalitySource.PARSER,
    )
}
