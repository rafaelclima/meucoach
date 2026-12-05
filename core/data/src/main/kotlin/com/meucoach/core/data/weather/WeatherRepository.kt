package com.meucoach.core.data.weather

import com.meucoach.core.data.db.dao.WeatherSnapshotDao
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Coordinates
import com.meucoach.core.model.WeatherForecast
import com.meucoach.core.model.WeatherSnapshot
import com.meucoach.core.model.weatherCoordinates
import com.meucoach.core.model.weatherLocationKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Injectable opt-in boundary; the real preference UI arrives in A5. */
fun interface WeatherSettings {
    fun isEnabled(): Boolean
}

/** Age buckets used by the UI and by the check-in pre-fill. */
enum class WeatherFreshness {
    /** Age up to 3 h: refresh does not hit the network. */
    FRESH,

    /** Age up to 6 h: still valid for pre-filling the check-in. */
    RECENT,

    /** Age up to 24 h: visual context only, always labelled. */
    STALE,
}

/** Weather cache ages from ADR 0079. */
object WeatherCachePolicy {
    const val FRESH_MAX_AGE_SEC: Long = 3 * 60 * 60
    const val PREFILL_MAX_AGE_SEC: Long = 6 * 60 * 60
    const val VISUAL_MAX_AGE_SEC: Long = 24 * 60 * 60
    const val RETENTION_SEC: Long = 90L * 24 * 60 * 60
    const val PREFERRED_TIME_GRACE_SEC: Long = 60 * 60

    internal const val CACHE_PAST_SEC: Long = 24 * 60 * 60
    internal const val CACHE_FUTURE_SEC: Long = 48 * 60 * 60

    fun freshness(ageSec: Long): WeatherFreshness = when {
        ageSec <= FRESH_MAX_AGE_SEC -> WeatherFreshness.FRESH
        ageSec <= PREFILL_MAX_AGE_SEC -> WeatherFreshness.RECENT
        else -> WeatherFreshness.STALE
    }
}

/** Result of a cache-first weather lookup. */
sealed interface WeatherResult {
    data class Available(
        val forecast: WeatherForecast,
        val chosen: WeatherSnapshot?,
        val ageSec: Long,
        val freshness: WeatherFreshness,
        val fromCache: Boolean,
        val timezone: String,
    ) : WeatherResult {
        val locationKey: String get() = forecast.locationKey

        /** A missing chosen hour never pre-fills the check-in. */
        val canPrefill: Boolean
            get() = chosen != null && ageSec <= WeatherCachePolicy.PREFILL_MAX_AGE_SEC
    }

    /** Opt-in is off; no request was made. */
    data object Disabled : WeatherResult

    /** No valid cache and no forecast; the check-in keeps its normal path. */
    data object Unavailable : WeatherResult
}

/**
 * Cache-first weather repository (ADR 0079, P2-07a).
 *
 * Order of checks: opt-in, city coordinates, cache freshness, network. A fresh
 * cache never hits the network; a network failure uses a cache up to 24 h old
 * and otherwise returns [WeatherResult.Unavailable]. Nothing here feeds the
 * deterministic engine.
 */
