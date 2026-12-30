package com.meucoach.core.data.repository

import androidx.room.withTransaction
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.profile.toEntity
import com.meucoach.core.data.profile.toModel
import com.meucoach.core.model.AthleteProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock

/** Single local athlete profile, stored next to the activities. */
class ProfileRepository(private val database: MeuCoachDatabase, private val clock: Clock = Clock.systemUTC()) {
    private val dao = database.profileDao()

    fun observeProfile(): Flow<AthleteProfile?> = dao.observe().map { it?.toModel() }

    suspend fun getProfile(): AthleteProfile? = dao.get()?.toModel()

    suspend fun saveProfile(profile: AthleteProfile): AthleteProfile = database.withTransaction {
        val now = clock.millis()
        val existing = dao.get()
        val createdAt = existing?.takeIf { it.id == profile.id }?.createdAt ?: now
        // The profile is a singleton; replacing the row keeps the schema simple.
        dao.deleteAll()
        dao.upsert(profile.toEntity(createdAt = createdAt, updatedAt = now))
        profile
    }

    /**
     * Atomic read-modify-write of the singleton profile. The read and the write
     * share one transaction, so two near-simultaneous updates (e.g. max and
     * resting heart-rate confirmations) never overwrite each other. Returns
     * null when there is no persisted profile to update.
     */
    suspend fun updateProfile(transform: (AthleteProfile) -> AthleteProfile): AthleteProfile? =
        database.withTransaction {
            val now = clock.millis()
            val existing = dao.get() ?: return@withTransaction null
            val updated = transform(existing.toModel())
            val createdAt = existing.takeIf { it.id == updated.id }?.createdAt ?: now
            dao.deleteAll()
            dao.upsert(updated.toEntity(createdAt = createdAt, updatedAt = now))
            updated
        }

    suspend fun deleteProfile(): Int = dao.deleteAll()
}
