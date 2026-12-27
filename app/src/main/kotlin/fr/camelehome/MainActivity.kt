package fr.camelehome

import android.app.role.RoleManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.camelehome.ui.LauncherScreen
import fr.camelehome.ui.LauncherViewModel
import fr.camelehome.ui.Screen
import fr.camelehome.ui.theme.CamelehomeTheme

class MainActivity : ComponentActivity() {
    private val model: LauncherViewModel by viewModels {
        val container = (application as CamelehomeApp).container
        viewModelFactory {
            initializer { LauncherViewModel(container.apps, container.database, container.settings) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CamelehomeTheme { LauncherScreen(model) }
        }
        if (savedInstanceState == null) requestHomeRole()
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
