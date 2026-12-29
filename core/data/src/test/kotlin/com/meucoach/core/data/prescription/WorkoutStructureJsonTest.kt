package com.meucoach.core.data.prescription

import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStructure
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * C4-14 — JSON codec for the executable structure (ADR 0047 §2.1, ADR 0048).
 *
 * `structureJson` arrives with schema v18; old rows and old exports must decode
 * as `null`, never as an empty structure. Unknown/future payloads are also
 * ignored so a newer writer cannot make an older app prescribe the wrong work.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkoutStructureJsonTest {
    private val intervalStructure = WorkoutStructure(
        warmupMin = 10,
        blocks = listOf(
            WorkoutBlock(
                kind = BlockKind.WORK,
                repetitions = 5,
                workSec = 180,
                recoverySec = 120,
                target = "I",
                note = "3 min fortes, 2 min leves",
            ),
            WorkoutBlock(kind = BlockKind.RECOVERY, workSec = 120, target = "E"),
            WorkoutBlock(kind = BlockKind.STRIDES, repetitions = 4, workSec = 20, recoverySec = 60, target = "RPE"),
        ),
        cooldownMin = 5,
        totalMin = 50,
    )

    @Test
    fun `round-trips the full structure`() {
        val encoded = WorkoutStructureJson.toJson(intervalStructure)
        val decoded = WorkoutStructureJson.fromJson(encoded)

        assertThat(decoded).isEqualTo(intervalStructure)
    }

    @Test
    fun `encoded payload is versioned`() {
        val encoded = WorkoutStructureJson.toJson(intervalStructure)

        assertThat(encoded).contains("\"version\":2")
    }

    @Test
    fun `round-trips blocks without optional fields`() {
        val structure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(WorkoutBlock(kind = BlockKind.WORK, workSec = 600)),
            cooldownMin = 0,
            totalMin = 10,
        )

        val decoded = WorkoutStructureJson.fromJson(WorkoutStructureJson.toJson(structure))

        assertThat(decoded).isEqualTo(structure)
    }

    @Test
    fun `round-trips the Start walk-run marker and walking recovery`() {
        val structure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(kind = BlockKind.WALK, workSec = 300),
                WorkoutBlock(
                    kind = BlockKind.WORK,
                    repetitions = 6,
                    workSec = 60,
                    recoverySec = 120,
                    recoveryKind = BlockKind.WALK,
                ),
                WorkoutBlock(kind = BlockKind.WALK, workSec = 300),
            ),
            cooldownMin = 0,
            totalMin = 28,
            startToRunWeek = 1,
        )

        val decoded = WorkoutStructureJson.fromJson(WorkoutStructureJson.toJson(structure))

        assertThat(decoded).isEqualTo(structure)
        assertThat(decoded?.isStartToRun).isTrue()
        assertThat(decoded?.blocks?.first()?.kind).isEqualTo(BlockKind.WALK)
        assertThat(decoded?.blocks?.get(1)?.recoveryKind).isEqualTo(BlockKind.WALK)
    }

    @Test
    fun `round-trips the low-impact walk marker and legacy payloads decode as runs`() {
        val structure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(kind = BlockKind.WALK, workSec = 2700, target = "RPE 3"),
            ),
            cooldownMin = 0,
            totalMin = 45,
            lowImpact = true,
        )

        val decoded = WorkoutStructureJson.fromJson(WorkoutStructureJson.toJson(structure))

        assertThat(decoded).isEqualTo(structure)
        assertThat(decoded?.lowImpact).isTrue()

        val legacy = WorkoutStructureJson.fromJson(
            """{"version":1,"warmupMin":0,"blocks":[{"kind":"WORK","workSec":600}],"cooldownMin":0,"totalMin":10}""",
        )
        assertThat(legacy?.lowImpact).isFalse()
    }

    @Test
    fun `legacy absent or empty structure decodes as null`() {
        assertThat(WorkoutStructureJson.fromJson(null)).isNull()
        assertThat(WorkoutStructureJson.fromJson("")).isNull()
        assertThat(WorkoutStructureJson.fromJson("   ")).isNull()
        assertThat(WorkoutStructureJson.fromJson("null")).isNull()
    }

    @Test
    fun `malformed json decodes as null`() {
        assertThat(WorkoutStructureJson.fromJson("not-json")).isNull()
        assertThat(WorkoutStructureJson.fromJson("{}")).isNull()
    }

    @Test
    fun `missing required fields decode as null`() {
        assertThat(
            WorkoutStructureJson.fromJson(
                """{"version":1,"warmupMin":0,"blocks":[{"kind":"WORK","workSec":600}],"cooldownMin":0}""",
            ),
        ).isNull()

        assertThat(
            WorkoutStructureJson.fromJson(
                """{"version":1,"warmupMin":0,"blocks":[{"kind":"WORK"}],"cooldownMin":0,"totalMin":10}""",
            ),
        ).isNull()
    }

    @Test
    fun `hand-written payload without optional keys decodes`() {
        val decoded = WorkoutStructureJson.fromJson(
            """{"version":1,"warmupMin":0,"blocks":[{"kind":"WORK","workSec":600}],"cooldownMin":0,"totalMin":10}""",
        )

        assertThat(decoded).isEqualTo(
            WorkoutStructure(
                warmupMin = 0,
                blocks = listOf(WorkoutBlock(kind = BlockKind.WORK, workSec = 600)),
                cooldownMin = 0,
                totalMin = 10,
            ),
        )
    }

    @Test
    fun `unsupported or missing version decodes as null`() {
        assertThat(
            WorkoutStructureJson.fromJson(
                """
                {"version":99,"warmupMin":0,
                 "blocks":[{"kind":"WORK","workSec":600}],
                 "cooldownMin":0,"totalMin":10}
                """.trimIndent(),
            ),
        ).isNull()

        assertThat(
            WorkoutStructureJson.fromJson(
                """
                {"warmupMin":0,
                 "blocks":[{"kind":"WORK","workSec":600}],
                 "cooldownMin":0,"totalMin":10}
                """.trimIndent(),
            ),
        ).isNull()
    }

    @Test
    fun `unknown block kind decodes as null`() {
        assertThat(
            WorkoutStructureJson.fromJson(
                """
                {"version":1,"warmupMin":0,
                 "blocks":[{"kind":"SPRINT","workSec":60}],
                 "cooldownMin":0,"totalMin":10}
                """.trimIndent(),
            ),
        ).isNull()
    }

    @Test
    fun `structure that promises more than the session decodes as null`() {
        assertThat(
            WorkoutStructureJson.fromJson(
                """
                {"version":1,"warmupMin":0,
                 "blocks":[{"kind":"WORK","repetitions":5,"workSec":180}],
                 "cooldownMin":0,"totalMin":10}
                """.trimIndent(),
            ),
        ).isNull()
    }

    @Test
    fun `round-trips a distance block`() {
        val structure = WorkoutStructure(
            warmupMin = 10,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.RACE_PACE,
                    repetitions = 5,
                    workDistanceM = 1_000,
                    workEstSec = 240,
                    recoverySec = 120,
                    target = "GOAL_5K",
                ),
            ),
            cooldownMin = 5,
            totalMin = 45,
        )

        val decoded = WorkoutStructureJson.fromJson(WorkoutStructureJson.toJson(structure))

        assertThat(decoded).isEqualTo(structure)
    }

    @Test
    fun `distance without estimate or with both forms decodes as null`() {
        assertThat(
            WorkoutStructureJson.fromJson(
                """
                {"version":2,"warmupMin":0,
                 "blocks":[{"kind":"RACE_PACE","repetitions":5,"workDistanceM":1000,"target":"GOAL_5K"}],
                 "cooldownMin":0,"totalMin":45}
                """.trimIndent(),
            ),
        ).isNull()

        assertThat(
            WorkoutStructureJson.fromJson(
                """
                {"version":2,"warmupMin":0,
                 "blocks":[{"kind":"WORK","workSec":240,"workDistanceM":1000,"workEstSec":240}],
                 "cooldownMin":0,"totalMin":10}
                """.trimIndent(),
            ),
        ).isNull()
    }

    @Test
    fun `unknown keys are ignored`() {
        val decoded = WorkoutStructureJson.fromJson(
            """
            {"version":1,"warmupMin":0,
             "blocks":[{"kind":"WORK","workSec":600,"future":true}],
             "cooldownMin":0,"totalMin":10,"extra":"ignored"}
            """.trimIndent(),
        )

        assertThat(decoded).isEqualTo(
            WorkoutStructure(
                warmupMin = 0,
                blocks = listOf(WorkoutBlock(kind = BlockKind.WORK, workSec = 600)),
                cooldownMin = 0,
                totalMin = 10,
            ),
        )
    }
}
