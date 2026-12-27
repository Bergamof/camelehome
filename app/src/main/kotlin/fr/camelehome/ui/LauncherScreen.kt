package fr.camelehome.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.camelehome.R
import fr.camelehome.domain.HomeLayout
import fr.camelehome.domain.Posture
import fr.camelehome.ui.appmenu.AppMenu
import fr.camelehome.ui.drawer.DrawerScreen

@Composable
fun LauncherScreen(model: LauncherViewModel, posture: Posture = Posture.FOLDED) {
    val library by model.library.collectAsStateWithLifecycle()
    val view by model.viewState.collectAsStateWithLifecycle()
    BackHandler(enabled = view.screen != Screen.HOME) {
        when {
            view.selection.isNotEmpty() -> model.selection.clear()
            else -> model.show(Screen.HOME)
        }
    }
    Surface(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.safeDrawingPadding().fillMaxSize()) {
            val layout = HomeLayout.of(maxWidth.value.toInt(), maxHeight.value.toInt(), posture)
            when (view.screen) {
                Screen.DRAWER -> DrawerScreen(library, view, model, layout.drawerHasGroupPane)
                else -> Button(
                    onClick = { model.show(Screen.DRAWER) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) { Text(stringResource(R.string.all_apps)) }
            }
            library.apps.firstOrNull { it.key == view.menuApp }?.let { AppMenu(it, library, model) }
        }
    }
}
