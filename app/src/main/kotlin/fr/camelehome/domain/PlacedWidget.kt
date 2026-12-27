package fr.camelehome.domain

/** Widget ajouté par l'utilisateur, rattaché à son application. */
data class PlacedWidget(val id: Int, val packageName: String, val heightCompact: Int, val heightWide: Int)

/** Les widgets des applications les plus probables passent devant ; à égalité, l'ordre d'ajout est conservé. */
fun rankWidgets(widgets: List<PlacedWidget>, appScores: Map<String, Double>): List<PlacedWidget> {
    val byPackage = appScores.entries.groupBy({ AppKey.decode(it.key)?.packageName }, { it.value })
    return widgets.sortedByDescending { byPackage[it.packageName]?.sum() ?: 0.0 }
}

/**
 * Partage les emplacements entre cartes et widgets. Une place reste toujours à un widget s'il y en a,
 * et les cartes prennent les autres.
 */
fun shareSlots(slots: Int, cards: Int, widgets: Int): Pair<Int, Int> {
    val shownCards = minOf(cards, slots - minOf(1, widgets)).coerceAtLeast(0)
    return shownCards to minOf(widgets, slots - shownCards)
}
