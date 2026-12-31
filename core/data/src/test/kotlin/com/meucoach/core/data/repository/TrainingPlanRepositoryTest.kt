package com.meucoach.core.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.PlanDecision
import com.meucoach.core.domain.prescription.PlanDecisionReason
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.SessionClosureReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.replan.PlanEvaluationCheckpoint
import com.meucoach.core.domain.replan.PlanningFingerprints
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanIntent
import com.meucoach.core.domain.replan.ReplanSuggestion
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.domain.replan.SessionMove
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TrainingPlanRepositoryTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var repository: TrainingPlanRepository
    private lateinit var executions: SessionExecutionRepository
    private val clock = Clock.fixed(Instant.parse("2026-11-04T12:00:00Z"), ZoneOffset.UTC)
    private val monday = LocalDate.of(2026, 11, 2)
    private val today = LocalDate.of(2026, 11, 4)
    private val friday = monday.plusDays(4)
    private val saturday = monday.plusDays(5)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repository = TrainingPlanRepository(database, clock)
        executions = SessionExecutionRepository(database, clock)
        runBlocking { ProfileRepository(database, clock).saveProfile(profile()) }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `saves and reads a week`(): Unit = runBlocking {
        repository.saveWeek(plan())

        assertThat(repository.getWeek(monday)).isEqualTo(plan())
        assertThat(repository.observeWeek(monday).first()).isEqualTo(plan())
    }

    @Test
    fun `reads linked sessions by activity id`(): Unit = runBlocking {
        val linked = plan().sessions.mapIndexed { index, session ->
            session.copy(
                status = SessionStatus.DONE,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-$index",
            )
        }
        repository.saveWeek(plan().copy(sessions = linked))

        val found = repository.getLinkedSessionsByActivityId(
            listOf("activity-0", "activity-1", "missing"),
        )

        assertThat(found.keys).containsExactlyInAnyOrder("activity-0", "activity-1")
        assertThat(found["activity-0"]?.type).isEqualTo(WorkoutType.EASY)
        assertThat(found["activity-1"]?.type).isEqualTo(WorkoutType.LONG)
        assertThat(found["activity-1"]?.activityId).isEqualTo("activity-1")
        assertThat(repository.getLinkedSessionsByActivityId(emptyList())).isEmpty()
    }

    @Test
    fun `observes the week record with revision metadata`(): Unit = runBlocking {
        repository.saveWeek(plan())

        val record = repository.observeWeekRecord(monday).first()

        assertThat(record?.plan).isEqualTo(plan())
        assertThat(record?.version).isEqualTo(1)
        assertThat(record?.inputsHash).isNull()
    }

    @Test
    fun `replaces sessions when the week is saved again`(): Unit = runBlocking {
        repository.saveWeek(plan())
        val updated = plan().copy(
            sessions = plan().sessions.take(1).map { it.copy(durationMin = 30) },
            weeklyMinutes = 30,
            longRunMinutes = null,
        )

        repository.saveWeek(updated)

        val stored = repository.getWeek(monday)
        assertThat(stored?.sessions).hasSize(1)
        assertThat(stored?.sessions?.single()?.durationMin).isEqualTo(30)
        assertThat(stored?.weeklyMinutes).isEqualTo(30)
    }

    @Test
    fun `completes a session only through an execution with evidence`(): Unit = runBlocking {
        repository.saveWeek(plan())

        val outcome = executions.recordManualExecution("2026-11-02-2026-11-02", durationMin = 40, rpe = 5)
        assertThat(outcome).isInstanceOf(CompletionOutcome.Recorded::class.java)
        val done = repository.getWeek(monday)?.sessions?.first()
        assertThat(done?.status).isEqualTo(SessionStatus.DONE)
        assertThat(done?.completionEvidence?.name).isEqualTo("MANUAL")

        val closed = executions.closeSession(
            "2026-11-02-2026-11-07",
            SessionClosureReason.USER_SKIPPED,
            note = "dor no joelho",
        )
        assertThat(closed).isTrue()
        val skipped = repository.getWeek(monday)?.sessions?.last()
        assertThat(skipped?.status).isEqualTo(SessionStatus.CLOSED)
        assertThat(skipped?.closureReason).isEqualTo(SessionClosureReason.USER_SKIPPED)
        assertThat(skipped?.skipReason).isEqualTo("dor no joelho")
    }

    @Test
    fun `round-trips structure, quality kind and plan decision`(): Unit = runBlocking {
        val structure = WorkoutStructure(
            warmupMin = 5,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.WORK,
                    repetitions = 4,
                    workSec = 120,
                    recoverySec = 60,
                    target = "Forte",
                ),
            ),
            cooldownMin = 5,
            totalMin = 25,
        )
        val quality = PlannedSession(
            date = monday,
            type = WorkoutType.QUALITY,
            title = "Intervalado",
            durationMin = 25,
            rationale = "Qualidade.",
            ruleIds = listOf("R-PER-02"),
            evidenceIds = listOf("EV-SEILER-2010"),
            qualityKind = QualityKind.INTERVALS,
            planDecision = PlanDecision(PlanDecisionReason.QUALITY_OPPORTUNITY, "terça"),
            structure = structure,
        )
        repository.saveWeek(plan().copy(sessions = listOf(quality), qualityCount = 1))

        val stored = repository.getWeek(monday)
        assertThat(stored?.sessions).containsExactly(quality)
        assertThat(stored?.qualityCount).isEqualTo(1)
    }

    @Test
    fun `updates session content carrying structure without touching status`(): Unit = runBlocking {
        repository.saveWeek(plan())
        val structure = WorkoutStructure(
            warmupMin = 5,
            blocks = listOf(
                WorkoutBlock(kind = BlockKind.WORK, repetitions = 4, workSec = 120, recoverySec = 60),
            ),
            cooldownMin = 5,
            totalMin = 25,
        )
        val updated = repository.getWeek(monday)!!.sessions.map { session ->
            if (session.date == monday) {
                session.copy(
                    type = WorkoutType.QUALITY,
                    title = "Intervalado",
                    durationMin = 25,
                    rationale = "Qualidade.",
                    ruleIds = listOf("R-PER-02"),
                    qualityKind = QualityKind.INTERVALS,
                    planDecision = PlanDecision(PlanDecisionReason.QUALITY_OPPORTUNITY, "terça"),
                    structure = structure,
                )
            } else {
                session
            }
        }

        assertThat(repository.updateSessions(monday, updated)).isTrue()

        val stored = repository.getWeek(monday)!!
        val first = stored.sessions.first { it.date == monday }
        assertThat(first.type).isEqualTo(WorkoutType.QUALITY)
        assertThat(first.structure).isEqualTo(structure)
        assertThat(first.qualityKind).isEqualTo(QualityKind.INTERVALS)
        assertThat(first.planDecision).isEqualTo(PlanDecision(PlanDecisionReason.QUALITY_OPPORTUNITY, "terça"))
        assertThat(first.status).isEqualTo(SessionStatus.PLANNED)
    }

    @Test
    fun `round-trips the current generator version`(): Unit = runBlocking {
        repository.saveWeek(plan())

        assertThat(repository.getWeek(monday)?.engineVersion)
            .isEqualTo(com.meucoach.core.domain.prescription.WeeklyPlanGenerator.ENGINE_VERSION)
        assertThat(repository.getWeekRecord(monday)?.generatorVersion)
            .isEqualTo(com.meucoach.core.domain.prescription.WeeklyPlanGenerator.ENGINE_VERSION)
    }

    @Test
    fun `revision snapshot metadata carries the generator version`(): Unit = runBlocking {
        repository.saveWeek(plan())
        val entity = database.trainingPlanDao().getPlan(monday.toString())!!

        assertThat(
            JSONObject(
                com.meucoach.core.data.prescription.PlanJson.planMetadataToJson(entity).toString(),
            ).getString("generatorVersion"),
        ).isEqualTo(com.meucoach.core.domain.prescription.WeeklyPlanGenerator.ENGINE_VERSION)
    }

    @Test
    fun `deletes the week and its sessions`(): Unit = runBlocking {
        repository.saveWeek(plan())

        assertThat(repository.deleteWeek(monday)).isEqualTo(1)
        assertThat(repository.getWeek(monday)).isNull()
        assertThat(database.trainingPlanDao().getSessions(monday.toString())).isEmpty()
    }

    @Test
    fun `updates session content without touching status`(): Unit = runBlocking {
        repository.saveWeek(plan())
        executions.recordManualExecution("2026-11-02-2026-11-02", durationMin = 40, rpe = 5)
        val updated = repository.getWeek(monday)!!.sessions.map { session ->
            if (session.date == monday) {
                session.copy(
                    type = WorkoutType.QUALITY,
                    title = "Tempo",
                    durationMin = 30,
                    rationale = "Qualidade.",
                    ruleIds = listOf("R-PLAN-02"),
                )
            } else {
                session
            }
        }

        assertThat(repository.updateSessions(monday, updated)).isTrue()

        val stored = repository.getWeek(monday)!!
        val first = stored.sessions.first { it.date == monday }
        assertThat(first.type).isEqualTo(WorkoutType.QUALITY)
        assertThat(first.title).isEqualTo("Tempo")
        assertThat(first.durationMin).isEqualTo(30)
        assertThat(first.status).isEqualTo(SessionStatus.DONE)
    }

    @Test
    fun `retitles legacy planned sessions without touching history`(): Unit = runBlocking {
        fun easy(date: LocalDate, title: String, status: SessionStatus) = PlannedSession(
            date = date,
            type = WorkoutType.EASY,
            title = title,
            durationMin = 30,
            rationale = "Base.",
            ruleIds = listOf("R-ZONE-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
            status = status,
            closureReason = SessionClosureReason.MISSED.takeIf { status == SessionStatus.CLOSED },
        )
        repository.saveWeek(
            plan().copy(
                sessions = listOf(
                    easy(monday, "Fácil e conversável", SessionStatus.CLOSED),
                    easy(monday.plusDays(1), "Fácil e conversável", SessionStatus.PLANNED),
                    easy(monday.plusDays(3), "Rodagem", SessionStatus.PLANNED),
                ),
            ),
        )

        assertThat(repository.retitleLegacySessions(monday)).isEqualTo(1)

        val titles = repository.getWeek(monday)!!.sessions.associate { it.date to it.title }
        assertThat(titles[monday]).isEqualTo("Fácil e conversável")
        assertThat(titles[monday.plusDays(1)]).isEqualTo("Rodagem")
        assertThat(titles[monday.plusDays(3)]).isEqualTo("Rodagem")

        assertThat(repository.retitleLegacySessions(monday)).isZero()
    }

    @Test
    fun `counts only consecutive weeks before the target week`(): Unit = runBlocking {
        repository.saveWeek(plan(monday.minusWeeks(1)))
        repository.saveWeek(plan(monday.minusWeeks(2)))
        repository.saveWeek(plan(monday.minusWeeks(4)))

        assertThat(repository.consecutiveWeeksBefore(monday)).isEqualTo(2)
    }

    @Test
    fun `loads multiple weeks and skips missing ones`(): Unit = runBlocking {
        repository.saveWeek(plan(monday.minusWeeks(1)))
        repository.saveWeek(plan(monday))

        val weeks = repository.getWeeks(
            listOf(monday.minusWeeks(2), monday.minusWeeks(1), monday),
        )

        assertThat(weeks.map { it.weekStart })
            .containsExactly(monday.minusWeeks(1), monday)
    }

    @Test
    fun `getWeeks keeps requested order and full content around an empty week`(): Unit = runBlocking {
        val earlier = monday.minusWeeks(2)
        val earlierPlan = plan(earlier).copy(rationale = "Duas semanas atrás.")
        val currentPlan = plan(monday).copy(rationale = "Semana atual.")
        repository.saveWeek(earlierPlan)
        repository.saveWeek(currentPlan)

        val weeks = repository.getWeeks(
            listOf(earlier, monday.minusWeeks(1), monday),
        )

        assertThat(weeks.map { it.weekStart }).containsExactly(earlier, monday)
        assertThat(weeks[0]).isEqualTo(earlierPlan)
        assertThat(weeks[1]).isEqualTo(currentPlan)
        assertThat(repository.getWeeks(emptyList())).isEmpty()
    }

    @Test
    fun `observeWeeks emits stored weeks and re-emits after plan and session changes`(): Unit = runBlocking {
        val previous = monday.minusWeeks(1)
        val initialPrevious = plan(previous).copy(rationale = "Semana anterior.")
        repository.saveWeek(initialPrevious)
        repository.saveWeek(plan(monday))

        val initial = CompletableDeferred<List<WeeklyPlan>>()
        val planUpdated = CompletableDeferred<List<WeeklyPlan>>()
        val sessionUpdated = CompletableDeferred<List<WeeklyPlan>>()
        val collector = launch {
            repository.observeWeeks(listOf(previous, monday.minusWeeks(2), monday)).collect { weeks ->
                if (!initial.isCompleted) initial.complete(weeks)
                if (!planUpdated.isCompleted && weeks.any { it.rationale == "Plano atualizado." }) {
                    planUpdated.complete(weeks)
                }
                if (!sessionUpdated.isCompleted &&
                    weeks.any { week -> week.sessions.any { it.title == "Longão novo" } }
                ) {
                    sessionUpdated.complete(weeks)
                }
            }
        }
        try {
            val first = withTimeout(5_000) { initial.await() }
            assertThat(first.map { it.weekStart }).containsExactly(previous, monday)
            assertThat(first.first()).isEqualTo(initialPrevious)

            repository.saveWeek(plan(previous).copy(rationale = "Plano atualizado."))
            val afterPlan = withTimeout(5_000) { planUpdated.await() }
            assertThat(afterPlan.map { it.weekStart }).containsExactly(previous, monday)
            assertThat(afterPlan.first().rationale).isEqualTo("Plano atualizado.")

            val updatedSessions = afterPlan.first().sessions.map { session ->
                if (session.type == WorkoutType.LONG) session.copy(title = "Longão novo") else session
            }
            assertThat(repository.updateSessions(previous, updatedSessions)).isTrue()
            val afterSession = withTimeout(5_000) { sessionUpdated.await() }
            assertThat(afterSession.first().sessions.map { it.title }).contains("Longão novo")
        } finally {
            collector.cancelAndJoin()
        }

        assertThat(repository.observeWeeks(emptyList()).first()).isEmpty()
    }

    @Test
    fun `starts empty`(): Unit = runBlocking {
        assertThat(repository.getWeek(monday)).isNull()
        assertThat(repository.observeWeek(monday).first()).isNull()
        assertThat(repository.observeWeekRecord(monday).first()).isNull()
        assertThat(repository.consecutiveWeeksBefore(monday)).isZero()
    }

    @Test
    fun `persists the plan creation date and session targets`(): Unit = runBlocking {
        val createdOn = monday.plusDays(3)
        val targets = com.meucoach.core.domain.prescription.PrescriptionTargets(
            pace = com.meucoach.core.domain.prescription.PaceTarget(
                fast = com.meucoach.core.model.Pace.fromSecondsPerKm(360),
                slow = com.meucoach.core.model.Pace.fromSecondsPerKm(370),
            ),
            heartRate = com.meucoach.core.domain.prescription.HeartRateTarget(146, 161),
            zone = "Z2",
            distanceKm = 6.4,
            primary = com.meucoach.core.domain.prescription.TargetKind.HEART_RATE,
        )
        val withTargets = plan().copy(
            createdOn = createdOn,
            sessions = plan().sessions.map { it.copy(targets = targets) },
        )

        repository.saveWeek(withTargets)

        val stored = repository.getWeek(monday)
        assertThat(stored?.createdOn).isEqualTo(createdOn)
        assertThat(stored?.sessions?.map { it.targets }).containsOnly(targets)
    }

    @Test
    fun `keeps createdAt and createdOn stable across re-saves and moves only revisedAt on revision`(): Unit =
        runBlocking {
            repository.saveWeek(plan())
            val first = database.trainingPlanDao().getPlan(monday.toString())!!
            val createdAt = first.createdAt

            val laterAt = Instant.parse("2026-11-06T12:00:00Z")
            val laterRepository = TrainingPlanRepository(database, Clock.fixed(laterAt, ZoneOffset.UTC))
            laterRepository.saveWeek(
                plan().copy(
                    createdOn = monday.plusDays(2),
                    rationale = "Conteúdo re-salvo.",
                ),
            )

            val resaved = database.trainingPlanDao().getPlan(monday.toString())!!
            assertThat(resaved.createdAt).isEqualTo(createdAt)
            assertThat(resaved.createdOn).isEqualTo(monday.toString())
            assertThat(resaved.revisedAt).isNull()
            val resavedRecord = laterRepository.getWeekRecord(monday)!!
            assertThat(resavedRecord.createdAt).isEqualTo(Instant.ofEpochMilli(createdAt))
            assertThat(resavedRecord.plan.createdOn).isEqualTo(monday)
            assertThat(resavedRecord.revisedAt).isNull()

            val outcome = laterRepository.applyReplan(
                suggestion = suggestion(),
                candidate = candidateWeek(),
                today = today,
                currentInputsHash = "inputs-2",
            )
            assertThat(outcome).isInstanceOf(ReplanApplyOutcome.Applied::class.java)

            val revised = database.trainingPlanDao().getPlan(monday.toString())!!
            assertThat(revised.createdAt).isEqualTo(createdAt)
            assertThat(revised.createdOn).isEqualTo(monday.toString())
            assertThat(revised.revisedAt).isEqualTo(laterAt.toEpochMilli())
            val revisedRecord = laterRepository.getWeekRecord(monday)!!
            assertThat(revisedRecord.createdAt).isEqualTo(Instant.ofEpochMilli(createdAt))
            assertThat(revisedRecord.plan.createdOn).isEqualTo(monday)
            assertThat(revisedRecord.revisedAt).isEqualTo(laterAt)

            val metadata = com.meucoach.core.data.prescription.PlanJson.planMetadataToJson(revised)
            assertThat(Instant.parse(metadata.getString("createdAt")).toEpochMilli())
                .isEqualTo(createdAt)
            assertThat(Instant.parse(metadata.getString("revisedAt")).toEpochMilli())
                .isEqualTo(laterAt.toEpochMilli())
        }

    @Test
    fun `applies a revision atomically and keeps an append-only snapshot`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())

        val outcome = repository.applyReplan(
            suggestion = suggestion(),
            candidate = candidateWeek(),
            today = today,
            currentInputsHash = "inputs-2",
        )

        assertThat(outcome).isInstanceOf(ReplanApplyOutcome.Applied::class.java)
        assertThat((outcome as ReplanApplyOutcome.Applied).version).isEqualTo(2)

        val stored = repository.getWeekRecord(monday)!!
        assertThat(stored.version).isEqualTo(2)
        assertThat(stored.revisionReason).isEqualTo(suggestion().rationale)
        assertThat(stored.revisedAt).isEqualTo(clock.instant())
        assertThat(stored.inputsHash).isEqualTo("inputs-2")
        assertThat(stored.availabilityHash).isEqualTo("availability-2")
        assertThat(stored.generatedFromFingerprintVersion).isEqualTo(PlanningFingerprints.VERSION)
        assertThat(stored.generatedFromFingerprint)
            .isEqualTo(PlanningFingerprints.of(profile()).hash)
        assertThat(stored.generatedFromProfileSnapshotJson).isNotNull()
        assertThat(stored.lastEvaluatedFingerprintVersion).isEqualTo(PlanningFingerprints.VERSION)
        assertThat(stored.lastEvaluatedFingerprint)
            .isEqualTo(PlanningFingerprints.of(profile()).hash)
        assertThat(stored.temporalContextHash)
            .isEqualTo(PlanningFingerprints.temporalContextHash(profile()))
        assertThat(stored.plan.createdOn).isEqualTo(monday)
        assertThat(stored.plan.weeklyMinutes).isEqualTo(140)
        assertThat(stored.plan.longRunMinutes).isEqualTo(45)

        val sessions = stored.plan.sessions.associateBy { it.date }
        assertThat(sessions[monday]?.durationMin).isEqualTo(40)
        assertThat(sessions[today]?.title).isEqualTo("Qualidade de hoje")
        assertThat(sessions[monday.plusDays(3)]?.durationMin).isEqualTo(25)
        assertThat(sessions[monday.plusDays(4)]?.durationMin).isEqualTo(45)

        val latest = repository.getLatestRevision(monday)!!
        assertThat(latest.fromVersion).isEqualTo(1)
        assertThat(latest.toVersion).isEqualTo(2)
        assertThat(latest.replacedSessions.map { it.date })
            .containsExactly(monday.plusDays(3), monday.plusDays(4))
        assertThat(latest.replacedSessions.first { it.date == monday.plusDays(3) }.durationMin)
            .isEqualTo(30)
        assertThat(latest.replacedSessions.first { it.date == monday.plusDays(3) }.status)
            .isEqualTo(SessionStatus.PLANNED)

        val revision = database.weeklyPlanRevisionDao().get(monday.toString(), 2)!!
        assertThat(revision.fromVersion).isEqualTo(1)
        assertThat(revision.fromInputsHash).isNull()
        assertThat(revision.toInputsHash).isEqualTo("inputs-2")
        assertThat(revision.fromAvailabilityHash).isNull()
        assertThat(revision.toAvailabilityHash).isEqualTo("availability-2")
        assertThat(revision.fromFingerprintVersion).isNull()
        assertThat(revision.fromFingerprint).isNull()
        assertThat(revision.fromProfileSnapshotJson).isNull()
        assertThat(revision.fromTemporalContextHash).isNull()
        assertThat(revision.toFingerprintVersion).isEqualTo(PlanningFingerprints.VERSION)
        assertThat(revision.toFingerprint).isEqualTo(PlanningFingerprints.of(profile()).hash)
        assertThat(revision.toProfileSnapshotJson).contains("\"treadmillAccess\"")
        assertThat(revision.toTemporalContextHash)
            .isEqualTo(PlanningFingerprints.temporalContextHash(profile()))
        assertThat(
            revision.generatorVersion,
        ).isEqualTo(com.meucoach.core.domain.prescription.WeeklyPlanGenerator.ENGINE_VERSION)
        assertThat(revision.trigger).isEqualTo(ReplanTrigger.USER_REQUEST.name)
        assertThat(revision.reason).isEqualTo(suggestion().rationale)
        assertThat(JSONObject(revision.previousPlanJson).getInt("version")).isEqualTo(1)
        assertThat(JSONArray(revision.replacedSessionsJson).length()).isEqualTo(2)
    }

    @Test
    fun `recalculates weekly aggregates from the merged sessions`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())
        val inflated = candidateWeek().copy(
            weeklyMinutes = 999,
            longRunMinutes = 999,
            qualityCount = 9,
        )

        val outcome = repository.applyReplan(
            suggestion = suggestion(),
            candidate = inflated,
            today = today,
        )

        assertThat(outcome).isInstanceOf(ReplanApplyOutcome.Applied::class.java)
        val stored = repository.getWeek(monday)!!
        assertThat(stored.weeklyMinutes).isEqualTo(140)
        assertThat(stored.longRunMinutes).isEqualTo(45)
        assertThat(stored.qualityCount).isEqualTo(1)
    }

    @Test
    fun `rejects a stale version without touching the plan`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())

        val outcome = repository.applyReplan(
            suggestion = suggestion(expectedVersion = 2),
            candidate = candidateWeek(),
            today = today,
        )

        assertThat(outcome).isEqualTo(
            ReplanApplyOutcome.Failed(
                ReplanApplyFailure.STALE_VERSION,
                "O plano mudou desde esta sugestão. Avalie novamente.",
            ),
        )
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(1)
        assertThat(repository.getWeek(monday)).isEqualTo(revisionWeek())
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `rejects inputs recomputed after the suggestion`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())

        val outcome = repository.applyReplan(
            suggestion = suggestion(),
            candidate = candidateWeek(),
            today = today,
            currentInputsHash = "other-inputs",
        )

        assertThat(outcome).isEqualTo(
            ReplanApplyOutcome.Failed(
                ReplanApplyFailure.STALE_INPUTS,
                "Os dados usados na sugestão mudaram. Avalie novamente.",
            ),
        )
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(1)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `rejects a stale availability baseline without touching the plan`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())
        val first = repository.applyReplan(
            suggestion = suggestion(),
            candidate = candidateWeek(),
            today = today,
            currentInputsHash = "inputs-2",
        )
        assertThat(first).isInstanceOf(ReplanApplyOutcome.Applied::class.java)

        val outcome = repository.applyReplan(
            suggestion = suggestion(expectedVersion = 2, expectedAvailabilityHash = "old-baseline"),
            candidate = candidateWeek(),
            today = today,
        )

        assertThat(outcome).isEqualTo(
            ReplanApplyOutcome.Failed(
                ReplanApplyFailure.STALE_AVAILABILITY,
                "Sua disponibilidade mudou desde esta sugestão. Avalie novamente.",
            ),
        )
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(2)
        assertThat(database.weeklyPlanRevisionDao().getAll()).hasSize(1)
    }

    @Test
    fun `a new revision is not blocked by the previous version input hash`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())
        repository.applyReplan(
            suggestion = suggestion(),
            candidate = candidateWeek(),
            today = today,
            currentInputsHash = "inputs-2",
        )

        val second = repository.applyReplan(
            suggestion = suggestion(expectedVersion = 2, expectedInputsHash = "inputs-3"),
            candidate = candidateWeek().copy(rationale = "Revisão com novos dados."),
            today = today,
            currentInputsHash = "inputs-3",
        )

        assertThat(second).isInstanceOf(ReplanApplyOutcome.Applied::class.java)
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(3)
        assertThat(repository.getWeekRecord(monday)?.inputsHash).isEqualTo("inputs-3")
        assertThat(database.weeklyPlanRevisionDao().getAll()).hasSize(2)
    }

    @Test
    fun `never replaces a future done or closed session`(): Unit = runBlocking {
        val doneDate = monday.plusDays(3)
        val closedDate = monday.plusDays(4)
        repository.saveWeek(revisionWeek())
        executions.recordManualExecution(
            com.meucoach.core.data.db.entity.plannedSessionId(monday, doneDate),
            durationMin = 30,
            rpe = 5,
        )
        executions.closeSession(
            com.meucoach.core.data.db.entity.plannedSessionId(monday, closedDate),
            SessionClosureReason.USER_SKIPPED,
        )
        val before = repository.getWeek(monday)

        val outcome = repository.applyReplan(
            suggestion = suggestion(),
            candidate = candidateWeek(),
            today = today,
        )

        assertThat(outcome).isEqualTo(
            ReplanApplyOutcome.Failed(
                ReplanApplyFailure.PROTECTED_CONFLICT,
                "Uma sessão já concluída ou encerrada seria alterada; nada foi aplicado.",
            ),
        )
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(1)
        assertThat(repository.getWeek(monday)).isEqualTo(before)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `rolls back the whole revision when a candidate insert conflicts`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())
        val duplicated = candidateWeek().copy(
            sessions = listOf(
                session(monday.plusDays(3), WorkoutType.EASY, 25, "Fácil A"),
                session(monday.plusDays(3), WorkoutType.EASY, 26, "Fácil B"),
                session(monday.plusDays(4), WorkoutType.LONG, 45, "Longão"),
            ),
            weeklyMinutes = 96,
        )

        val outcome = repository.applyReplan(
            suggestion = suggestion(),
            candidate = duplicated,
            today = today,
        )

        assertThat(outcome).isEqualTo(
            ReplanApplyOutcome.Failed(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "A revisão conflitou com o estado atual; nada foi alterado.",
            ),
        )
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(1)
        assertThat(repository.getWeek(monday)).isEqualTo(revisionWeek())
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `undo restores the replaced future as a new append-only revision`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())
        repository.applyReplan(
            suggestion = suggestion(),
            candidate = candidateWeek(),
            today = today,
            currentInputsHash = "inputs-2",
        )

        val outcome = repository.undoReplan(monday, today, expectedVersion = 2)

        assertThat(outcome).isInstanceOf(ReplanUndoOutcome.Applied::class.java)
        assertThat((outcome as ReplanUndoOutcome.Applied).version).isEqualTo(3)
        val stored = repository.getWeek(monday)!!
        assertThat(stored.sessions).isEqualTo(revisionWeek().sessions)
        assertThat(stored.weeklyMinutes).isEqualTo(150)
        assertThat(stored.longRunMinutes).isEqualTo(50)
        assertThat(stored.qualityCount).isEqualTo(1)
        val record = repository.getWeekRecord(monday)!!
        assertThat(record.version).isEqualTo(3)
        assertThat(record.revisionReason).isEqualTo(TrainingPlanRepository.UNDO_REASON)
        assertThat(record.inputsHash).isNull()
        val revisions = database.weeklyPlanRevisionDao().getAll()
        assertThat(revisions).hasSize(2)
        val undo = revisions.last()
        assertThat(undo.trigger).isEqualTo(TrainingPlanRepository.UNDO_TRIGGER)
        assertThat(undo.fromVersion).isEqualTo(2)
        assertThat(undo.toVersion).isEqualTo(3)
        assertThat(undo.reason).isEqualTo(TrainingPlanRepository.UNDO_REASON)
        assertThat(JSONArray(undo.replacedSessionsJson).length()).isEqualTo(2)
        assertThat(JSONObject(undo.previousPlanJson).getInt("version")).isEqualTo(2)
    }

    @Test
    fun `undo refuses to overwrite a future done session`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())
        repository.applyReplan(
            suggestion = suggestion(),
            candidate = candidateWeek(),
            today = today,
            currentInputsHash = "inputs-2",
        )
        executions.recordManualExecution(
            com.meucoach.core.data.db.entity.plannedSessionId(monday, monday.plusDays(4)),
            durationMin = 45,
            rpe = 5,
        )
        val before = repository.getWeek(monday)

        val outcome = repository.undoReplan(monday, today, expectedVersion = 2)

        assertThat(outcome).isEqualTo(
            ReplanUndoOutcome.Failed(
                ReplanApplyFailure.PROTECTED_CONFLICT,
                "Uma sessão já concluída ou encerrada seria alterada; nada foi desfeito.",
            ),
        )
        assertThat(repository.getWeek(monday)).isEqualTo(before)
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(2)
        assertThat(database.weeklyPlanRevisionDao().getAll()).hasSize(1)
    }

    @Test
    fun `undo is stale when the week version moved`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())
        repository.applyReplan(
            suggestion = suggestion(),
            candidate = candidateWeek(),
            today = today,
            currentInputsHash = "inputs-2",
        )
        val before = repository.getWeek(monday)

        val outcome = repository.undoReplan(monday, today, expectedVersion = 1)

        assertThat(outcome).isEqualTo(
            ReplanUndoOutcome.Failed(
                ReplanApplyFailure.STALE_VERSION,
                "O plano mudou desde este ajuste. Nada foi desfeito.",
            ),
        )
        assertThat(repository.getWeek(monday)).isEqualTo(before)
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(2)
        assertThat(database.weeklyPlanRevisionDao().getAll()).hasSize(1)
    }

    @Test
    fun `undo without an accepted revision does nothing`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())

        val outcome = repository.undoReplan(monday, today, expectedVersion = 1)

        assertThat(outcome).isEqualTo(
            ReplanUndoOutcome.Failed(
                ReplanApplyFailure.NOTHING_TO_UNDO,
                "Não há ajuste para desfazer nesta semana.",
            ),
        )
        assertThat(repository.getWeek(monday)).isEqualTo(revisionWeek())
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(1)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `a second undo has nothing left to undo`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())
        repository.applyReplan(
            suggestion = suggestion(),
            candidate = candidateWeek(),
            today = today,
            currentInputsHash = "inputs-2",
        )
        repository.undoReplan(monday, today, expectedVersion = 2)

        val outcome = repository.undoReplan(monday, today, expectedVersion = 3)

        assertThat(outcome).isEqualTo(
            ReplanUndoOutcome.Failed(
                ReplanApplyFailure.NOTHING_TO_UNDO,
                "Não há ajuste para desfazer nesta semana.",
            ),
        )
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(3)
        assertThat(database.weeklyPlanRevisionDao().getAll()).hasSize(2)
    }

    @Test
    fun `checkpoint advances without changing provenance or version`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())
        val fingerprint = PlanningFingerprints.of(profile())
        val checkpoint = PlanEvaluationCheckpoint(
            fingerprintVersion = fingerprint.version,
            fingerprint = fingerprint.hash,
            profileSnapshot = fingerprint.snapshot,
            temporalContextHash = PlanningFingerprints.temporalContextHash(profile()),
            availabilityHash = "availability-1",
        )

        assertThat(repository.captureEvaluationCheckpoint(monday, expectedVersion = 1, checkpoint = checkpoint))
            .isTrue()
        assertThat(repository.captureEvaluationCheckpoint(monday, expectedVersion = 2, checkpoint = checkpoint))
            .isFalse()

        val stored = repository.getWeekRecord(monday)!!
        assertThat(stored.version).isEqualTo(1)
        assertThat(stored.generatedFromFingerprint).isNull()
        assertThat(stored.generatedFromProfileSnapshotJson).isNull()
        assertThat(stored.lastEvaluatedFingerprintVersion).isEqualTo(PlanningFingerprints.VERSION)
        assertThat(stored.lastEvaluatedFingerprint).isEqualTo(fingerprint.hash)
        assertThat(stored.temporalContextHash)
            .isEqualTo(PlanningFingerprints.temporalContextHash(profile()))
        assertThat(stored.availabilityHash).isEqualTo("availability-1")
    }

    @Test
    fun `checkpoint persists race context and legacy null does not erase it`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())
        val fingerprint = PlanningFingerprints.of(profile())
        val base = PlanEvaluationCheckpoint(
            fingerprintVersion = fingerprint.version,
            fingerprint = fingerprint.hash,
            profileSnapshot = fingerprint.snapshot,
            temporalContextHash = PlanningFingerprints.temporalContextHash(profile()),
            availabilityHash = "availability-1",
            raceContextHash = "race-1",
        )

        assertThat(repository.captureEvaluationCheckpoint(monday, expectedVersion = 1, checkpoint = base))
            .isTrue()
        assertThat(repository.getWeekRecord(monday)?.lastEvaluatedRaceContextHash).isEqualTo("race-1")

        assertThat(
            repository.captureEvaluationCheckpoint(
                monday,
                expectedVersion = 1,
                checkpoint = base.copy(raceContextHash = null),
            ),
        ).isTrue()
        assertThat(repository.getWeekRecord(monday)?.lastEvaluatedRaceContextHash).isEqualTo("race-1")
    }

    @Test
    fun `apply undo and re-save preserve the evaluated race context checkpoint`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())

        val applied = repository.applyReplan(
            suggestion = suggestion(raceContextHash = "race-2"),
            candidate = candidateWeek(),
            today = today,
            currentInputsHash = "inputs-2",
        )
        assertThat(applied).isInstanceOf(ReplanApplyOutcome.Applied::class.java)
        val accepted = repository.getWeekRecord(monday)!!
        assertThat(accepted.lastEvaluatedRaceContextHash).isEqualTo("race-2")

        repository.saveWeek(accepted.plan)
        assertThat(repository.getWeekRecord(monday)?.lastEvaluatedRaceContextHash).isEqualTo("race-2")

        val undone = repository.undoReplan(monday, today, expectedVersion = 2)
        assertThat(undone).isInstanceOf(ReplanUndoOutcome.Applied::class.java)
        assertThat(repository.getWeekRecord(monday)?.lastEvaluatedRaceContextHash).isEqualTo("race-2")
    }

    @Test
    fun `anticipation persists the evaluated race context checkpoint`(): Unit = runBlocking {
        repository.saveWeek(anticipationWeek())

        val outcome = repository.applySessionAnticipation(
            suggestion = anticipationSuggestion(raceContextHash = "race-anticipation"),
            candidate = anticipationCandidate(),
            today = friday,
            currentInputsHash = "inputs-2",
        )

        assertThat(outcome).isInstanceOf(ReplanApplyOutcome.Applied::class.java)
        assertThat(repository.getWeekRecord(monday)?.lastEvaluatedRaceContextHash)
            .isEqualTo("race-anticipation")
    }

    @Test
    fun `rejects a suggestion when the profile changed after evaluation`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())

        val outcome = repository.applyReplan(
            suggestion = suggestion(expectedFingerprint = "another-profile"),
            candidate = candidateWeek(),
            today = today,
            currentInputsHash = "inputs-2",
        )

        assertThat(outcome).isEqualTo(
            ReplanApplyOutcome.Failed(
                ReplanApplyFailure.STALE_PROFILE,
                "O perfil ou o fuso mudou desde esta sugestão. Avalie novamente.",
            ),
        )
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(1)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `rejects a suggestion when the temporal context changed after evaluation`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())

        val outcome = repository.applyReplan(
            suggestion = suggestion(expectedTemporalContextHash = "another-zone"),
            candidate = candidateWeek(),
            today = today,
            currentInputsHash = "inputs-2",
        )

        assertThat(outcome).isEqualTo(
            ReplanApplyOutcome.Failed(
                ReplanApplyFailure.STALE_PROFILE,
                "O perfil ou o fuso mudou desde esta sugestão. Avalie novamente.",
            ),
        )
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(1)
    }

    @Test
    fun `re-saving the week preserves the accepted fingerprint metadata`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())
        repository.applyReplan(
            suggestion = suggestion(),
            candidate = candidateWeek(),
            today = today,
            currentInputsHash = "inputs-2",
        )
        val before = repository.getWeekRecord(monday)!!

        repository.saveWeek(before.plan)

        val after = repository.getWeekRecord(monday)!!
        assertThat(after.version).isEqualTo(2)
        assertThat(after.generatedFromFingerprint).isEqualTo(before.generatedFromFingerprint)
        assertThat(after.generatedFromProfileSnapshotJson)
            .isEqualTo(before.generatedFromProfileSnapshotJson)
        assertThat(after.lastEvaluatedFingerprint).isEqualTo(before.lastEvaluatedFingerprint)
        assertThat(after.temporalContextHash).isEqualTo(before.temporalContextHash)
    }

    @Test
    fun `captures a legacy availability baseline only while it is unknown`(): Unit = runBlocking {
        repository.saveWeek(revisionWeek())

        assertThat(repository.captureAvailabilityBaseline(monday, "availability-1")).isTrue()
        assertThat(repository.captureAvailabilityBaseline(monday, "availability-2")).isFalse()

        val stored = repository.getWeekRecord(monday)!!
        assertThat(stored.version).isEqualTo(1)
        assertThat(stored.availabilityHash).isEqualTo("availability-1")
        assertThat(stored.revisionReason).isNull()
    }

    @Test
    fun `applies an anticipation to today and records previous rest and origin`(): Unit = runBlocking {
        repository.saveWeek(anticipationWeek())

        val outcome = repository.applySessionAnticipation(
            suggestion = anticipationSuggestion(),
            candidate = anticipationCandidate(),
            today = friday,
            currentInputsHash = "inputs-2",
        )

        assertThat(outcome).isInstanceOf(ReplanApplyOutcome.Applied::class.java)
        assertThat((outcome as ReplanApplyOutcome.Applied).version).isEqualTo(2)
        val stored = repository.getWeek(monday)!!
        val byDate = stored.sessions.associateBy { it.date }
        assertThat(byDate[friday]?.type).isEqualTo(WorkoutType.QUALITY)
        assertThat(byDate[friday]?.title).isEqualTo("Tempo")
        assertThat(byDate[friday]?.durationMin).isEqualTo(40)
        assertThat(byDate[friday]?.status).isEqualTo(SessionStatus.PLANNED)
        assertThat(byDate[saturday]).isNull()
        assertThat(stored.weeklyMinutes).isEqualTo(120)
        assertThat(stored.qualityCount).isEqualTo(1)
        val record = repository.getWeekRecord(monday)!!
        assertThat(record.version).isEqualTo(2)
        assertThat(record.inputsHash).isEqualTo("inputs-2")
        assertThat(record.revisionReason).isEqualTo(anticipationSuggestion().rationale)
        val latest = repository.getLatestRevision(monday)!!
        assertThat(latest.trigger).isEqualTo(TrainingPlanRepository.ANTICIPATION_TRIGGER)
        assertThat(latest.fromVersion).isEqualTo(1)
        assertThat(latest.toVersion).isEqualTo(2)
        assertThat(latest.replacedSessions.map { it.date }).containsExactly(friday, saturday)
        assertThat(latest.replacedSessions.first { it.date == friday }.type).isEqualTo(WorkoutType.REST)
        assertThat(latest.replacedSessions.first { it.date == saturday }.type).isEqualTo(WorkoutType.QUALITY)
    }

    @Test
    fun `applies an anticipation to a day without a row and undo removes it`(): Unit = runBlocking {
        val withoutFriday = anticipationWeek().copy(
            sessions = anticipationWeek().sessions.filterNot { it.date == friday },
        )
        repository.saveWeek(withoutFriday)

        val applied = repository.applySessionAnticipation(
            suggestion = anticipationSuggestion(),
            candidate = anticipationCandidate(),
            today = friday,
            currentInputsHash = "inputs-2",
        )
        assertThat(applied).isInstanceOf(ReplanApplyOutcome.Applied::class.java)
        assertThat(repository.getWeek(monday)?.sessions?.any { it.date == friday }).isTrue()
        assertThat(repository.getWeek(monday)?.sessions?.any { it.date == saturday }).isFalse()
        assertThat(repository.getLatestRevision(monday)?.replacedSessions?.map { it.date })
            .containsExactly(saturday)

        val undone = repository.undoSessionAnticipation(monday, friday, expectedVersion = 2)

        assertThat(undone).isInstanceOf(ReplanUndoOutcome.Applied::class.java)
        assertThat(repository.getWeek(monday)?.sessions?.any { it.date == friday }).isFalse()
        assertThat(repository.getWeek(monday)?.sessions?.firstOrNull { it.date == saturday }?.durationMin)
            .isEqualTo(40)
    }

    @Test
    fun `undo anticipation restores the rest row and origin as a new revision`(): Unit = runBlocking {
        repository.saveWeek(anticipationWeek())
        repository.applySessionAnticipation(
            suggestion = anticipationSuggestion(),
            candidate = anticipationCandidate(),
            today = friday,
            currentInputsHash = "inputs-2",
        )

        val outcome = repository.undoSessionAnticipation(monday, friday, expectedVersion = 2)

        assertThat(outcome).isInstanceOf(ReplanUndoOutcome.Applied::class.java)
        assertThat((outcome as ReplanUndoOutcome.Applied).version).isEqualTo(3)
        val stored = repository.getWeek(monday)!!
        val byDate = stored.sessions.associateBy { it.date }
        assertThat(byDate[friday]?.type).isEqualTo(WorkoutType.REST)
        assertThat(byDate[friday]?.durationMin).isNull()
        assertThat(byDate[saturday]?.type).isEqualTo(WorkoutType.QUALITY)
        assertThat(byDate[saturday]?.durationMin).isEqualTo(40)
        assertThat(stored.weeklyMinutes).isEqualTo(120)
        val record = repository.getWeekRecord(monday)!!
        assertThat(record.version).isEqualTo(3)
        assertThat(record.revisionReason).isEqualTo(TrainingPlanRepository.ANTICIPATION_UNDO_REASON)
        assertThat(record.inputsHash).isNull()
        val revisions = database.weeklyPlanRevisionDao().getAll()
        assertThat(revisions).hasSize(2)
        val undo = revisions.last()
        assertThat(undo.trigger).isEqualTo(TrainingPlanRepository.UNDO_TRIGGER)
        assertThat(undo.toVersion).isEqualTo(3)
        assertThat(undo.reason).isEqualTo(TrainingPlanRepository.ANTICIPATION_UNDO_REASON)
        assertThat(JSONArray(undo.replacedSessionsJson).length()).isEqualTo(1)
        assertThat(JSONObject(undo.previousPlanJson).getInt("version")).isEqualTo(2)
    }

    @Test
    fun `generic undo refuses to rewrite an anticipation`(): Unit = runBlocking {
        repository.saveWeek(anticipationWeek())
        repository.applySessionAnticipation(
            suggestion = anticipationSuggestion(),
            candidate = anticipationCandidate(),
            today = friday,
            currentInputsHash = "inputs-2",
        )
        val before = repository.getWeek(monday)

        val outcome = repository.undoReplan(monday, friday, expectedVersion = 2)

        assertThat(outcome).isEqualTo(
            ReplanUndoOutcome.Failed(
                ReplanApplyFailure.NOTHING_TO_UNDO,
                "Use 'Cancelar antecipação' para desfazer este movimento.",
            ),
        )
        assertThat(repository.getWeek(monday)).isEqualTo(before)
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(2)
    }

    @Test
    fun `undo anticipation is protected after today is completed`(): Unit = runBlocking {
        repository.saveWeek(anticipationWeek())
        repository.applySessionAnticipation(
            suggestion = anticipationSuggestion(),
            candidate = anticipationCandidate(),
            today = friday,
            currentInputsHash = "inputs-2",
        )
        executions.recordManualExecution(
            com.meucoach.core.data.db.entity.plannedSessionId(monday, friday),
            durationMin = 40,
            rpe = 5,
        )
        val before = repository.getWeek(monday)

        val outcome = repository.undoSessionAnticipation(monday, friday, expectedVersion = 2)

        assertThat(outcome).isEqualTo(
            ReplanUndoOutcome.Failed(
                ReplanApplyFailure.PROTECTED_CONFLICT,
                "Não é possível cancelar uma antecipação depois de concluída ou encerrada.",
            ),
        )
        assertThat(repository.getWeek(monday)).isEqualTo(before)
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(2)
    }

    @Test
    fun `anticipation rejects a stale version without touching the plan`(): Unit = runBlocking {
        repository.saveWeek(anticipationWeek())
        val before = repository.getWeek(monday)

        val outcome = repository.applySessionAnticipation(
            suggestion = anticipationSuggestion(expectedVersion = 2),
            candidate = anticipationCandidate(),
            today = friday,
        )

        assertThat(outcome).isEqualTo(
            ReplanApplyOutcome.Failed(
                ReplanApplyFailure.STALE_VERSION,
                "O plano mudou desde esta sugestão. Avalie novamente.",
            ),
        )
        assertThat(repository.getWeek(monday)).isEqualTo(before)
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(1)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `anticipation rejects inputs recomputed after the suggestion`(): Unit = runBlocking {
        repository.saveWeek(anticipationWeek())
        val before = repository.getWeek(monday)

        val outcome = repository.applySessionAnticipation(
            suggestion = anticipationSuggestion(),
            candidate = anticipationCandidate(),
            today = friday,
            currentInputsHash = "other-inputs",
        )

        assertThat(outcome).isEqualTo(
            ReplanApplyOutcome.Failed(
                ReplanApplyFailure.STALE_INPUTS,
                "Os dados usados na sugestão mudaram. Avalie novamente.",
            ),
        )
        assertThat(repository.getWeek(monday)).isEqualTo(before)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `anticipation refuses today with a trainable planned session`(): Unit = runBlocking {
        val withFridayEasy = anticipationWeek().copy(
            sessions = anticipationWeek().sessions
                .filterNot { it.date == friday }
                .plus(session(friday, WorkoutType.EASY, 30, "Fácil de hoje")),
        )
        repository.saveWeek(withFridayEasy)

        val outcome = repository.applySessionAnticipation(
            suggestion = anticipationSuggestion(),
            candidate = anticipationCandidate(),
            today = friday,
        )

        assertThat(outcome).isEqualTo(
            ReplanApplyOutcome.Failed(
                ReplanApplyFailure.PROTECTED_CONFLICT,
                "Hoje já tem um treino planejado ou encerrado; nada foi alterado.",
            ),
        )
        assertThat(repository.getWeekRecord(monday)?.version).isEqualTo(1)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `anticipation refuses a candidate that changes the origin training`(): Unit = runBlocking {
        repository.saveWeek(anticipationWeek())
        val before = repository.getWeek(monday)
        val changed = anticipationCandidate().copy(
            sessions = anticipationCandidate().sessions.map { session ->
                if (session.date == friday) session.copy(durationMin = 30) else session
            },
        )

        val outcome = repository.applySessionAnticipation(
            suggestion = anticipationSuggestion(),
            candidate = changed,
            today = friday,
        )

        assertThat(outcome).isEqualTo(
            ReplanApplyOutcome.Failed(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "O treino de hoje não corresponde ao conteúdo do dia de origem.",
            ),
        )
        assertThat(repository.getWeek(monday)).isEqualTo(before)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    private fun anticipationWeek() = WeeklyPlan(
        weekStart = monday,
        sessions = listOf(
            session(monday, WorkoutType.EASY, 40, "Fácil de segunda"),
            session(monday.plusDays(2), WorkoutType.EASY, 40, "Fácil de quarta"),
            restSession(friday),
            session(saturday, WorkoutType.QUALITY, 40, "Tempo"),
        ),
        weeklyMinutes = 120,
        longRunMinutes = null,
        qualityCount = 1,
        rationale = "Semana original.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-03"),
        evidenceIds = listOf("EV-PFITZINGER-2008"),
    )

    private fun anticipationCandidate() = WeeklyPlan(
        weekStart = monday,
        sessions = listOf(
            session(monday, WorkoutType.EASY, 40, "Fácil de segunda"),
            session(monday.plusDays(2), WorkoutType.EASY, 40, "Fácil de quarta"),
            session(friday, WorkoutType.QUALITY, 40, "Tempo").copy(
                rationale = "Você moveu de sábado para sexta com o mesmo tempo.",
                ruleIds = listOf("R-PLAN-03", "R-PLAN-13"),
            ),
        ),
        weeklyMinutes = 120,
        longRunMinutes = null,
        qualityCount = 1,
        rationale = "Você moveu o treino de sábado para sexta com o mesmo tempo.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-03", "R-PLAN-13"),
        evidenceIds = listOf("EV-PFITZINGER-2008"),
    )

    private fun anticipationSuggestion(expectedVersion: Int = 1, raceContextHash: String? = null) = ReplanSuggestion(
        weekStart = monday,
        trigger = ReplanTrigger.USER_REQUEST,
        causes = listOf(ReplanCause.DAY_MOVED),
        missedTrainableCount = 0,
        expectedVersion = expectedVersion,
        expectedInputsHash = "inputs-2",
        expectedAvailabilityHash = null,
        availabilityHash = "availability-2",
        expectedFingerprintVersion = PlanningFingerprints.VERSION,
        expectedFingerprint = PlanningFingerprints.of(profile()).hash,
        profileSnapshot = PlanningFingerprints.of(profile()).snapshot,
        expectedTemporalContextHash = PlanningFingerprints.temporalContextHash(profile()),
        rationale = "Você moveu o treino de sábado para sexta com o mesmo tempo.",
        ruleIds = listOf("R-PLAN-03", "R-PLAN-13"),
        evidenceIds = listOf("EV-PFITZINGER-2008"),
        confidence = DataConfidence.MEDIUM,
        intent = ReplanIntent(sessionMove = SessionMove(saturday, friday, targetMinutes = 40)),
        raceContextHash = raceContextHash,
    )

    private fun restSession(date: LocalDate) = PlannedSession(
        date = date,
        type = WorkoutType.REST,
        title = "Descanso",
        durationMin = null,
        rationale = "Descanso.",
        ruleIds = listOf("R-PLAN-03"),
        evidenceIds = listOf("EV-PFITZINGER-2008"),
    )

    private fun revisionWeek() = WeeklyPlan(
        weekStart = monday,
        sessions = listOf(
            session(monday, WorkoutType.EASY, 40, "Fácil de segunda"),
            session(today, WorkoutType.QUALITY, 30, "Qualidade de hoje"),
            session(monday.plusDays(3), WorkoutType.EASY, 30, "Fácil de sexta"),
            session(monday.plusDays(4), WorkoutType.LONG, 50, "Longão"),
        ),
        weeklyMinutes = 150,
        longRunMinutes = 50,
        qualityCount = 1,
        rationale = "Semana original.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-03"),
        evidenceIds = listOf("EV-PFITZINGER-2008"),
    )

    private fun candidateWeek() = WeeklyPlan(
        weekStart = monday,
        sessions = listOf(
            session(monday, WorkoutType.EASY, 40, "Fácil de segunda"),
            session(today, WorkoutType.QUALITY, 30, "Qualidade de hoje"),
            session(monday.plusDays(3), WorkoutType.EASY, 25, "Fácil curto"),
            session(monday.plusDays(4), WorkoutType.LONG, 45, "Longão"),
        ),
        weeklyMinutes = 140,
        longRunMinutes = 45,
        qualityCount = 1,
        rationale = "Semana revisada.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-03"),
        evidenceIds = listOf("EV-PFITZINGER-2008"),
    )

    private fun suggestion(
        expectedVersion: Int = 1,
        expectedInputsHash: String = "inputs-2",
        expectedAvailabilityHash: String? = null,
        expectedFingerprint: String = PlanningFingerprints.of(profile()).hash,
        expectedTemporalContextHash: String = PlanningFingerprints.temporalContextHash(profile()),
        raceContextHash: String? = null,
    ) = ReplanSuggestion(
        weekStart = monday,
        trigger = ReplanTrigger.USER_REQUEST,
        causes = listOf(ReplanCause.USER_REQUEST),
        missedTrainableCount = 0,
        expectedVersion = expectedVersion,
        expectedInputsHash = expectedInputsHash,
        expectedAvailabilityHash = expectedAvailabilityHash,
        availabilityHash = "availability-2",
        expectedFingerprintVersion = PlanningFingerprints.VERSION,
        expectedFingerprint = expectedFingerprint,
        profileSnapshot = PlanningFingerprints.of(profile()).snapshot,
        expectedTemporalContextHash = expectedTemporalContextHash,
        rationale = "Revisão pedida por você.",
        ruleIds = listOf("R-PLAN-03"),
        evidenceIds = listOf("EV-PFITZINGER-2008"),
        confidence = DataConfidence.MEDIUM,
        raceContextHash = raceContextHash,
    )

    private fun profile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        thresholdPace = Pace.fromSecondsPerKm(360),
        lactateThresholdHeartRate = 180,
        experience = Experience.INTERMEDIATE,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(
            mapOf(
                java.time.DayOfWeek.MONDAY to 40,
                java.time.DayOfWeek.WEDNESDAY to 40,
                java.time.DayOfWeek.SATURDAY to 90,
            ),
        ),
    )

    private fun session(date: LocalDate, type: WorkoutType, durationMin: Int, title: String) = PlannedSession(
        date = date,
        type = type,
        title = title,
        durationMin = durationMin,
        rationale = "Base.",
        ruleIds = listOf("R-PLAN-03"),
        evidenceIds = listOf("EV-PFITZINGER-2008"),
    )

    private fun plan(weekStart: LocalDate = monday) = WeeklyPlan(
        weekStart = weekStart,
        sessions = listOf(
            PlannedSession(
                date = weekStart,
                type = WorkoutType.EASY,
                title = "Rodagem",
                durationMin = 40,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01", "R-PLAN-06"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
            PlannedSession(
                date = weekStart.plusDays(5),
                type = WorkoutType.LONG,
                title = "Longão",
                durationMin = 60,
                rationale = "Longo.",
                ruleIds = listOf("R-PLAN-03"),
                evidenceIds = listOf("EV-PFITZINGER-2008"),
            ),
        ),
        weeklyMinutes = 100,
        longRunMinutes = 60,
        qualityCount = 0,
        rationale = "Sem progressão até existir histórico.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-03"),
        evidenceIds = listOf("EV-PFITZINGER-2008"),
    )
}
