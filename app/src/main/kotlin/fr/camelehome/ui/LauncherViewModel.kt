package fr.camelehome.ui

import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.camelehome.context.DeviceContext
import fr.camelehome.data.AppDatabase
import fr.camelehome.data.AppSource
import fr.camelehome.data.GroupRepository
import fr.camelehome.data.Settings
import fr.camelehome.data.SettingsStore
import fr.camelehome.data.toDomain
import fr.camelehome.domain.AppGroup
import fr.camelehome.domain.AppInfo
import fr.camelehome.domain.AppKey
import fr.camelehome.domain.Preferences
import fr.camelehome.domain.UsageSummary
import fr.camelehome.notifications.NotificationSource
import fr.camelehome.ui.home.HomeModel
import fr.camelehome.ui.settings.PreferenceModel
import fr.camelehome.ui.widgets.WidgetModel
import fr.camelehome.widgets.CardSource
import fr.camelehome.widgets.WidgetGateway
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { HOME, DRAWER, SETTINGS }

/** Données de l'appareil, telles qu'affichées. */
data class LibraryState(
    val loaded: Boolean = false,
    val apps: List<AppInfo> = emptyList(),
    val groups: List<AppGroup> = emptyList(),
    val membership: Map<String, Long> = emptyMap(),
    val usage: Map<String, UsageSummary> = emptyMap(),
    val preferences: Preferences = Preferences(),
    val settings: Settings = Settings(),
)

/** État d'interface : il survit au pliage, au dépliage et à la rotation. */
data class ViewState(
    val screen: Screen = Screen.HOME,
    val query: String = "",
    val selection: Set<String> = emptySet(),
    val collapsed: Set<Long> = emptySet(),
    val shownGroup: Long? = null,
    val menuApp: AppKey? = null,
)

class LauncherViewModel(
    private val source: AppSource,
    private val db: AppDatabase,
    private val settingsStore: SettingsStore,
    device: DeviceContext,
    val notifications: NotificationSource,
    cardSource: CardSource,
    widgetGateway: WidgetGateway,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val groupRepository = GroupRepository(db)
    private val icons = ConcurrentHashMap<String, ImageBitmap>()

    private val view = MutableStateFlow(ViewState())
    val viewState: StateFlow<ViewState> = view.asStateFlow()

    private val grouping = combine(groupRepository.groups, groupRepository.members) { groups, members ->
        groups.map { AppGroup(it.id, it.name) } to members.associate { it.app to it.groupId }
    }

    private val usage = db.launches().observeUsage().map { rows ->
        rows.associate { it.app to UsageSummary(it.lastUsed, it.count) }
    }

    // Une mise à jour peut changer une icône : le cache ne suit que la liste des applications.
    private val installed = source.apps.onEach { icons.clear() }

    // La date du dernier import n'intéresse pas l'affichage.
    private val shownSettings = settingsStore.settings.map { it.copy(lastUsageSync = 0) }.distinctUntilChanged()

    val library: StateFlow<LibraryState> = combine(
        installed,
        grouping,
        usage,
        db.preferences().observe(),
        shownSettings,
    ) { apps, (groups, membership), usage, preferences, settings ->
        // Un groupe sans application installée n'est pas proposé.
        val used = apps.mapNotNullTo(HashSet()) { membership[it.key.encode()] }
        LibraryState(true, apps, groups.filter { it.id in used }, membership, usage, preferences.toDomain(), settings)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LibraryState())

    fun cachedIcon(key: AppKey): ImageBitmap? = icons[key.encode()]

    suspend fun icon(key: AppKey): ImageBitmap? = icons[key.encode()] ?: withContext(Dispatchers.IO) {
        source.icon(key)?.toImage()?.also { icons[key.encode()] = it }
    }

    private fun Drawable.toImage() = toBitmap(ICON_PIXELS, ICON_PIXELS).asImageBitmap()

    val home = HomeModel(
        db,
        settingsStore,
        device,
        notifications,
        cardSource,
        widgetGateway::providers,
        library,
        source::defaultPackages,
        viewModelScope,
        clock,
    )
    val widgets = WidgetModel(db.widgets(), widgetGateway, viewModelScope)
    val preferences = PreferenceModel(db, settingsStore, viewModelScope, clock, home::forgetPlace)
    val selection = SelectionActions(view, groupRepository, db, library, viewModelScope)
    val apps = AppActions(source, db, viewModelScope)
    val options = DrawerOptions(groupRepository, settingsStore, viewModelScope)

    init {
        // Android retire les widgets d'une application désinstallée : leur emplacement est libéré.
        viewModelScope.launch {
            source.apps.collect { apps -> widgets.prune(apps.mapTo(HashSet()) { it.key.packageName }) }
        }
    }

    fun show(screen: Screen) {
        view.update { ViewState(screen = screen, collapsed = it.collapsed) }
        if (screen == Screen.HOME) home.resume() else home.pause()
    }

    fun search(query: String) = view.update { it.copy(query = query) }

    fun toggleCollapsed(groupId: Long) = view.update {
        it.copy(collapsed = if (groupId in it.collapsed) it.collapsed - groupId else it.collapsed + groupId)
    }

    fun showGroup(groupId: Long?) = view.update { it.copy(shownGroup = groupId) }

    fun openMenu(key: AppKey?) = view.update { it.copy(menuApp = key) }

    fun launchApp(key: AppKey) {
        if (!source.launch(key)) return
        view.update { ViewState(collapsed = it.collapsed) }
        viewModelScope.launch { home.record(key.encode()) }
    }

    private companion object {
        const val ICON_PIXELS = 144
    }
}
