package fr.camelehome.domain

data class AppGroup(val id: Long, val name: String)

/** Une portion de la liste complète ; [group] est null pour les applications non groupées. */
data class DrawerSection(val group: AppGroup?, val apps: List<AppInfo>)

@Suppress("LongParameterList")
fun drawerSections(
    apps: List<AppInfo>,
    groups: List<AppGroup>,
    membership: Map<String, Long>,
    sort: SortMode,
    usage: Map<String, UsageSummary>,
    grouped: Boolean,
    query: String,
    hidden: Set<String>,
): List<DrawerSection> {
    val searching = query.isNotBlank()
    // Une application masquée reste trouvable par la recherche.
    val visible = apps.filter { matchesQuery(it.label, query) && (searching || it.key.encode() !in hidden) }
    val sorted = sortApps(visible, sort, usage)
    if (!grouped || searching) return listOf(DrawerSection(null, sorted))
    val byGroup = sorted.groupBy { membership[it.key.encode()] }
    val sections = groups.sortedBy { fold(it.name) }
        .mapNotNull { group -> byGroup[group.id]?.let { DrawerSection(group, it) } }
    val known = groups.mapTo(HashSet()) { it.id }
    val loose = sorted.filter { membership[it.key.encode()].let { id -> id == null || id !in known } }
    return if (loose.isEmpty()) sections else sections + DrawerSection(null, loose)
}
