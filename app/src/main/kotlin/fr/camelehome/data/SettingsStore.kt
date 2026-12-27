package fr.camelehome.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import fr.camelehome.domain.SortMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class BadgeMode { COUNT, DOT, NONE }

data class Settings(
    val sort: SortMode = SortMode.ALPHABETICAL,
    val grouped: Boolean = true,
    val badges: BadgeMode = BadgeMode.COUNT,
    val onboardingDone: Boolean = false,
    val lastUsageSync: Long = 0,
    /** Widgets proposés puis refusés. */
    val dismissedWidgets: Set<String> = emptySet(),
)

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsStore(private val store: DataStore<Preferences>) {
    private val sort = stringPreferencesKey("sort")
    private val grouped = booleanPreferencesKey("grouped")
    private val badges = stringPreferencesKey("badges")
    private val onboardingDone = booleanPreferencesKey("onboardingDone")
    private val lastUsageSync = longPreferencesKey("lastUsageSync")

    private val dismissedWidgets = stringSetPreferencesKey("dismissedWidgets")

    val settings: Flow<Settings> = store.data.map { data ->
        Settings(
            sort = SortMode.entries.firstOrNull { it.name == data[sort] } ?: SortMode.ALPHABETICAL,
            grouped = data[grouped] ?: true,
            badges = BadgeMode.entries.firstOrNull { it.name == data[badges] } ?: BadgeMode.COUNT,
            onboardingDone = data[onboardingDone] ?: false,
            lastUsageSync = data[lastUsageSync] ?: 0,
            dismissedWidgets = data[dismissedWidgets].orEmpty(),
        )
    }

    suspend fun setSort(value: SortMode) = update { it[sort] = value.name }
    suspend fun setGrouped(value: Boolean) = update { it[grouped] = value }
    suspend fun setBadges(value: BadgeMode) = update { it[badges] = value.name }
    suspend fun setOnboardingDone() = update { it[onboardingDone] = true }
    suspend fun setLastUsageSync(value: Long) = update { it[lastUsageSync] = value }

    suspend fun dismissWidgetOffer(component: String) =
        update { it[dismissedWidgets] = it[dismissedWidgets].orEmpty() + component }

    private suspend fun update(change: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        store.edit(change)
    }
}
