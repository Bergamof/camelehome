package fr.camelehome.ui.home

import android.text.format.DateFormat
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card as MaterialCard
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import fr.camelehome.R
import fr.camelehome.domain.Card
import fr.camelehome.domain.HomeLayout
import fr.camelehome.domain.PlaceKind
import fr.camelehome.domain.PlacedWidget
import fr.camelehome.domain.rankWidgets
import fr.camelehome.domain.shareSlots
import fr.camelehome.ui.HostActions
import fr.camelehome.ui.LauncherViewModel
import fr.camelehome.ui.LibraryState
import fr.camelehome.ui.Screen
import fr.camelehome.ui.common.AppTile
import fr.camelehome.ui.widgets.CardView
import fr.camelehome.ui.widgets.HostedWidget
import fr.camelehome.widgets.WidgetProvider
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

private const val SWIPE_THRESHOLD = 120f
private const val EVENING = 18
private const val NIGHT_END = 5
private const val LARGE_FONT = 1.3f

/** Une seule page : contexte, cartes, applications suggérées. */
@Composable
fun HomeScreen(
    library: LibraryState,
    home: HomeState,
    model: LauncherViewModel,
    layout: HomeLayout,
    host: HostActions,
    modifier: Modifier = Modifier,
) {
    val swipeUp = Modifier.pointerInput(Unit) {
        var distance = 0f
        detectVerticalDragGestures(
            onDragStart = { distance = 0f },
            onDragEnd = { if (distance < -SWIPE_THRESHOLD) model.show(Screen.DRAWER) },
        ) { _, amount -> distance += amount }
    }
    val widgets by model.widgets.placed.collectAsStateWithLifecycle()
    val wide = layout.arrangement == HomeLayout.Arrangement.SIDE_BY_SIDE
    // Appareil posé : la lecture en cours se commande sur la moitié basse.
    val tabletop = layout.arrangement == HomeLayout.Arrangement.TABLETOP
    val media = home.cards.filterIsInstance<Card.Media>().takeIf { tabletop }.orEmpty()
    val offer = home.widgetOffers.firstOrNull { offered ->
        widgets.none { it.packageName == offered.packageName } &&
            offered.component !in library.settings.dismissedWidgets
    }
    val cards: @Composable () -> Unit = {
        Glance(home.cards - media.toSet(), widgets, home, model, layout, wide)
        if (offer != null) WidgetOffer(offer, library, model, host)
    }
    Arranged(
        layout = layout,
        modifier = modifier.fillMaxSize().then(swipeUp).padding(horizontal = 16.dp),
        header = { large -> Header(home, large) },
        cards = cards,
        media = { media.forEach { CardView(it, model.home.cardSource, model.home::media) } },
        apps = {
            Suggestions(library, home, model, layout)
            AllAppsButton(model)
        },
    )
}

/** Place les blocs de l'accueil selon l'écran. */
@Composable
private fun Arranged(
    layout: HomeLayout,
    modifier: Modifier,
    header: @Composable (large: Boolean) -> Unit,
    cards: @Composable () -> Unit,
    media: @Composable () -> Unit,
    apps: @Composable () -> Unit,
) {
    val top: @Composable ColumnScope.() -> Unit = {
        header(layout.arrangement == HomeLayout.Arrangement.TABLETOP)
        cards()
    }
    when (layout.arrangement) {
        HomeLayout.Arrangement.SIDE_BY_SIDE -> Row(modifier) {
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), content = top)
            // Gouttière centrale : rien n'est posé sur le pli.
            Spacer(Modifier.width(32.dp))
            BottomColumn(Modifier.weight(1f).fillMaxHeight()) { apps() }
        }
        HomeLayout.Arrangement.TABLETOP -> Column(modifier) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), content = top)
            Spacer(Modifier.padding(12.dp))
            BottomColumn(Modifier.weight(1f).fillMaxWidth()) {
                media()
                apps()
            }
        }
        // En grands caractères, toute la page défile plutôt que d'écraser les cartes.
        HomeLayout.Arrangement.SINGLE -> if (LocalDensity.current.fontScale >= LARGE_FONT) {
            Column(modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                top()
                apps()
            }
        } else {
            Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), content = top)
                apps()
            }
        }
    }
}

/** Contenu calé en bas, sous le pouce, et défilable s'il dépasse. */
@Composable
private fun BottomColumn(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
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

/** Cartes et widgets, dans la limite des emplacements de l'écran. */
@Composable
private fun Glance(
    cards: List<Card>,
    widgets: List<PlacedWidget>,
    home: HomeState,
    model: LauncherViewModel,
    layout: HomeLayout,
    wide: Boolean,
) {
    val (cardCount, widgetCount) = shareSlots(layout.cards, cards.size, widgets.size)
    val items: List<@Composable (Modifier) -> Unit> =
        cards.take(cardCount).map { card ->
            @Composable { modifier: Modifier -> CardView(card, model.home.cardSource, model.home::media, modifier) }
        } + rankWidgets(widgets, home.scores).take(widgetCount).map { widget ->
            @Composable { modifier: Modifier -> HostedWidget(widget, wide, model.widgets, modifier) }
        }
    items.chunked(layout.cardColumns).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { it(Modifier.weight(1f)) }
            repeat(layout.cardColumns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun WidgetOffer(offer: WidgetProvider, library: LibraryState, model: LauncherViewModel, host: HostActions) {
    val app = library.apps.firstOrNull { it.key.packageName == offer.packageName }?.label ?: offer.label
    MaterialCard(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            Text(stringResource(R.string.widget_offer, app), style = MaterialTheme.typography.bodyMedium)
            Row {
                TextButton(onClick = { host.addWidget(offer) }) { Text(stringResource(R.string.add)) }
                TextButton(onClick = { model.preferences.dismissWidgetOffer(offer.component) }) {
                    Text(stringResource(R.string.no_thanks))
                }
            }
        }
    }
}

@Composable
private fun Suggestions(library: LibraryState, home: HomeState, model: LauncherViewModel, layout: HomeLayout) {
    val apps = remember(library.apps) { library.apps.associateBy { it.key.encode() } }
    val shown = home.suggestions.mapNotNull { apps[it.app] }.take(layout.suggestions)
    shown.chunked(layout.columns).forEach { row ->
        Row(Modifier.fillMaxWidth()) {
            row.forEach { app ->
                key(app.key) {
                    AppTile(
                        app = app,
                        model = model,
                        onClick = { model.launchApp(app.key) },
                        onLongClick = { model.openMenu(app.key) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            repeat(layout.columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun AllAppsButton(model: LauncherViewModel) {
    FlowRow(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ElevatedButton(onClick = { model.show(Screen.DRAWER) }) { Text(stringResource(R.string.all_apps)) }
        ElevatedButton(onClick = { model.show(Screen.SETTINGS) }) { Text(stringResource(R.string.settings)) }
    }
}
