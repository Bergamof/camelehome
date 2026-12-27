package fr.camelehome.ui.home

import fr.camelehome.domain.AppKey
import fr.camelehome.domain.Suggestion
import fr.camelehome.notifications.AppNotification
import fr.camelehome.notifications.BadgeKey
import fr.camelehome.ui.LibraryState
import fr.camelehome.widgets.WidgetProvider

private const val OFFERED_APPS = 4

/** Applications qui attendent une réponse : ni notifications permanentes, ni silencieuses. */
internal fun notifying(data: LibraryState, notifications: List<AppNotification>): Set<String> {
    val waiting = notifications.filterNot { it.ongoing || it.silent }
        .mapTo(HashSet()) { BadgeKey(it.packageName, it.userSerial) }
    return data.apps.filter { BadgeKey(it.key.packageName, it.key.userSerial) in waiting }
        .mapTo(HashSet()) { it.key.encode() }
}

/** Un widget par application parmi les premières suggestions réellement utilisées. */
internal fun offers(
    data: LibraryState,
    suggestions: List<Suggestion>,
    available: List<WidgetProvider>,
): List<WidgetProvider> {
    val used = suggestions.filter { it.score > 0 }.take(OFFERED_APPS).mapNotNull { AppKey.decode(it.app) }
    if (used.isEmpty()) return emptyList()
    val providers = available.filterNot { it.component in data.settings.dismissedWidgets }
    return used.mapNotNull { key ->
        providers.firstOrNull { it.packageName == key.packageName && it.userSerial == key.userSerial }
    }
}
