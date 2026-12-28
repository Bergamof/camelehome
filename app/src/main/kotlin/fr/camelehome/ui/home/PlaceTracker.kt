package fr.camelehome.ui.home

import fr.camelehome.context.DeviceContext
import fr.camelehome.context.Position
import fr.camelehome.data.AppDatabase
import fr.camelehome.data.toDomain
import fr.camelehome.data.toEntity
import fr.camelehome.domain.Place
import fr.camelehome.domain.PlaceClusterer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

private const val LOCATION_INTERVAL_MS = 10 * 60_000L
private const val RETENTION_MS = 90 * 86_400_000L

/** Lieu courant, relevé quand l'accueil s'affiche et au plus toutes les dix minutes. */
class PlaceTracker(
    private val db: AppDatabase,
    private val device: DeviceContext,
    private val recorder: LaunchRecorder,
    private val state: MutableStateFlow<HomeState>,
    private val clock: () -> Long,
) {
    private var locatedAt = 0L

    fun forget() {
        locatedAt = 0
        state.update { it.copy(placeId = null, placeKind = null, placeName = null) }
    }

    /** Retourne true si le lieu courant a changé. */
    suspend fun locate(): Boolean {
        // Sans accès à la position, l'ancien lieu ne doit pas rester figé.
        if (!device.canLocate()) {
            val known = state.value.placeId != null
            forget()
            return known
        }
        val time = clock()
        val position = if (time - locatedAt < LOCATION_INTERVAL_MS) null else device.position()
        return position != null && moveTo(position, time)
    }

    private suspend fun moveTo(position: Position, time: Long): Boolean {
        locatedAt = time
        db.places().prune(time - RETENTION_MS)
        val now = recorder.situation(time)
        val places = db.places().all().map { it.toDomain() }
        val place = PlaceClusterer.nearest(places, position.latitude, position.longitude)
            ?: Place(0, position.latitude, position.longitude, samples = 0)
        val updated = PlaceClusterer.absorb(place, position.latitude, position.longitude, now)
        val inserted = db.places().upsert(updated.toEntity().copy(lastSeen = time))
        val id = if (place.id == 0L) inserted else place.id
        val changed = id != state.value.placeId
        state.update { it.copy(placeId = id) }
        return changed
    }
}
