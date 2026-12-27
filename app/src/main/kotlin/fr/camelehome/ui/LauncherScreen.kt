package fr.camelehome.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.camelehome.domain.HomeLayout
import fr.camelehome.domain.Posture
import fr.camelehome.notifications.badgeCounts
import fr.camelehome.ui.appmenu.AppMenu
import fr.camelehome.ui.common.Badges
import fr.camelehome.ui.common.LocalBadges
import fr.camelehome.ui.drawer.DrawerScreen
import fr.camelehome.ui.home.HomeScreen
import fr.camelehome.ui.settings.OnboardingScreen
import fr.camelehome.ui.settings.SettingsScreen
import fr.camelehome.ui.theme.ChameleonBackground

@Composable
fun LauncherScreen(model: LauncherViewModel, host: HostActions) {
    val library by model.library.collectAsStateWithLifecycle()
    val view by model.viewState.collectAsStateWithLifecycle()
    val home by model.home.state.collectAsStateWithLifecycle()
    // Ni import ni localisation tant que l'accueil n'est pas à l'écran.
    val atHome = view.screen == Screen.HOME && library.settings.onboardingDone
    LifecycleResumeEffect(model, atHome) {
        if (atHome) model.home.resume()
        onPauseOrDispose { model.home.pause() }
    }
    BackHandler(enabled = view.screen != Screen.HOME) {
        when {
            view.selection.isNotEmpty() -> model.selection.clear()
            else -> model.show(Screen.HOME)
        }
    }
    val notifications by model.notifications.notifications.collectAsStateWithLifecycle()
    val badges = remember(notifications, library.settings.badges) {
        Badges(badgeCounts(notifications), library.settings.badges)
    }
    CompositionLocalProvider(LocalBadges provides badges) {
        Surface(Modifier.fillMaxSize()) {
            ChameleonBackground(home.placeKind.takeIf { view.screen == Screen.HOME }) {
                BoxWithConstraints(Modifier.safeDrawingPadding().fillMaxSize()) {
                    val layout = HomeLayout.of(maxWidth.value.toInt(), maxHeight.value.toInt(), home.posture)
                    LaunchedEffect(layout.suggestions) { model.home.setCapacity(layout.suggestions) }
                    when {
                        library.loaded && !library.settings.onboardingDone ->
                            OnboardingScreen(host, model.preferences::finishOnboarding)
                        view.screen == Screen.DRAWER ->
                            DrawerScreen(
                                library,
                                view,
                                model,
                                layout.drawerHasGroupPane,
                                splitOnFold = home.posture == Posture.BOOK,
                            )
                        view.screen == Screen.SETTINGS -> SettingsScreen(library, model, host)
                        else -> HomeScreen(library, home, model, layout, host)
                    }
                    library.apps.firstOrNull { it.key == view.menuApp }?.let {
                        val reason = home.suggestions.firstOrNull { s -> s.app == it.key.encode() }?.reason
                        AppMenu(it, library, model, view.screen == Screen.HOME, home.placeId, reason)
                    }
                }
            }
        }
    }
}
