package fr.camelehome.ui

import fr.camelehome.data.AppDatabase
import fr.camelehome.data.AppSource
import fr.camelehome.data.GroupRepository
import fr.camelehome.data.PreferenceEntity
import fr.camelehome.data.SettingsStore
import fr.camelehome.data.Shortcut
import fr.camelehome.domain.AppKey
import fr.camelehome.domain.GroupKind
import fr.camelehome.domain.SortMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private suspend fun AppDatabase.updatePreference(app: String, change: (PreferenceEntity) -> PreferenceEntity) {
    preferences().upsert(change(preferences().find(app) ?: PreferenceEntity(app)))
}

/** Mode sélection de la liste complète. Chaque action le referme. */
class SelectionActions(
    private val view: MutableStateFlow<ViewState>,
    private val groups: GroupRepository,
    private val db: AppDatabase,
    private val library: StateFlow<LibraryState>,
    private val scope: CoroutineScope,
) {
    fun toggle(key: AppKey) = view.update {
        val id = key.encode()
        it.copy(selection = if (id in it.selection) it.selection - id else it.selection + id, menuApp = null)
    }

    fun clear() = view.update { it.copy(selection = emptySet()) }

    fun createGroup(name: String) = apply { groups.createGroup(name, it) }

    fun addToGroup(groupId: Long) = apply { groups.addToGroup(groupId, it) }

    fun autoGroup(nameOf: (GroupKind) -> String) = apply { selected ->
        val ids = selected.toSet()
        groups.autoGroup(library.value.apps.filter { it.key.encode() in ids }, nameOf)
    }

    fun removeFromGroups() = apply { groups.remove(it) }

    fun pin() = apply { apps -> apps.forEach { db.updatePreference(it) { p -> p.copy(pinned = true) } } }

    fun hide() = apply { apps -> apps.forEach { db.updatePreference(it) { p -> p.copy(hidden = true) } } }

    private fun apply(action: suspend (List<String>) -> Unit) {
        val selected = view.value.selection.toList()
        clear()
        scope.launch { action(selected) }
    }
}

/** Actions sur une application. */
class AppActions(private val source: AppSource, private val db: AppDatabase, private val scope: CoroutineScope) {
    fun setPinned(key: AppKey, pinned: Boolean) = preference(key) { it.copy(pinned = pinned) }

    fun setHidden(key: AppKey, hidden: Boolean) = preference(key) { it.copy(hidden = hidden) }

    /** Réaffiche une application masquée ou écartée des suggestions. */
    fun restore(key: AppKey) = preference(key) { it.copy(hidden = false, neverSuggest = false, blockedPlaces = "") }

    fun neverSuggest(key: AppKey) = preference(key) { it.copy(neverSuggest = true, pinned = false) }

    fun blockAt(key: AppKey, placeId: Long) = preference(key) {
        val places = it.blockedPlaces.split(',').filter(String::isNotEmpty) + placeId.toString()
        it.copy(blockedPlaces = places.distinct().joinToString(","))
    }

    fun openDetails(key: AppKey) = source.openDetails(key)

    fun uninstall(key: AppKey) = source.uninstall(key)

    fun shortcuts(key: AppKey) = source.shortcuts(key)

    fun startShortcut(shortcut: Shortcut) = source.startShortcut(shortcut)

    private fun preference(key: AppKey, change: (PreferenceEntity) -> PreferenceEntity) {
        scope.launch { db.updatePreference(key.encode(), change) }
    }
}

/** Réglages de la liste et gestion des groupes. */
class DrawerOptions(
    private val groups: GroupRepository,
    private val settings: SettingsStore,
    private val scope: CoroutineScope,
) {
    fun setSort(sort: SortMode) {
        scope.launch { settings.setSort(sort) }
    }

    fun setGrouped(grouped: Boolean) {
        scope.launch { settings.setGrouped(grouped) }
    }

    fun renameGroup(groupId: Long, name: String) {
        scope.launch { groups.rename(groupId, name) }
    }

    fun deleteGroup(groupId: Long) {
        scope.launch { groups.delete(groupId) }
    }
}