class WeatherRepository(
    private val api: WeatherApi,
    private val dao: WeatherSnapshotDao,
    private val settings: WeatherSettings,
    private val clock: Clock = Clock.systemUTC(),
) {
    /** Reads the cache only; never touches the network. */
    suspend fun cached(profile: AthleteProfile): WeatherResult = withContext(Dispatchers.IO) {
        val context = requestContext(profile) ?: return@withContext unavailableOrDisabled()
        val now = clock.instant()
        val cache = readCache(context, now)
        cache?.toResult(context, now) ?: if (settings.isEnabled()) WeatherResult.Unavailable else WeatherResult.Disabled
    }

    /** Returns a fresh cache or fetches a new 48 h forecast. */
    suspend fun refresh(profile: AthleteProfile): WeatherResult = withContext(Dispatchers.IO) {
        val context = requestContext(profile) ?: return@withContext unavailableOrDisabled()
        val now = clock.instant()
        val cache = readCache(context, now)
        if (cache != null && cache.ageSec <= WeatherCachePolicy.FRESH_MAX_AGE_SEC) {
            return@withContext cache.toResult(context, now)
        }

        val fetched = try {
            api.forecast(WeatherRequest(context.coordinates, context.timezone))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            WeatherFetchResult.Unavailable
        }

        when (fetched) {
            is WeatherFetchResult.Success -> {
                dao.replace(fetched.hours.map { it.toEntity() })
                val forecast = WeatherForecast(
                    locationKey = context.locationKey,
                    fetchedAtEpochSec = fetched.hours.first().fetchedAtEpochSec,
                    hours = fetched.hours.sortedBy { it.validAtEpochSec },
                )
                WeatherResult.Available(
                    forecast = forecast,
                    chosen = chooseHour(forecast, context, now),
                    ageSec = 0,
                    freshness = WeatherFreshness.FRESH,
                    fromCache = false,
                    timezone = context.timezone,
                )
            }

            WeatherFetchResult.Unavailable -> cache?.toResult(context, now) ?: WeatherResult.Unavailable
        }
    }

    /** Opt-out/reset: removes every cached forecast. */
    suspend fun clear(): Int = withContext(Dispatchers.IO) { dao.deleteAll() }

    /** Startup/reset retention: drops snapshots older than 90 days. */
    suspend fun pruneOld(): Int =
        pruneBefore(clock.instant().minusSeconds(WeatherCachePolicy.RETENTION_SEC).epochSecond)

    suspend fun pruneBefore(cutoffEpochSec: Long): Int = withContext(Dispatchers.IO) {
        require(cutoffEpochSec >= 0) { "Weather prune cutoff must not be negative" }
        dao.pruneBefore(cutoffEpochSec)
    }

    private suspend fun requestContext(profile: AthleteProfile): RequestContext? {
        if (!settings.isEnabled()) return null
        val coordinates = profile.weatherCoordinates() ?: return null
        val zone = runCatching { ZoneId.of(profile.timezone) }.getOrNull() ?: return null
        return RequestContext(
            coordinates = coordinates,
            timezone = profile.timezone,
            zone = zone,
            locationKey = weatherLocationKey(coordinates.latitude, coordinates.longitude),
            preferredTrainingTimeMinutes = profile.preferredTrainingTimeMinutes,
        )
    }

    private fun unavailableOrDisabled(): WeatherResult =
        if (settings.isEnabled()) WeatherResult.Unavailable else WeatherResult.Disabled

    private suspend fun readCache(context: RequestContext, now: Instant): CachedForecast? {
        val rows = dao
            .range(
                locationKey = context.locationKey,
                fromEpochSec = now.minusSeconds(WeatherCachePolicy.CACHE_PAST_SEC).epochSecond,
                toEpochSec = now.plusSeconds(WeatherCachePolicy.CACHE_FUTURE_SEC).epochSecond,
            )
            // The key is only lat/lon. A zone change invalidates the rows even
            // when the city centroid is the same.
            .filter { it.timezone == context.timezone }
        if (rows.isEmpty()) return null

        val fetchedAt = rows.maxOf { it.fetchedAtEpochSec }
        val ageSec = (now.epochSecond - fetchedAt).coerceAtLeast(0)
        if (ageSec > WeatherCachePolicy.VISUAL_MAX_AGE_SEC) return null

        val hours = rows.map { it.toModel() }.sortedBy { it.validAtEpochSec }
        return CachedForecast(
            forecast = WeatherForecast(context.locationKey, fetchedAt, hours),
            ageSec = ageSec,
        )
    }

    private fun chooseHour(forecast: WeatherForecast, context: RequestContext, now: Instant): WeatherSnapshot? =
        forecast.nearestTo(
            weatherTargetEpochSec(
                preferredTrainingTimeMinutes = context.preferredTrainingTimeMinutes,
                now = now,
                zone = context.zone,
            ),
        )

    private fun CachedForecast.toResult(context: RequestContext, now: Instant): WeatherResult.Available =
        WeatherResult.Available(
            forecast = forecast,
            chosen = chooseHour(forecast, context, now),
            ageSec = ageSec,
            freshness = WeatherCachePolicy.freshness(ageSec),
            fromCache = true,
            timezone = context.timezone,
        )

    private data class CachedForecast(val forecast: WeatherForecast, val ageSec: Long)

    private data class RequestContext(
        val coordinates: Coordinates,
        val timezone: String,
        val zone: ZoneId,
        val locationKey: String,
        val preferredTrainingTimeMinutes: Int?,
    )
}

/**
 * Hour used for the forecast selection.
 *
 * The usual training time wins while it is at most 60 minutes in the past;
 * afterwards (and without a usual time) the current instant is used.
 */
internal fun weatherTargetEpochSec(preferredTrainingTimeMinutes: Int?, now: Instant, zone: ZoneId): Long {
    if (preferredTrainingTimeMinutes == null) return now.epochSecond
    require(preferredTrainingTimeMinutes in 0 until 24 * 60) { "Preferred training time out of range" }
    val preferred = now
        .atZone(zone)
        .toLocalDate()
        .atStartOfDay(zone)
        .plusMinutes(preferredTrainingTimeMinutes.toLong())
        .toInstant()
    val elapsed = Duration.between(preferred, now)
    return if (elapsed > Duration.ofSeconds(WeatherCachePolicy.PREFERRED_TIME_GRACE_SEC)) {
        now.epochSecond
    } else {
        preferred.epochSecond
    }
}
