package fr.camelehome.data

import fr.camelehome.domain.Launch
import fr.camelehome.domain.Place
import fr.camelehome.domain.Posture
import fr.camelehome.domain.Preferences
import fr.camelehome.domain.Situation

fun LaunchEntity.toDomain() = Launch(
    app,
    Situation(
        time,
        minuteOfDay,
        dayOfWeek,
        placeId,
        headset,
        charging,
        Posture.entries.firstOrNull { it.name == posture } ?: Posture.FOLDED,
        previousApp,
    ),
)

fun Launch.toEntity() = with(situation) {
    LaunchEntity(0, app, time, minuteOfDay, dayOfWeek, placeId, headset, charging, posture.name, previousApp)
}

fun PlaceEntity.toDomain() = Place(id, latitude, longitude, samples, nightSamples, officeSamples, name)

fun Place.toEntity() = PlaceEntity(id, latitude, longitude, samples, nightSamples, officeSamples, name)

fun PreferenceEntity.blockedPlaceIds(): Set<Long> =
    blockedPlaces.split(',').mapNotNullTo(HashSet()) { it.toLongOrNull() }

fun List<PreferenceEntity>.toDomain() = Preferences(
    pinned = filter { it.pinned }.map { it.app }.sorted(),
    hidden = filter { it.hidden }.mapTo(HashSet()) { it.app },
    neverSuggest = filter { it.neverSuggest }.mapTo(HashSet()) { it.app },
    blockedPlaces = filter { it.blockedPlaces.isNotEmpty() }.associate { it.app to it.blockedPlaceIds() },
)
