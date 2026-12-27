package fr.camelehome.ui.settings

import fr.camelehome.data.AppDatabase
import fr.camelehome.data.BadgeMode
import fr.camelehome.data.SettingsStore
import fr.camelehome.data.toDomain
import fr.camelehome.domain.Place
import fr.camelehome.domain.PlaceClusterer
import fr.camelehome.domain.PlaceKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class Places(val places: List<Place> = emptyList(), val kinds: Map<Long, PlaceKind> = emptyMap())

class PreferenceModel(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
    private val onCleared: () -> Unit,
) {
    val places: StateFlow<Places> = db.places().observe()
        .map { all ->
            val places = all.map { it.toDomain() }
            Places(places, PlaceClusterer.kinds(places))
        }
        .stateIn(scope, SharingStarted.Eagerly, Places())

    fun setBadges(mode: BadgeMode) {
        scope.launch { settings.setBadges(mode) }
    }

    fun finishOnboarding() {
        scope.launch { settings.setOnboardingDone() }
    }

    fun dismissWidgetOffer(component: String) {
        scope.launch { settings.dismissWidgetOffer(component) }
    }

    fun renamePlace(id: Long, name: String) {
        scope.launch { db.places().rename(id, name.trim().ifEmpty { null }) }
    }

    /** Efface les lancements et les lieux appris. */
    fun clearHistory() {
        scope.launch {
            db.launches().clear()
            db.places().clear()
            // Rien d'antérieur à l'effacement ne sera réimporté.
            settings.setLastUsageSync(clock())
            onCleared()
        }
    }
}
