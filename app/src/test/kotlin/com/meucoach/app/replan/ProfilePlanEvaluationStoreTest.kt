package com.meucoach.app.replan

import com.meucoach.app.application.EvaluateReplanResult
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class ProfilePlanEvaluationStoreTest {
    @Test
    fun `publish and consume preserve the explicit flag`() {
        val store = ProfilePlanEvaluationStore()
        store.publish(EvaluateReplanResult.NoChange("Sem mudanças."), explicit = true)

        val consumed = store.consume()

        assertThat(consumed?.result).isEqualTo(EvaluateReplanResult.NoChange("Sem mudanças."))
        assertThat(consumed?.explicit).isTrue()
        assertThat(store.result.value).isNull()
    }

    @Test
    fun `automatic evaluations keep explicit false`() {
        val store = ProfilePlanEvaluationStore()
        store.publish(EvaluateReplanResult.NoChange("Sem mudanças."), explicit = false)

        assertThat(store.consume()?.explicit).isFalse()
    }

    @Test
    fun `clear drops the pending evaluation`() {
        val store = ProfilePlanEvaluationStore()
        store.publish(EvaluateReplanResult.NoChange("Sem mudanças."), explicit = true)

        store.clear()

        assertThat(store.consume()).isNull()
    }
}
