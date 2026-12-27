package fr.camelehome.ui.home

import fr.camelehome.context.DeviceContext
import fr.camelehome.context.UsageEvent
import fr.camelehome.data.AppDatabase
import fr.camelehome.data.SettingsStore
import fr.camelehome.data.toDomain
import fr.camelehome.data.toEntity
import fr.camelehome.domain.AppKey
import fr.camelehome.domain.Card
import fr.camelehome.domain.Launch
import fr.camelehome.domain.Place
import fr.camelehome.domain.PlaceClusterer
import fr.camelehome.domain.PlaceKind
import fr.camelehome.domain.Posture
import fr.camelehome.domain.Situation
import fr.camelehome.domain.Suggestion
import fr.camelehome.domain.SuggestionEngine
import fr.camelehome.notifications.BadgeKey
import fr.camelehome.notifications.NotificationSource
import fr.camelehome.ui.LibraryState
import fr.camelehome.widgets.CardSource
import fr.camelehome.widgets.MediaCommand
import fr.camelehome.widgets.WidgetProvider
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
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
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = mutable.asStateFlow()
    private var capacity = DEFAULT_CAPACITY
    private var locatedAt = 0L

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
        scope.launch {
            importUsage()
            refresh()
            if (locate()) refresh()
        }
    }

    fun media(command: MediaCommand) {
        cardSource.media(command)
        scope.launch {
            // Le lecteur met un instant à publier son nouvel état.
            delay(MEDIA_DELAY_MS)
            refresh()
        }
    }

    /** La situation actuelle, telle qu'elle sera enregistrée avec un lancement. */
    suspend fun situation(time: Long = clock()): Situation {
        val local = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault())
        val recent = clock() - time < RECENT_MS
        return Situation(
            time = time,
            minuteOfDay = local.hour * MINUTES_PER_HOUR + local.minute,
            dayOfWeek = local.dayOfWeek.value,
            placeId = state.value.placeId.takeIf { recent },
            headset = recent && device.headset(),
            charging = recent && device.charging(),
            posture = state.value.posture,
            previousApp = db.launches().since(time - SEQUENCE_MS).lastOrNull { it.time < time }?.app,
        )
    }

    /** Sans accès aux statistiques, le launcher enregistre lui-même ce qu'il ouvre. */
    suspend fun record(app: String) {
        if (device.usageSince(clock()) != null) return
        db.launches().insert(Launch(app, situation()).toEntity())
    }

    private suspend fun refresh() = mutex.withLock {
        val data = library.value
        if (!data.loaded) return@withLock
        val now = situation()
        val byPackage = data.apps.groupBy { it.key.packageName }
        val defaults = defaultPackages().mapNotNull { byPackage[it]?.firstOrNull()?.key?.encode() } +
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
            notifying = notifying(data),
            previous = state.value.suggestions.map { it.app },
        )
        val places = db.places().all().map { it.toDomain() }
        val place = places.firstOrNull { it.id == now.placeId }
        mutable.update {
            it.copy(
                suggestions = suggestions,
                widgetOffers = offers(data, suggestions),
                cards = cards,
                scores = engine.scores(history, now).mapValues { entry -> entry.value.score },
                placeKind = place?.let { p -> PlaceClusterer.kinds(places)[p.id] },
                placeName = place?.name,
            )
        }
    }

    /** Applications qui attendent une réponse : ni notifications permanentes, ni silencieuses. */
    private fun notifying(data: LibraryState): Set<String> {
        val waiting = notifications.notifications.value.filterNot { it.ongoing || it.silent }
            .mapTo(HashSet()) { BadgeKey(it.packageName, it.userSerial) }
        return data.apps.filter { BadgeKey(it.key.packageName, it.key.userSerial) in waiting }
            .mapTo(HashSet()) { it.key.encode() }
    }

    /** Un widget par application parmi les premières suggestions réellement utilisées. */
    private fun offers(data: LibraryState, suggestions: List<Suggestion>): List<WidgetProvider> {
        val used = suggestions.filter { it.score > 0 }.take(OFFERED_APPS).mapNotNull { AppKey.decode(it.app) }
        if (used.isEmpty()) return emptyList()
        val providers = widgetProviders().filterNot { it.component in data.settings.dismissedWidgets }
        return used.mapNotNull { key ->
            providers.firstOrNull { it.packageName == key.packageName && it.userSerial == key.userSerial }
        }
    }

    /** Retourne true si le lieu courant a changé. */
    private suspend fun locate(): Boolean {
        val time = clock()
        val position = if (time - locatedAt < LOCATION_INTERVAL_MS) null else device.position()
        if (position == null) return false
        locatedAt = time
        val now = situation(time)
        val places = db.places().all().map { it.toDomain() }
        val place = PlaceClusterer.nearest(places, position.latitude, position.longitude)
            ?: Place(0, position.latitude, position.longitude, samples = 0)
        val updated = PlaceClusterer.absorb(place, position.latitude, position.longitude, now)
        val inserted = db.places().upsert(updated.toEntity())
        val id = if (place.id == 0L) inserted else place.id
        val changed = id != state.value.placeId
        mutable.update { it.copy(placeId = id) }
        return changed
    }

    private suspend fun importUsage() {
        val stored = settings.settings.first().lastUsageSync
        val time = clock()
        db.launches().prune(time - HISTORY_MS)
        val events = device.usageSince(maxOf(stored, time - IMPORT_MS)) ?: return
        val apps = library.first { it.loaded }.apps.groupBy { it.key.packageName }
        var previousPackage: String? = null
        var previousApp = db.launches().since(time - HISTORY_MS).lastOrNull()?.app
        events.sortedBy(UsageEvent::time).forEach { event ->
            // Passer d'un écran à l'autre d'une même application n'est pas une nouvelle ouverture.
            val changed = event.packageName != previousPackage
            previousPackage = event.packageName
            val app = apps[event.packageName]?.firstOrNull()?.key?.encode() ?: return@forEach
            if (!changed || event.time <= stored) return@forEach
            db.launches().insert(Launch(app, situation(event.time).copy(previousApp = previousApp)).toEntity())
            previousApp = app
        }
        settings.setLastUsageSync(time)
    }

    private companion object {
        const val DEFAULT_CAPACITY = 8
        const val OFFERED_APPS = 4
        const val MEDIA_DELAY_MS = 500L
        const val MINUTES_PER_HOUR = 60
        const val RECENT_MS = 30 * 60_000L
        const val SEQUENCE_MS = 10 * 60_000L
        const val LOCATION_INTERVAL_MS = 10 * 60_000L
        const val DAY_MS = 86_400_000L
        const val IMPORT_MS = 14 * DAY_MS
        const val HISTORY_MS = 90 * DAY_MS
    }
}
