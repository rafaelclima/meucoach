package com.meucoach.core.model

/**
 * A city the athlete can choose in onboarding.
 *
 * Coordinates are city centroids rounded to two decimals (~1 km). They are
 * only used for a city-level weather forecast; the app never asks for the
 * device location ([ADR 0079](../../../../docs/adr/0079-weather-context.md)).
 */
data class CityOption(val name: String, val latitude: Double, val longitude: Double) {
    init {
        require(name.isNotBlank()) { "City name must not be blank" }
        require(latitude in -90.0..90.0) { "City latitude out of range" }
        require(longitude in -180.0..180.0) { "City longitude out of range" }
    }
}

/** A rounded geodetic point used for a city-level forecast request. */
data class Coordinates(val latitude: Double, val longitude: Double) {
    init {
        require(latitude in -90.0..90.0) { "Latitude out of range" }
        require(longitude in -180.0..180.0) { "Longitude out of range" }
    }
}

/**
 * Fixed Brazilian city list for the MVP.
 *
 * The source of truth is this catalog; the onboarding picker and the weather
 * adapter both read from it. Keeping the coordinates here avoids an online
 * geocoding call and keeps the city list deterministic.
 */
object CityCatalog {
    val cities: List<CityOption> = listOf(
        CityOption("Natal", -5.79, -35.21),
        CityOption("São Paulo", -23.55, -46.63),
        CityOption("Rio de Janeiro", -22.91, -43.17),
        CityOption("Brasília", -15.79, -47.88),
        CityOption("Belo Horizonte", -19.92, -43.94),
        CityOption("Porto Alegre", -30.03, -51.22),
        CityOption("Curitiba", -25.43, -49.27),
        CityOption("Salvador", -12.98, -38.50),
        CityOption("Fortaleza", -3.73, -38.53),
        CityOption("Recife", -8.05, -34.88),
        CityOption("Manaus", -3.12, -60.02),
        CityOption("Belém", -1.46, -48.49),
        CityOption("Goiânia", -16.69, -49.26),
        CityOption("Campo Grande", -20.47, -54.62),
        CityOption("João Pessoa", -7.12, -34.85),
        CityOption("Aracaju", -10.95, -37.07),
        CityOption("Teresina", -5.09, -42.80),
        CityOption("Vitória", -20.32, -40.31),
        CityOption("Florianópolis", -27.60, -48.55),
    )

    val names: List<String> = cities.map { it.name }.sorted()

    private val byName: Map<String, CityOption> = cities.associateBy { it.name }

    init {
        require(byName.size == cities.size) { "City names must be unique" }
    }

    fun find(name: String?): CityOption? = name?.let(byName::get)
}

/**
 * Coordinates for the weather request.
 *
 * A profile saved before the city catalog had coordinates can still ask for a
 * city-level forecast: the catalog resolves it by name. Stored coordinates win
 * when present, so a future precise location remains additive.
 */
fun AthleteProfile.weatherCoordinates(): Coordinates? {
    if (latitude != null && longitude != null) return Coordinates(latitude, longitude)
    val cityOption = CityCatalog.find(city) ?: return null
    return Coordinates(cityOption.latitude, cityOption.longitude)
}
