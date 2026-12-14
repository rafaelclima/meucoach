package com.meucoach.app.coach

import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.coach.CoachStageContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Read-only stage context for the Coach (ADR 0087). */
interface CoachStageSource {
    val stage: Flow<CoachStageContext>
}

class RoomCoachStageSource(private val store: StartToRunStore) : CoachStageSource {
    override val stage: Flow<CoachStageContext> = store.state.map(CoachStageContext::from)
}

/** Default for source tests that do not exercise the Start phase. */
object StandardCoachStageSource : CoachStageSource {
    override val stage: Flow<CoachStageContext> = flowOf(CoachStageContext.STANDARD)
}
