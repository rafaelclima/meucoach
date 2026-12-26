package com.meucoach.app.coach.litert

import kotlinx.coroutines.flow.Flow

/**
 * Engine contract of one Coach Livre answer (ADR 0099 §2.3): the existing
 * [CoachLivreEvent] surface plus [modelId], [warmUp], [cancel] and [answer].
 *
 * [CoachLivreEvent.Done] carries the real provenance of the engine that
 * answered, so the controller persists what actually produced the text
 * instead of deriving a fixed transport from the engine.
 */
interface CoachLivreAnswerEngine {
    val modelId: String

    suspend fun warmUp()

    fun cancel()

    fun answer(request: CoachLivreTurnRequest): Flow<CoachLivreEvent>
}
