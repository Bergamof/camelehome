package fr.camelehome.ui.drawer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import fr.camelehome.R
import fr.camelehome.domain.AppGroup
import fr.camelehome.domain.AppInfo
import fr.camelehome.domain.DrawerSection
import fr.camelehome.domain.SortMode
import fr.camelehome.domain.drawerSections
import fr.camelehome.notifications.BadgeKey
import fr.camelehome.ui.LauncherViewModel
import fr.camelehome.ui.LibraryState
import fr.camelehome.ui.ViewState
import fr.camelehome.ui.common.AppTile
import fr.camelehome.ui.common.ConfirmDialog
import fr.camelehome.ui.common.LocalBadges
import fr.camelehome.ui.common.NameDialog
import fr.camelehome.ui.common.NotificationBadge
import fr.camelehome.ui.common.actionOn
import fr.camelehome.ui.common.groupName

@Composable
fun DrawerScreen(
    library: LibraryState,
    view: ViewState,
    model: LauncherViewModel,
    groupPane: Boolean,
    modifier: Modifier = Modifier,
    splitOnFold: Boolean = false,
) {
    val sections = remember(library, view.query) {
        drawerSections(
            library.apps,
            library.groups,
            library.membership,
            library.settings.sort,
            library.usage,
            library.settings.grouped,
            view.query,
            library.preferences.hidden,
        )
    }
    Column(modifier.fillMaxSize()) {
        if (view.selection.isEmpty()) {
            DrawerToolbar(library, view, model)
        } else {
            SelectionBar(library, view, model)
        }
        val showPane = groupPane &&
            library.settings.grouped &&
            view.query.isBlank() &&
            sections.any { it.group != null }
        if (showPane) {
            Row(Modifier.fillMaxSize()) {
                // Tenu comme un livre : un volet de chaque côté du pli, rien dessus.
                GroupPane(sections, view, model, if (splitOnFold) Modifier.weight(1f) else Modifier.width(220.dp))
                if (splitOnFold) Spacer(Modifier.width(32.dp))
                val shown = sections.filter { view.shownGroup == null || it.group?.id == view.shownGroup }
                AppGrid(shown.ifEmpty { sections }, view, model, Modifier.weight(1f))
            }
        } else if (view.query.isNotBlank() && sections.all { it.apps.isEmpty() }) {
            Text(stringResource(R.string.no_result), Modifier.padding(24.dp))
        } else {
            AppGrid(sections, view, model, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun DrawerToolbar(library: LibraryState, view: ViewState, model: LauncherViewModel) {
    OutlinedTextField(
        value = view.query,
        onValueChange = model::search,
        label = { Text(stringResource(R.string.search)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        var sorting by remember { mutableStateOf(false) }
        TextButton(onClick = { sorting = true }) {
            Text(stringResource(R.string.sorted_by, stringResource(sortLabel(library.settings.sort))))
            DropdownMenu(expanded = sorting, onDismissRequest = { sorting = false }) {
                SortMode.entries.forEach { mode ->
                    DropdownMenuItem(
                        text = { Text(stringResource(sortLabel(mode))) },
                        onClick = {
                            sorting = false
                            model.options.setSort(mode)
                        },
                    )
                }
            }
        }
        FilterChip(
            selected = library.settings.grouped,
            onClick = { model.options.setGrouped(!library.settings.grouped) },
            label = { Text(stringResource(R.string.grouped)) },
        )
    }
}

private fun sortLabel(mode: SortMode) = when (mode) {
    SortMode.ALPHABETICAL -> R.string.sort_alphabetical
    SortMode.LAST_USED -> R.string.sort_last_used
    SortMode.MOST_USED -> R.string.sort_most_used
    SortMode.INSTALL_DATE -> R.string.sort_install_date
}

@Composable
private fun SelectionBar(library: LibraryState, view: ViewState, model: LauncherViewModel) {
    var naming by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(
            pluralStringResource(R.plurals.selected_count, view.selection.size, view.selection.size),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton(onClick = model.selection::clear) { Text(stringResource(R.string.cancel)) }
            GroupMenu(library.groups, model, onNewGroup = { naming = true })
            if (view.selection.any { it in library.membership }) {
                TextButton(onClick = model.selection::removeFromGroups) { Text(stringResource(R.string.ungroup)) }
            }
            TextButton(onClick = model.selection::pin) { Text(stringResource(R.string.pin)) }
            TextButton(onClick = model.selection::hide) { Text(stringResource(R.string.hide)) }
            val single = library.apps.singleOrNull { view.selection == setOf(it.key.encode()) }
            if (single != null && !single.isSystem) {
                TextButton(onClick = {
                    model.selection.clear()
                    model.apps.uninstall(single.key)
                }) { Text(stringResource(R.string.uninstall)) }
            }
        }
    }
    if (naming) {
        NameDialog(
            title = stringResource(R.string.new_group),
            onConfirm = {
                naming = false
                model.selection.createGroup(it)
            },
            onDismiss = { naming = false },
        )
    }
}

@Composable
private fun GroupMenu(groups: List<AppGroup>, model: LauncherViewModel, onNewGroup: () -> Unit) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    fun entry(action: () -> Unit) = {
        open = false
        action()
    }
    TextButton(onClick = { open = true }) {
        Text(stringResource(R.string.group))
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.auto_group)) },
                onClick = entry { model.selection.autoGroup(context::groupName) },
            )
            DropdownMenuItem(text = { Text(stringResource(R.string.new_group)) }, onClick = entry(onNewGroup))
            groups.sortedBy { it.name }.forEach { group ->
                DropdownMenuItem(text = { Text(group.name) }, onClick = entry { model.selection.addToGroup(group.id) })
            }
        }
    }
}

