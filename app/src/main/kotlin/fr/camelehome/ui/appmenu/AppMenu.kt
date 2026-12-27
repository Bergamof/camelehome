package fr.camelehome.ui.appmenu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.camelehome.R
import fr.camelehome.domain.AppInfo
import fr.camelehome.ui.LauncherViewModel
import fr.camelehome.ui.LibraryState

@Composable
fun MenuEntry(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    )
}

/** Menu d'une application, commun à l'accueil et à la liste complète. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppMenu(app: AppInfo, library: LibraryState, model: LauncherViewModel, fromHome: Boolean, placeId: Long?) {
    val close = { model.openMenu(null) }
    val id = app.key.encode()
    val shortcuts = remember(app.key) { model.apps.shortcuts(app.key) }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Text(
                app.label,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            val notifications by model.notifications.notifications.collectAsStateWithLifecycle()
            notifications.filter { it.packageName == app.key.packageName && it.userSerial == app.key.userSerial }
                .forEach { key(it.id) { NotificationEntry(it, model.notifications, close) } }
            shortcuts.forEach { shortcut ->
                MenuEntry(shortcut.label) {
                    close()
                    model.apps.startShortcut(shortcut)
                }
            }
            if (shortcuts.isNotEmpty()) HorizontalDivider()
            if (fromHome) {
                SuggestionEntries(app, model, placeId, close)
            } else {
                MenuEntry(stringResource(R.string.select)) { model.selection.toggle(app.key) }
            }
            val pinned = id in library.preferences.pinned
            MenuEntry(stringResource(if (pinned) R.string.unpin else R.string.pin)) {
                close()
                model.apps.setPinned(app.key, !pinned)
            }
            val hidden = id in library.preferences.hidden
            MenuEntry(stringResource(if (hidden) R.string.unhide else R.string.hide)) {
                close()
                model.apps.setHidden(app.key, !hidden)
            }
            MenuEntry(stringResource(R.string.app_info)) {
                close()
                model.apps.openDetails(app.key)
            }
            if (!app.isSystem) {
                MenuEntry(stringResource(R.string.uninstall)) {
                    close()
                    model.apps.uninstall(app.key)
                }
            }
        }
    }
}

/** Entrées propres aux suggestions de l'accueil. */
@Composable
private fun SuggestionEntries(app: AppInfo, model: LauncherViewModel, placeId: Long?, close: () -> Unit) {
    if (placeId != null) {
        MenuEntry(stringResource(R.string.not_here)) {
            close()
            model.apps.blockAt(app.key, placeId)
        }
    }
    MenuEntry(stringResource(R.string.never_suggest)) {
        close()
        model.apps.neverSuggest(app.key)
    }
}
