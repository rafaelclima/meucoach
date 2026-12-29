package com.meucoach.app.ui.today

import com.meucoach.app.application.RecentActivityUi
import com.meucoach.app.application.noPlanExecutionUi
import com.meucoach.app.application.readinessResult
import com.meucoach.app.application.todayState
import com.meucoach.core.domain.load.LoadCoverage
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.DailyMetricsSource
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.SessionExecution
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import kotlin.math.exp

class TodayViewModelTest {
    private val today = LocalDate.of(2026, 10, 30)

    @Test
    fun `shows a pending check-in with low confidence`() {
        val state = todayState(null, today = today)

        assertThat(state.readiness.score).isEqualTo(50)
        assertThat(state.readiness.level).isEqualTo(ReadinessLevel.AMBER)
        assertThat(state.readiness.confidence).isEqualTo(DataConfidence.LOW)
        assertThat(state.readiness.hasData).isFalse()
        assertThat(state.readiness.signals.single().value).isEqualTo("Pendente")
        assertThat(state.readiness.hasCheckedIn).isFalse()
    }

    @Test
    fun `without profile or prescription never shows demo workout or score`() {
        val state = todayState(null, today = today)

        assertThat(state.workout.workout.title).isEqualTo("Preparando o seu dia")
        assertThat(state.workout.workout.title).isNotEqualTo("Rodagem leve")
        assertThat(state.workout.workout.pace).isEqualTo("—")
        assertThat(state.workout.workout.pace).doesNotContain("7:40")
        assertThat(state.workout.workout.duration).isEqualTo("—")
        assertThat(state.workout.workout.canTrain).isFalse()
        assertThat(state.readiness.score).isNotEqualTo(72)
        assertThat(state.header.athleteName).isEmpty()
        assertThat(state.header.cityLabel).isEmpty()
        assertThat(state.header.avatarPath).isNull()
        assertThat(state.workout.prescription).isNull()
    }

    @Test
    fun `uses the check-in score and confidence`() {
        val state = todayState(checkIn(), today = today)

        assertThat(state.readiness.score).isGreaterThan(70)
        assertThat(state.readiness.level).isEqualTo(ReadinessLevel.GREEN)
        assertThat(state.readiness.confidence).isEqualTo(DataConfidence.LOW)
        assertThat(state.readiness.signals.single().value).isEqualTo("Recuperação 7/20")
        assertThat(state.readiness.hasCheckedIn).isTrue()
    }

    @Test
    fun `flags illness as a warning`() {
        val state = todayState(checkIn(illnessOrInjury = true), today = today)

        assertThat(state.readiness.level).isEqualTo(ReadinessLevel.RED)
        assertThat(state.readiness.signals.single().tone).isEqualTo(SignalTone.WARNING)
        assertThat(state.readiness.signals.single().hint).isEqualTo("sinal de alerta")
    }

    @Test
    fun `shows objective signals and raises confidence`() {
        // 17 days: the HRV baseline now needs >=7 nights before the last week.
        val metrics = (0..16).map { daysAgo ->
            DailyMetrics(
                date = today.minusDays(daysAgo.toLong()),
                sleepDurationMin = if (daysAgo == 0) 450 else null,
                restingHeartRate = 58.0,
                hrvRmssdMs = 60.0 + daysAgo,
                source = DailyMetricsSource.CSV,
            )
        }

        val state = todayState(checkIn(), metrics = metrics, today = today)

        assertThat(state.readiness.confidence).isEqualTo(DataConfidence.HIGH)
        assertThat(state.readiness.signals.map { it.label })
            .contains("Sono", "Variabilidade", "FC de repouso")
        assertThat(state.readiness.signals.first { it.label == "Sono" }.value).isEqualTo("7h30")
        assertThat(state.readiness.signals.first { it.label == "Sono" }.hint).isNull()
    }

    @Test
    fun `ignores metrics from the future`() {
        val future = DailyMetrics(
            date = today.plusDays(1),
            sleepDurationMin = 450,
            source = DailyMetricsSource.CSV,
        )

        val state = todayState(checkIn(), metrics = listOf(future), today = today)

        assertThat(state.readiness.signals.map { it.label }).doesNotContain("Sono")
    }

