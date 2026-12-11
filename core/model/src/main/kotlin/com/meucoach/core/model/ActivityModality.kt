package com.meucoach.core.model

/**
 * Where a workout actually happened (ADR 0085), kept separate from [Sport]:
 * the same sport can happen indoors or outdoors, and the file may not say.
 * [UNKNOWN] is the honest default — never upgraded to outdoor without evidence.
 */
enum class ActivityModality {
    OUTDOOR,
    TREADMILL,
    UNKNOWN,
}

/** Who stated the modality: the source file, or an explicit user correction. */
enum class ModalitySource {
    PARSER,
    USER,
}

/**
 * Derives the modality a parser can honestly claim from the file metadata.
 * Treadmill wins over the bare sport (a `RUNNING` file whose sub-sport says
 * treadmill is a treadmill file); outdoor needs an explicit outdoor sub-sport.
 * Anything else stays [ActivityModality.UNKNOWN] for the user to clarify.
 */
fun deriveModality(sport: Sport, subSport: String?): ActivityModality {
    val normalized = subSport?.lowercase()
    return when {
        sport == Sport.TREADMILL || normalized == "treadmill" || normalized == "indoor_running" ->
            ActivityModality.TREADMILL

        sport == Sport.RUNNING && normalized in OUTDOOR_SUB_SPORTS -> ActivityModality.OUTDOOR

        else -> ActivityModality.UNKNOWN
    }
}

private val OUTDOOR_SUB_SPORTS = setOf("street", "track", "trail")

/** Source to record for a parser-derived modality: stated, or null when unknown. */
fun modalitySourceForParser(modality: ActivityModality): ModalitySource? =
    if (modality == ActivityModality.UNKNOWN) null else ModalitySource.PARSER
