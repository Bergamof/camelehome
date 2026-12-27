package fr.camelehome

import android.app.role.RoleManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.window.layout.WindowInfoTracker
import fr.camelehome.context.postureOf
import fr.camelehome.ui.LauncherScreen
import fr.camelehome.ui.LauncherViewModel
import fr.camelehome.ui.Screen
import fr.camelehome.ui.theme.CamelehomeTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val model: LauncherViewModel by viewModels {
        val container = (application as CamelehomeApp).container
        viewModelFactory {
            initializer {
                LauncherViewModel(
                    container.apps,
                    container.database,
                    container.settings,
                    container.device,
                    container.notifications,
                    container.cards,
                    container.widgets,
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        observePosture()
        setContent {
            CamelehomeTheme { LauncherScreen(model) }
        }
        if (savedInstanceState == null) requestHomeRole()
    }

    /** Suit le pliage pendant que l'écran est visible. */
    private fun observePosture() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                WindowInfoTracker.getOrCreate(this@MainActivity).windowLayoutInfo(this@MainActivity)
                    .collect { model.home.setPosture(postureOf(it)) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Le bouton « accueil » ramène toujours à l'accueil.
        if (intent.hasCategory(Intent.CATEGORY_HOME)) model.show(Screen.HOME)
    }

    private fun requestHomeRole() {
        val roles = getSystemService(RoleManager::class.java)
        if (roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)) {
            startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME), 0)
        }
    }
}
