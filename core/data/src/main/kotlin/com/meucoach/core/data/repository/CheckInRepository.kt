package com.meucoach.core.data.repository

import androidx.room.withTransaction
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.DailyCheckInEntity
import com.meucoach.core.model.DailyCheckIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate

class CheckInRepository(private val database: MeuCoachDatabase, private val clock: Clock = Clock.systemUTC()) {
    private val dao = database.dailyCheckInDao()

    fun observe(date: LocalDate): Flow<DailyCheckIn?> = dao.observe(date.toString()).map { it?.toModel() }

    fun observeAll(): Flow<List<DailyCheckIn>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    /** True when any check-in row exists, whatever its date. */
    fun observeAny(): Flow<Boolean> = dao.observeAny()

    /** Rows on or after [from] (stored as ISO `yyyy-MM-dd` text), oldest first. */
    fun observeSince(from: LocalDate): Flow<List<DailyCheckIn>> =
        dao.observeSince(from.toString()).map { list -> list.map { it.toModel() } }

    suspend fun get(date: LocalDate): DailyCheckIn? = dao.get(date.toString())?.toModel()

    /** Full history, ordered by date. Used by weekly consolidations. */
    suspend fun getAll(): List<DailyCheckIn> = dao.getAll().map { it.toModel() }

    suspend fun save(checkIn: DailyCheckIn): DailyCheckIn = database.withTransaction {
        val now = clock.millis()
        val createdAt = dao.get(checkIn.date.toString())?.createdAt ?: now
        dao.upsert(checkIn.toEntity(createdAt = createdAt, updatedAt = now))
        checkIn
    }

    suspend fun delete(date: LocalDate): Boolean = dao.delete(date.toString()) > 0

    private fun DailyCheckInEntity.toModel() = DailyCheckIn(
        date = LocalDate.parse(date),
        sleepQuality = sleepQuality,
        fatigue = fatigue,
        soreness = soreness,
        stress = stress,
        illnessOrInjury = illnessOrInjury,
        heatLevel = heatLevel,
        painLevel0to10 = painLevel0to10,
        gaitAltered = gaitAltered,
        painWorseNextDay = painWorseNextDay,
    )

    private fun DailyCheckIn.toEntity(createdAt: Long, updatedAt: Long) = DailyCheckInEntity(
        date = date.toString(),
        sleepQuality = sleepQuality,
        fatigue = fatigue,
        soreness = soreness,
        stress = stress,
        illnessOrInjury = illnessOrInjury,
        heatLevel = heatLevel,
        createdAt = createdAt,
        updatedAt = updatedAt,
        painLevel0to10 = painLevel0to10,
        gaitAltered = gaitAltered,
        painWorseNextDay = painWorseNextDay,
    )
}
