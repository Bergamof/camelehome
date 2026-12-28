package fr.camelehome.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.camelehome.R
import fr.camelehome.data.BadgeMode
import fr.camelehome.domain.Place
import fr.camelehome.domain.PlaceKind
import fr.camelehome.ui.HostActions
import fr.camelehome.ui.LauncherViewModel
import fr.camelehome.ui.LibraryState
import fr.camelehome.ui.common.ConfirmDialog
import fr.camelehome.ui.common.NameDialog
import fr.camelehome.ui.common.actionOn
import fr.camelehome.widgets.WidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(library: LibraryState, model: LauncherViewModel, host: HostActions) {
    val places by model.preferences.places.collectAsStateWithLifecycle()
    val placed by model.widgets.placed.collectAsStateWithLifecycle()
    val providers by produceState<List<WidgetProvider>?>(null) {
        value = withContext(Dispatchers.IO) { model.widgets.gateway.providers() }
    }
    var renamed by remember { mutableStateOf<Place?>(null) }
    val excluded = library.preferences.run { hidden + neverSuggest + blockedPlaces.keys }
    val excludedApps = library.apps.filter { it.key.encode() in excluded }
    val appNames = library.apps.associate { it.key.packageName to it.label }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        section(R.string.settings) { AccessList(host) }
        section(R.string.badges) { BadgeChoice(library.settings.badges, model.preferences::setBadges) }
        section(R.string.places) {
            if (places.places.isEmpty()) Text(stringResource(R.string.no_places))
            places.places.forEach { place ->
                SettingRow(placeLabel(place, places.kinds[place.id]), R.string.rename_place) { renamed = place }
            }
        }
        section(R.string.excluded_apps) {
            if (excludedApps.isEmpty()) Text(stringResource(R.string.no_excluded_apps))
            excludedApps.forEach { app ->
                SettingRow(app.label, R.string.restore) { model.apps.restore(app.key) }
            }
        }
        // Tous les widgets ajoutés, y compris ceux que l'accueil n'a pas la place d'afficher.
        section(R.string.home_widgets) {
            if (placed.isEmpty()) Text(stringResource(R.string.no_home_widgets))
            placed.forEach { widget ->
                val app = appNames[widget.packageName] ?: widget.packageName
                SettingRow(app, R.string.remove) { model.widgets.remove(widget.id) }
            }
        }
        section(R.string.history) { ClearHistory(model.preferences::clearHistory) }
        section(R.string.add_widget) {
            if (providers?.isEmpty() == true) Text(stringResource(R.string.no_widgets))
        }
        items(providers.orEmpty().sortedBy { appNames[it.packageName] ?: it.packageName }) { provider ->
            val app = appNames[provider.packageName] ?: provider.packageName
            SettingRow("$app · ${provider.label}", R.string.add) { host.addWidget(provider) }
        }
        section(R.string.about) { Text(stringResource(R.string.licence)) }
    }
    renamed?.let { place ->
        NameDialog(
            title = stringResource(R.string.rename_place),
            initial = place.name.orEmpty(),
            onConfirm = {
                model.preferences.renamePlace(place.id, it)
                renamed = null
            },
            onDismiss = { renamed = null },
        )
    }
}

private fun LazyListScope.section(title: Int, content: @Composable () -> Unit) {
    item(key = title) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(vertical = 12.dp).zIndex(0f)) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

@Composable
private fun SettingRow(label: String, action: Int, onClick: () -> Unit) {
    Row(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        TextButton(onClick = onClick, modifier = Modifier.actionOn(action, label)) { Text(stringResource(action)) }
    }
}

@Composable
private fun placeLabel(place: Place, kind: PlaceKind?): String = place.name ?: when (kind) {
    PlaceKind.HOME -> stringResource(R.string.place_home)
    PlaceKind.WORK -> stringResource(R.string.place_work)
    else -> stringResource(R.string.place_other, place.id)
}

@Composable
private fun BadgeChoice(current: BadgeMode, onChoose: (BadgeMode) -> Unit) {
    Column(Modifier.selectableGroup()) {
        BadgeChoices(current, onChoose)
    }
}

@Composable
private fun BadgeChoices(current: BadgeMode, onChoose: (BadgeMode) -> Unit) {
    BadgeMode.entries.forEach { mode ->
        val label = when (mode) {
            BadgeMode.COUNT -> R.string.badge_count
            BadgeMode.DOT -> R.string.badge_dot
            BadgeMode.NONE -> R.string.badge_none
        }
        Row(
            Modifier.fillMaxWidth().selectable(mode == current, role = Role.RadioButton) {
                onChoose(mode)
            }.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = mode == current, onClick = null)
            Text(stringResource(label), Modifier.padding(start = 12.dp))
        }
    }
}

@Composable
private fun ClearHistory(onClear: () -> Unit) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    Text(stringResource(R.string.history_explained))
    TextButton(onClick = { confirming = true }) { Text(stringResource(R.string.clear_history)) }
    if (confirming) {
        ConfirmDialog(
            title = stringResource(R.string.clear_history),
            confirm = stringResource(R.string.confirm_clear),
            onConfirm = {
                confirming = false
                onClear()
            },
            onDismiss = { confirming = false },
        )
    }
}