@Composable
private fun GroupPane(sections: List<DrawerSection>, view: ViewState, model: LauncherViewModel, modifier: Modifier) {
    LazyColumn(modifier.fillMaxHeight().padding(horizontal = 8.dp)) {
        item {
            NavigationDrawerItem(
                label = { Text(stringResource(R.string.all_groups)) },
                selected = view.shownGroup == null,
                onClick = { model.showGroup(null) },
            )
        }
        items(sections.mapNotNull { it.group }, key = { it.id }) { group ->
            NavigationDrawerItem(
                label = { Text(group.name) },
                selected = view.shownGroup == group.id,
                onClick = { model.showGroup(group.id) },
            )
        }
    }
}

@Composable
private fun AppGrid(sections: List<DrawerSection>, view: ViewState, model: LauncherViewModel, modifier: Modifier) {
    val selecting = view.selection.isNotEmpty()
    val grouped = sections.any { it.group != null }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(84.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
        modifier = modifier,
    ) {
        sections.forEach { section ->
            val group = section.group
            val collapsed = group != null && group.id in view.collapsed
            if (grouped) {
                item(key = "header-${group?.id}", span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeader(group, section.apps, collapsed, model)
                }
            }
            if (!collapsed) {
                items(section.apps, key = { it.key.encode() }) { app ->
                    val selected = app.key.encode() in view.selection
                    AppTile(
                        app = app,
                        model = model,
                        selected = if (selecting) selected else null,
                        onClick = { if (selecting) model.selection.toggle(app.key) else model.launchApp(app.key) },
                        onLongClick = {
                            if (selecting) model.selection.toggle(app.key) else model.openMenu(app.key)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(group: AppGroup?, apps: List<AppInfo>, collapsed: Boolean, model: LauncherViewModel) {
    val state = stringResource(if (collapsed) R.string.collapsed else R.string.expanded)
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (group == null) {
                    Modifier
                } else {
                    Modifier.semantics { stateDescription = state }.clickable { model.toggleCollapsed(group.id) }
                },
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val name = group?.name ?: stringResource(R.string.ungrouped)
        Text(
            if (collapsed) "$name (${apps.size})" else name,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (collapsed) {
            // Un groupe replié garde visible le total de ses notifications.
            val counts = LocalBadges.current.counts
            NotificationBadge(apps.sumOf { counts[BadgeKey(it.key.packageName, it.key.userSerial)] ?: 0 })
        }
        if (group != null) GroupEditMenu(group, model)
    }
}

/** Renommer ou supprimer un groupe. */
@Composable
private fun GroupEditMenu(group: AppGroup, model: LauncherViewModel) {
    var menu by remember { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { menu = true }, modifier = Modifier.actionOn(R.string.edit, group.name)) {
        Text(stringResource(R.string.edit))
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.rename)) },
                onClick = {
                    menu = false
                    renaming = true
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete_group)) },
                onClick = {
                    menu = false
                    deleting = true
                },
            )
        }
    }
    if (renaming) {
        NameDialog(
            title = stringResource(R.string.rename),
            initial = group.name,
            onConfirm = {
                renaming = false
                model.options.renameGroup(group.id, it)
            },
            onDismiss = { renaming = false },
        )
    }
    if (deleting) {
        ConfirmDialog(
            title = stringResource(R.string.delete_group),
            confirm = stringResource(R.string.delete_group),
            onConfirm = {
                deleting = false
                model.options.deleteGroup(group.id)
            },
            onDismiss = { deleting = false },
        )
    }
}
