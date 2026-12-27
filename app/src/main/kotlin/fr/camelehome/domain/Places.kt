package fr.camelehome.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class PlaceKind { HOME, WORK, OTHER }

data class Place(
    val id: Long,
    val latitude: Double,
    val longitude: Double,
    val samples: Int = 1,
    val nightSamples: Int = 0,
    val officeSamples: Int = 0,
    /** Nom choisi par l'utilisateur, prioritaire sur le type déduit. */
    val name: String? = null,
)

/** Regroupe des positions approximatives en lieux récurrents. */
object PlaceClusterer {
    /** La position approximative d'Android a une précision d'environ 2 km. */
    const val RADIUS_METERS = 2_000.0
    private const val EARTH_RADIUS = 6_371_000.0
    private const val MIN_SAMPLES = 3

    fun distance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS * asin(sqrt(a))
    }

    /** Lieu connu le plus proche de la position, ou null si elle est nouvelle. */
    fun nearest(places: List<Place>, latitude: Double, longitude: Double): Place? = places
        .map { it to distance(it.latitude, it.longitude, latitude, longitude) }
        .filter { it.second <= RADIUS_METERS }
        .minByOrNull { it.second }?.first

    /** Intègre un relevé au lieu : le centre suit la moyenne des positions. */
    fun absorb(place: Place, latitude: Double, longitude: Double, situation: Situation): Place {
        val weight = min(place.samples, MAX_WEIGHT)
        val night = situation.minuteOfDay >= NIGHT_START || situation.minuteOfDay < NIGHT_END
        val office = !situation.isWeekend && situation.minuteOfDay in OFFICE_START until OFFICE_END
        return place.copy(
            latitude = (place.latitude * weight + latitude) / (weight + 1),
            longitude = (place.longitude * weight + longitude) / (weight + 1),
            samples = place.samples + 1,
            nightSamples = place.nightSamples + if (night) 1 else 0,
            officeSamples = place.officeSamples + if (office) 1 else 0,
        )
    }

    /** Maison = lieu des nuits ; travail = autre lieu des journées de semaine. */
    fun kinds(places: List<Place>): Map<Long, PlaceKind> {
        val home = places.filter { it.nightSamples >= MIN_SAMPLES }.maxByOrNull { it.nightSamples }
        val work = places.filter { it.id != home?.id && it.officeSamples >= MIN_SAMPLES }
            .maxByOrNull { it.officeSamples }
        return places.associate {
            it.id to when (it.id) {
                home?.id -> PlaceKind.HOME
                work?.id -> PlaceKind.WORK
                else -> PlaceKind.OTHER
            }
        }
    }

    private fun min(a: Int, b: Int) = kotlin.math.min(a, b)

    private const val MAX_WEIGHT = 50
    private const val NIGHT_START = 22 * 60
    private const val NIGHT_END = 6 * 60
    private const val OFFICE_START = 9 * 60
    private const val OFFICE_END = 17 * 60
}
