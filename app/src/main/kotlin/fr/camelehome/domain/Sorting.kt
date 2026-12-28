package fr.camelehome.domain

import java.text.Collator
import java.util.Locale

enum class SortMode { ALPHABETICAL, LAST_USED, MOST_USED, INSTALL_DATE }

data class UsageSummary(val lastUsed: Long = 0, val count: Int = 0)

fun sortApps(
    apps: List<AppInfo>,
    mode: SortMode,
    usage: Map<String, UsageSummary>,
    locale: Locale = Locale.getDefault(),
): List<AppInfo> {
    val collator = Collator.getInstance(locale).apply { strength = Collator.PRIMARY }
    val byName = Comparator<AppInfo> { a, b -> collator.compare(a.label, b.label) }
    fun used(app: AppInfo) = usage[app.key.encode()] ?: UsageSummary()
    val order: Comparator<AppInfo> = when (mode) {
        SortMode.ALPHABETICAL -> byName
        SortMode.LAST_USED -> compareByDescending<AppInfo> { used(it).lastUsed }.then(byName)
        SortMode.MOST_USED -> compareByDescending<AppInfo> { used(it).count }.then(byName)
        SortMode.INSTALL_DATE -> compareByDescending<AppInfo> { it.installedAt }.then(byName)
    }
    return apps.sortedWith(order)
}

private val MARKS = Regex("\\p{Mn}+")

/** Recherche insensible à la casse et aux accents. */
fun matchesQuery(label: String, query: String): Boolean = fold(label).contains(fold(query.trim()))

internal fun fold(text: String): String = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
    .replace(MARKS, "")
    .lowercase(Locale.ROOT)