    @Test
    fun `uses the recommendation for the workout card`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            load = knownLoad(),
            today = today,
            prescription = easyPrescription(),
        )

        assertThat(state.workout.workout.title).isEqualTo("Rodagem")
        assertThat(state.workout.workout.duration).isEqualTo("45")
        assertThat(state.workout.workout.pace).isEqualTo("7:30–8:24")
        assertThat(state.workout.workout.heartRate).isEqualTo("146–161")
    }

    @Test
    fun `illness turns the workout into rest`() {
        val state = todayState(
            checkIn = checkIn(illnessOrInjury = true),
            profile = profile(),
            today = today,
            prescription = restPrescription(),
        )

        assertThat(state.workout.workout.title).isEqualTo("Descanso")
        assertThat(state.workout.workout.duration).isEqualTo("—")
    }

    @Test
    fun `builds an explanation with rules and data gaps`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            today = today,
            prescription = easyPrescription(),
        )

        val explanation = state.workout.explanation
        assertThat(explanation).isNotNull
        assertThat(explanation!!.rules.map { it.id }).contains("R-ZONE-01")
        assertThat(explanation.evidence.map { it.id })
            .contains("EV-SEILER-2010", "EV-DANIELS-2014")
        assertThat(explanation.usedData)
            .contains("Check-in de hoje", "Ritmo no limite calibrado", "FC no limite calibrada")
        assertThat(explanation.missingData).contains("Sono", "Variabilidade cardíaca", "FC de repouso")
    }

    @Test
    fun `builds a readiness explanation with drivers and evidence`() {
        // 17 days: the HRV baseline now needs >=7 nights before the last week.
        val metrics = (0..16).map { daysAgo ->
            DailyMetrics(
                date = today.minusDays(daysAgo.toLong()),
                sleepDurationMin = if (daysAgo == 0) 450 else null,
                restingHeartRate = 58.0,
                hrvRmssdMs = 60.0 + daysAgo,
                source = DailyMetricsSource.CSV,
            )
        }
        val state = todayState(checkIn(), metrics = metrics, today = today)

        val explanation = state.readiness.explanation
        assertThat(explanation).isNotNull
        assertThat(explanation!!.rationale).contains("Sua prontidão está", "sono de 7h30")
        assertThat(explanation.usedData).contains(
            "Check-in de hoje",
            "Sono recente",
            "Variabilidade cardíaca",
            "FC de repouso",
        )
        assertThat(explanation.rules.map { it.id }).contains("R-READY-01")
        assertThat(explanation.evidence.map { it.id }).contains(
            "EV-SAW-2016",
            "EV-WALSH-2021",
            "EV-PLEWS-2013",
            "EV-BUCHHEIT-2014",
        )
    }

    @Test
    fun `shows a flat resting heart rate as stable`() {
        val metrics = (0..30).map { daysAgo ->
            DailyMetrics(
                date = today.minusDays(daysAgo.toLong()),
                restingHeartRate = 58.0,
                source = DailyMetricsSource.CSV,
            )
        }
        val state = todayState(checkIn = null, metrics = metrics, today = today)

        assertThat(state.readiness.signals.first { it.label == "FC de repouso" }.value)
            .isEqualTo("estável")
        assertThat(state.readiness.signals.first { it.label == "FC de repouso" }.hint).isNull()
    }

    @Test
    fun `hrv slightly above baseline is neutral average by component band`() {
        // Fixture: 60-night baseline symmetric in log space (50 * e^±0.2) with
        // the last 7 nights at 50 * e^0.065 gives z ~0.32 (HRV score ~58, AMBER).
        // Before the domain bands, z > 0 rendered POSITIVE/"acima" instead.
        val recentHrv = 50.0 * exp(0.065)
        val baselineLow = 50.0 * exp(-0.2)
        val baselineHigh = 50.0 * exp(0.2)
        val metrics = (0..59).map { daysAgo ->
            DailyMetrics(
                date = today.minusDays(daysAgo.toLong()),
                hrvRmssdMs = when {
                    daysAgo < 7 -> recentHrv
                    daysAgo % 2 == 0 -> baselineHigh
                    else -> baselineLow
                },
                source = DailyMetricsSource.CSV,
            )
        }

        val state = todayState(checkIn = null, metrics = metrics, today = today)
        val signal = state.readiness.signals.first { it.label == "Variabilidade" }

        assertThat(signal.value).isEqualTo("média")
        assertThat(signal.tone).isEqualTo(SignalTone.NEUTRAL)
        assertThat(signal.hint).isEqualTo("7 noites")
    }

    @Test
    fun `resting heart rate two bpm below baseline is positive by component band`() {
        // New floors: >=3 days in the last week and >=3 in the prior baseline
        // window ([today-37, today-7]). average7d=56 (3 days), baseline=58
        // (3 prior days), delta=-2 -> score 70 (GREEN). Before the domain
        // bands, delta > -3 rendered NEUTRAL.
        val metrics = (0..2).map { daysAgo ->
            DailyMetrics(
                date = today.minusDays(daysAgo.toLong()),
                restingHeartRate = 56.0,
                source = DailyMetricsSource.CSV,
            )
        } + (27..29).map { daysAgo ->
            DailyMetrics(
                date = today.minusDays(daysAgo.toLong()),
                restingHeartRate = 58.0,
                source = DailyMetricsSource.CSV,
            )
        }

        val state = todayState(checkIn = null, metrics = metrics, today = today)
        val signal = state.readiness.signals.first { it.label == "FC de repouso" }

        assertThat(signal.value).isEqualTo("-2 bpm")
        assertThat(signal.hint).isEqualTo("média mensal")
        assertThat(signal.tone).isEqualTo(SignalTone.POSITIVE)
    }

    @Test
    fun `resting heart rate seven bpm above baseline stays warning by component band`() {
        // Same shape shifted up: average7d=65 (3 days), prior baseline=58
        // (3 days), delta=+7 -> score 0 (RED). The WARNING tone is kept,
        // now via the band.
        val metrics = (0..2).map { daysAgo ->
            DailyMetrics(
                date = today.minusDays(daysAgo.toLong()),
                restingHeartRate = 65.0,
                source = DailyMetricsSource.CSV,
            )
        } + (27..29).map { daysAgo ->
            DailyMetrics(
                date = today.minusDays(daysAgo.toLong()),
                restingHeartRate = 58.0,
                source = DailyMetricsSource.CSV,
            )
        }

        val state = todayState(checkIn = null, metrics = metrics, today = today)
        val signal = state.readiness.signals.first { it.label == "FC de repouso" }

        assertThat(signal.value).isEqualTo("+7 bpm")
        assertThat(signal.hint).isEqualTo("média mensal")
        assertThat(signal.tone).isEqualTo(SignalTone.WARNING)
    }

    @Test
    fun `does not invent load when there is no data`() {
        val state = todayState(checkIn(), profile = profile(), today = today)

        assertThat(state.load.ctl).isNull()
        assertThat(state.load.atl).isNull()
        assertThat(state.load.tsb).isNull()
        assertThat(state.load.weeklyLoadKm).isNull()
        assertThat(state.load.days).hasSize(7)
        assertThat(state.load.days).allSatisfy { assertThat(it.loadKm).isZero() }
    }

    @Test
    fun `shows the habitual training time from the profile or nothing when uninformed`() {
        assertThat(todayState(checkIn(), today = today).habitualTrainingTimeLabel).isNull()
        assertThat(
            todayState(checkIn(), profile = profile(), today = today).habitualTrainingTimeLabel,
        ).isNull()
        assertThat(
            todayState(
                checkIn(),
                profile = profile().copy(preferredTrainingTimeMinutes = 18 * 60),
                today = today,
            ).habitualTrainingTimeLabel,
        ).isEqualTo("18h")
        assertThat(
            todayState(
                checkIn(),
                profile = profile().copy(preferredTrainingTimeMinutes = 18 * 60 + 30),
                today = today,
            ).habitualTrainingTimeLabel,
        ).isEqualTo("18h30")
    }

    @Test
    fun `without a load snapshot the acwr is not reliable`() {
        val state = todayState(checkIn(), profile = profile(), today = today)

        assertThat(state.load.acwr).isNull()
        assertThat(state.load.acwrReliable).isFalse()
        assertThat(demoTodayUiState(today).load.acwrReliable).isTrue()
        assertThat(loadingTodayUiState(today).load.acwrReliable).isFalse()
    }

    @Test
    fun `propagates incomplete data and starts without a load error`() {
        val incomplete = todayState(checkIn(), today = today, dataIncomplete = true)
        val complete = todayState(checkIn(), today = today)

        assertThat(incomplete.dataIncomplete).isTrue()
        assertThat(incomplete.errorMessage).isNull()
        assertThat(complete.dataIncomplete).isFalse()
        assertThat(complete.errorMessage).isNull()
    }

    @Test
    fun `does not invent a recent activity without runs`() {
        val state = todayState(checkIn(), profile = profile(), today = today)

        assertThat(state.load.recentActivity).isNull()
    }

    @Test
    fun `carries real activity stats into the state`() {
        val recent = RecentActivityUi(
            id = "activity-1",
            title = "Corrida",
            subtitle = "sexta, 30 out",
            distance = "5,00 km",
            duration = "30:00",
            pace = "6:00 /km",
            zone = "—",
        )

        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            today = today,
            kmByDay = mapOf(today to 5.0),
            weeklyLoadKm = 5.0,
            recentActivity = recent,
        )

        assertThat(state.load.weeklyLoadKm).isEqualTo(5.0)
        assertThat(state.load.days.first { it.isToday }.loadKm).isEqualTo(5.0)
        assertThat(state.load.recentActivity?.title).isEqualTo("Corrida")
        assertThat(state.header.athleteName).isEmpty()
    }

    @Test
    fun `carries the weekly plan into the state`() {
        val profile = profile()
        val readiness = readinessResult(checkIn(), emptyList(), today)
        val plan = com.meucoach.core.domain.prescription.WeeklyPlanGenerator().generate(
            com.meucoach.core.domain.prescription.WeeklyPlanInput(
                profile = profile,
                readiness = readiness,
                weekStart = today,
                today = today,
            ),
        )

        val state = todayState(
            checkIn = checkIn(),
            profile = profile,
            today = today,
            plan = plan,
        )

        assertThat(state.plan.plan).isNotNull
        assertThat(state.plan.plan?.sessions).isNotEmpty()
        assertThat(state.plan.plan?.qualityCount).isZero()
    }

    @Test
    fun `orphan no-plan execution of today becomes a manual execution summary`() {
        val ui = noPlanExecutionUi(listOf(manualNoPlanExecution(today)), today)

        assertThat(ui).isNotNull
        assertThat(ui?.duration).isEqualTo("30:00")
        assertThat(ui?.distance).isNull()
        assertThat(ui?.pace).isNull()
        assertThat(ui?.rpe).isEqualTo(6)
        assertThat(ui?.activityId).isNull()
        assertThat(ui?.withoutRunData).isTrue()
    }

    @Test
    fun `orphan no-plan execution of another day does not mark today`() {
        val ui = noPlanExecutionUi(listOf(manualNoPlanExecution(today.minusDays(1))), today)

        assertThat(ui).isNull()
        assertThat(noPlanExecutionUi(emptyList(), today)).isNull()
    }

    private fun manualNoPlanExecution(date: LocalDate) = SessionExecution(
        id = "exec-noplan-$date",
        plannedSessionId = "noplan-$date",
        activityId = null,
        startedAt = null,
        endedAt = null,
        durationSec = 1_800,
        rpe = 6,
        source = ExecutionSource.MANUAL,
        createdAt = Instant.parse("2026-10-30T10:00:00Z"),
    )

    private fun easyPrescription() = DailyPrescription(
        date = today,
        plannedSessionId = "plan-$today",
        plannedType = WorkoutType.EASY,
        plannedTitle = "Rodagem",
        plannedDurationMin = 45,
        prescribedType = WorkoutType.EASY,
        title = "Rodagem",
        prescribedDurationMin = 45,
        targets = PrescriptionTargets(
            pace = PaceTarget(Pace.of(7, 30), Pace.of(8, 24)),
            heartRate = HeartRateTarget(minBpm = 146, maxBpm = 161),
            zone = "Z2",
            primary = TargetKind.HEART_RATE,
        ),
        adjustment = PrescriptionAdjustment.KEEP,
        rationale = "Base aeróbica em ritmo fácil.",
        ruleIds = listOf("R-PRESC-01", "R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010", "EV-DANIELS-2014"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v14",
        inputsHash = "inputs-hash",
    )

    private fun restPrescription() = DailyPrescription(
        date = today,
        plannedSessionId = "plan-$today",
        plannedType = WorkoutType.EASY,
        plannedTitle = "Rodagem",
        plannedDurationMin = 45,
        prescribedType = WorkoutType.REST,
        title = "Descanso",
        prescribedDurationMin = null,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.REST,
        rationale = "Descanso por sinal de alerta no check-in.",
        ruleIds = listOf("R-PRESC-01", "R-SAFE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v14",
        inputsHash = "inputs-hash",
    )

    private fun profile() = com.meucoach.core.model.AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = com.meucoach.core.model.Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = 180,
        thresholdPace = com.meucoach.core.model.Pace.fromSecondsPerKm(360),
        timezone = "America/Sao_Paulo",
        weeklyAvailability = com.meucoach.core.model.WeeklyAvailability(
            mapOf(today.dayOfWeek to 45),
        ),
    )

    private fun knownLoad() = LoadSnapshot(
        daily = emptyList(),
        ctlSeries = emptyList(),
        atlSeries = emptyList(),
        ctl = 10.0,
        atl = 12.0,
        tsb = -2.0,
        acuteAverage7d = 10.0,
        chronicAverage28d = 10.0,
        acwr = 1.0,
        monotony = null,
        missingDays = 16,
        coverage = LoadCoverage(
            daysInWindow = 28,
            daysWithLoad = 12,
            daysWithoutActivity = 16,
            daysWithoutData = 0,
            lastActivityAt = null,
            sourceFresh = true,
        ),
    )

    private fun checkIn(illnessOrInjury: Boolean = false) = DailyCheckIn(
        date = today,
        sleepQuality = 4,
        fatigue = 2,
        soreness = 1,
        stress = 2,
        illnessOrInjury = illnessOrInjury,
    )
}
