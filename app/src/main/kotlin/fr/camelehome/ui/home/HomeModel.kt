package fr.camelehome.ui.home

import fr.camelehome.context.DeviceContext
import fr.camelehome.data.AppDatabase
import fr.camelehome.data.SettingsStore
import fr.camelehome.data.toDomain
import fr.camelehome.data.toEntity
import fr.camelehome.domain.AppInfo
import fr.camelehome.domain.Card
import fr.camelehome.domain.Place
import fr.camelehome.domain.PlaceClusterer
import fr.camelehome.domain.PlaceKind
import fr.camelehome.domain.Posture
import fr.camelehome.domain.Suggestion
import fr.camelehome.domain.SuggestionEngine
import fr.camelehome.notifications.NotificationSource
import fr.camelehome.ui.LibraryState
import fr.camelehome.widgets.CardSource
import fr.camelehome.widgets.MediaCommand
import fr.camelehome.widgets.WidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class HomeState(
    val suggestions: List<Suggestion> = emptyList(),
    val placeKind: PlaceKind? = null,
    val placeName: String? = null,
    val placeId: Long? = null,
    val posture: Posture = Posture.FOLDED,
    val cards: List<Card> = emptyList(),
    /** Score de chaque application dans la situation actuelle, pour classer les widgets. */
    val scores: Map<String, Double> = emptyMap(),
    /** Widgets d'applications utilisées ici, qui pourraient être ajoutés. */
    val widgetOffers: List<WidgetProvider> = emptyList(),
)

/**
 * Contenu de l'accueil. Il n'est recalculé qu'à des moments précis (retour à l'accueil, pli, préférences,
 * installations), jamais pendant que le doigt vise une icône.
 */
@Suppress("LongParameterList")
class HomeModel(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val device: DeviceContext,
    private val notifications: NotificationSource,
    val cardSource: CardSource,
    private val widgetProviders: () -> List<WidgetProvider>,
    private val library: StateFlow<LibraryState>,
    private val defaultPackages: () -> List<String>,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
) {
    private val engine = SuggestionEngine()
    private val history = LaunchRecorder(db, settings, device, { state.value }, clock)
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = mutable.asStateFlow()
    private var capacity = DEFAULT_CAPACITY
    private var locatedAt = 0L
    private var resuming: Job? = null
    private var installed: Installed? = null

    init {
        scope.launch {
            library.map { Triple(it.loaded, it.apps, it.preferences) }.distinctUntilChanged().drop(1)
                .collectLatest { refresh() }
        }
    }

    fun setCapacity(count: Int) {
        if (count == capacity) return
        capacity = count
        scope.launch { refresh() }
    }

    fun setPosture(posture: Posture) {
        if (posture == state.value.posture) return
        mutable.update { it.copy(posture = posture) }
        scope.launch { refresh() }
    }

    /** Retour sur l'accueil : nouvelles ouvertures, nouvelle position, nouvelles suggestions. */
    fun resume() {
        // « Accueil » et le retour au premier plan arrivent ensemble : une seule reprise à la fois.
        if (resuming?.isActive == true) return
        resuming = scope.launch {
            history.importUsage(library.first { it.loaded }.apps)
            refresh()
            if (locate()) refresh()
        }
    }

    /** L'accueil n'est plus visible : plus de localisation. */
    fun pause() {
        resuming?.cancel()
    }

    /** L'historique vient d'être effacé : le lieu courant n'existe plus. */
    fun forgetPlace() {
        locatedAt = 0
        mutable.update { it.copy(placeId = null, placeKind = null, placeName = null) }
        scope.launch { refresh() }
    }

    fun media(command: MediaCommand) {
        cardSource.media(command)
        scope.launch {
            // Le lecteur met un instant à publier son nouvel état.
            delay(MEDIA_DELAY_MS)
            refresh()
        }
    }

    /** Ce que le launcher ouvre est enregistré avec son contexte, profil professionnel compris. */
    suspend fun record(app: String) = history.record(app)

    private suspend fun refresh() = mutex.withLock {
        val data = library.value
        if (data.loaded) withContext(Dispatchers.Default) { compute(data) }
    }

    private suspend fun compute(data: LibraryState) {
        val now = history.situation()
        val byPackage = data.apps.groupBy { it.key.packageName }
        val defaults = installed(data).defaults.mapNotNull { byPackage[it]?.firstOrNull()?.key?.encode() } +
            data.apps.sortedBy { it.label.lowercase() }.map { it.key.encode() }
        val history = db.launches().since(now.time - HISTORY_MS).map { it.toDomain() }
        val cards = cardSource.cards(now.time)
        val suggestions = engine.suggest(
            history = history,
            now = now,
            available = data.apps.mapTo(HashSet()) { it.key.encode() },
            count = capacity,
            preferences = data.preferences,
            defaults = defaults,
            notifying = notifying(data, notifications.notifications.value),
            previous = state.value.suggestions.map { it.app },
        )
        val places = db.places().all().map { it.toDomain() }
        val place = places.firstOrNull { it.id == now.placeId }
        val scores = engine.scores(history, now).mapValues { entry -> entry.value.score }
        val widgetOffers = offers(data, suggestions, installed(data).providers)
        mutable.update {
            it.copy(
                suggestions = suggestions,
                widgetOffers = widgetOffers,
                cards = cards,
                scores = scores,
                placeKind = place?.let { p -> PlaceClusterer.kinds(places)[p.id] },
                placeName = place?.name,
            )
        }
    }

    /** Appels système coûteux, refaits seulement quand la liste des applications change. */
    private fun installed(data: LibraryState): Installed = installed?.takeIf { it.apps === data.apps }
        ?: Installed(data.apps, defaultPackages(), widgetProviders()).also { installed = it }

    /** Retourne true si le lieu courant a changé. */
    private suspend fun locate(): Boolean {
        val time = clock()
        val position = if (time - locatedAt < LOCATION_INTERVAL_MS) null else device.position()
        if (position == null) return false
        locatedAt = time
        db.places().prune(time - HISTORY_MS)
        val now = history.situation(time)
        val places = db.places().all().map { it.toDomain() }
        val place = PlaceClusterer.nearest(places, position.latitude, position.longitude)
            ?: Place(0, position.latitude, position.longitude, samples = 0)
        val updated = PlaceClusterer.absorb(place, position.latitude, position.longitude, now)
        val inserted = db.places().upsert(updated.toEntity().copy(lastSeen = time))
        val id = if (place.id == 0L) inserted else place.id
        val changed = id != state.value.placeId
        mutable.update { it.copy(placeId = id) }
        return changed
    }

    private class Installed(val apps: List<AppInfo>, val defaults: List<String>, val providers: List<WidgetProvider>)

    private companion object {
        const val DEFAULT_CAPACITY = 8
        const val MEDIA_DELAY_MS = 500L
        const val LOCATION_INTERVAL_MS = 10 * 60_000L
        const val DAY_MS = 86_400_000L
        const val HISTORY_MS = 90 * DAY_MS
    }
}
