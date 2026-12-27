package fr.camelehome.ui.home

import android.text.format.DateFormat
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import fr.camelehome.R
import fr.camelehome.domain.HomeLayout
import fr.camelehome.domain.PlaceKind
import fr.camelehome.ui.LauncherViewModel
import fr.camelehome.ui.LibraryState
import fr.camelehome.ui.Screen
import fr.camelehome.ui.common.AppTile
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

private const val SWIPE_THRESHOLD = 120f
private const val EVENING = 18
private const val NIGHT_END = 5

/** Une seule page : contexte, cartes, applications suggérées. */
@Composable
fun HomeScreen(
    library: LibraryState,
    home: HomeState,
    model: LauncherViewModel,
    layout: HomeLayout,
    cards: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val swipeUp = Modifier.pointerInput(Unit) {
        var distance = 0f
        detectVerticalDragGestures(
            onDragStart = { distance = 0f },
            onDragEnd = { if (distance < -SWIPE_THRESHOLD) model.show(Screen.DRAWER) },
        ) { _, amount -> distance += amount }
    }
    val content = modifier.fillMaxSize().then(swipeUp).padding(horizontal = 16.dp)
    when (layout.arrangement) {
        HomeLayout.Arrangement.SIDE_BY_SIDE -> Row(content) {
            Pane(Modifier.weight(1f)) {
                Header(home)
                cards()
            }
            // Gouttière centrale : rien n'est posé sur le pli.
            Spacer(Modifier.width(32.dp))
            Pane(Modifier.weight(1f)) {
                Spacer(Modifier.weight(1f))
                Suggestions(library, home, model, layout)
                AllAppsButton(model)
            }
        }
        HomeLayout.Arrangement.TABLETOP -> Column(content) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Header(home, large = true)
                cards()
            }
            Spacer(Modifier.padding(12.dp))
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Suggestions(library, home, model, layout)
                AllAppsButton(model)
            }
        }
        HomeLayout.Arrangement.SINGLE -> Column(content, horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                Header(home)
                cards()
            }
            Suggestions(library, home, model, layout)
            AllAppsButton(model)
        }
    }
}

@Composable
private fun Pane(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, content = content)
}

@Composable
private fun Header(home: HomeState, large: Boolean = false) {
    val owner = LocalLifecycleOwner.current
    val now by produceState(LocalDateTime.now(), owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = LocalDateTime.now()
                delay((60 - value.second) * 1_000L)
            }
        }
    }
    val timePattern = if (DateFormat.is24HourFormat(LocalContext.current)) "HH:mm" else "h:mm"
    val greeting = stringResource(
        if (now.hour >= EVENING || now.hour < NIGHT_END) R.string.good_evening else R.string.good_morning,
    )
    val place = home.placeName ?: when (home.placeKind) {
        PlaceKind.HOME -> stringResource(R.string.place_home)
        PlaceKind.WORK -> stringResource(R.string.place_work)
        else -> null
    }
    Column(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 16.dp, start = 4.dp)) {
        Text(
            now.format(DateTimeFormatter.ofPattern(timePattern)),
            style = if (large) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displayMedium,
        )
        Text(
            now.format(DateTimeFormatter.ofPattern("EEEE d MMMM", LocalConfiguration.current.locales[0])),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            listOfNotNull(greeting, place).joinToString(" · "),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
        )
    }
}

@Composable
private fun Suggestions(library: LibraryState, home: HomeState, model: LauncherViewModel, layout: HomeLayout) {
    val apps = library.apps.associateBy { it.key.encode() }
    val shown = home.suggestions.mapNotNull { apps[it.app] }.take(layout.suggestions)
    shown.chunked(layout.columns).forEach { row ->
        Row(Modifier.fillMaxWidth()) {
            row.forEach { app ->
                AppTile(
                    app = app,
                    model = model,
                    onClick = { model.launchApp(app.key) },
                    onLongClick = { model.openMenu(app.key) },
                    modifier = Modifier.weight(1f),
                )
            }
            repeat(layout.columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun AllAppsButton(model: LauncherViewModel) {
    FilledTonalButton(onClick = { model.show(Screen.DRAWER) }, modifier = Modifier.padding(vertical = 12.dp)) {
        Text(stringResource(R.string.all_apps))
    }
}
