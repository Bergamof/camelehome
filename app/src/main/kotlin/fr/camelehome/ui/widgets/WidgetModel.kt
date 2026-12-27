package fr.camelehome.ui.widgets

import fr.camelehome.data.WidgetDao
import fr.camelehome.data.WidgetEntity
import fr.camelehome.domain.PlacedWidget
import fr.camelehome.widgets.WidgetGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val MIN_HEIGHT = 80
private const val MAX_HEIGHT = 480
private const val STEP = 40

class WidgetModel(private val dao: WidgetDao, val gateway: WidgetGateway, private val scope: CoroutineScope) {
    val placed: StateFlow<List<PlacedWidget>> = dao.observe()
        .map { all -> all.map { PlacedWidget(it.widgetId, it.packageName, it.heightCompact, it.heightWide) } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun added(widgetId: Int, packageName: String, heightDp: Int) {
        val height = heightDp.coerceIn(MIN_HEIGHT * 2, MAX_HEIGHT)
        scope.launch { dao.upsert(WidgetEntity(widgetId, packageName, height, height)) }
    }

    /** La taille est mémorisée séparément pour les écrans étroits et larges. */
    fun resize(widget: PlacedWidget, wide: Boolean, larger: Boolean) {
        val change = if (larger) STEP else -STEP
        fun next(height: Int) = (height + change).coerceIn(MIN_HEIGHT, MAX_HEIGHT)
        val entity = WidgetEntity(
            widget.id,
            widget.packageName,
            heightCompact = if (wide) widget.heightCompact else next(widget.heightCompact),
            heightWide = if (wide) next(widget.heightWide) else widget.heightWide,
        )
        scope.launch { dao.upsert(entity) }
    }

    /**
     * Oublie les widgets des applications désinstallées. Android peut aussi ignorer un widget un moment (profil
     * professionnel en pause) : tant que son application est là, il est gardé.
     */
    suspend fun prune(installed: Set<String>) {
        dao.observe().first()
            .filter { it.packageName !in installed && !gateway.exists(it.widgetId) }
            .forEach { dao.delete(it.widgetId) }
    }

    fun remove(widgetId: Int) {
        gateway.remove(widgetId)
        scope.launch { dao.delete(widgetId) }
    }
}
