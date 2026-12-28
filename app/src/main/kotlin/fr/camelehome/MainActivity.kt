package fr.camelehome

import android.Manifest
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.window.layout.WindowInfoTracker
import fr.camelehome.context.AndroidDeviceContext
import fr.camelehome.context.postureOf
import fr.camelehome.notifications.NotificationListener
import fr.camelehome.ui.Access
import fr.camelehome.ui.HostActions
import fr.camelehome.ui.LauncherScreen
import fr.camelehome.ui.LauncherViewModel
import fr.camelehome.ui.Screen
import fr.camelehome.ui.theme.CamelehomeTheme
import fr.camelehome.widgets.WidgetAdder
import fr.camelehome.widgets.WidgetProvider
import kotlinx.coroutines.launch

class MainActivity :
    ComponentActivity(),
    HostActions {
    private val container get() = (application as CamelehomeApp).container
    private lateinit var widgetAdder: WidgetAdder
    private var asked = ""
    private var askedAt = 0L
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Après plusieurs refus, Android répond aussitôt sans rien montrer : il reste la fiche de l'application.
        val silent = SystemClock.elapsedRealtime() - askedAt < SILENT_REFUSAL_MS
        if (!granted && silent && !shouldShowRequestPermissionRationale(asked)) openOwnDetails()
        model.home.resume()
    }

    private val model: LauncherViewModel by viewModels {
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
        widgetAdder = WidgetAdder(this, container.widgets) { id, packageName, height ->
            model.widgets.added(id, packageName, height)
            model.show(Screen.HOME)
        }
        widgetAdder.restore(savedInstanceState)
        observePosture()
        setContent {
            CamelehomeTheme { LauncherScreen(model, this) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        widgetAdder.save(outState)
    }

    override fun onStart() {
        super.onStart()
        container.widgets.host.startListening()
    }

    override fun onStop() {
        container.widgets.host.stopListening()
        super.onStop()
    }

    @Deprecated("Seule voie pour la configuration d'un widget via AppWidgetHost.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        widgetAdder.onActivityResult(requestCode, resultCode)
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

    override fun isGranted(access: Access): Boolean = when (access) {
        Access.HOME_ROLE -> getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
        Access.LOCATION -> AndroidDeviceContext.hasLocationPermission(this)
        Access.CALENDAR ->
            checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
        Access.USAGE -> AndroidDeviceContext.hasUsageAccess(this)
        Access.NOTIFICATIONS -> getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(ComponentName(this, NotificationListener::class.java))
    }

    override fun request(access: Access) {
        when (access) {
            Access.HOME_ROLE -> startActivityForResult(
                getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_HOME),
                0,
            )
            Access.LOCATION -> ask(Manifest.permission.ACCESS_COARSE_LOCATION)
            Access.CALENDAR -> ask(Manifest.permission.READ_CALENDAR)
            Access.USAGE -> open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            Access.NOTIFICATIONS -> open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }

    private fun ask(name: String) {
        asked = name
        askedAt = SystemClock.elapsedRealtime()
        permission.launch(name)
    }

    override fun openOwnDetails() =
        open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))

    override fun addWidget(provider: WidgetProvider) = widgetAdder.add(provider)

    private fun open(intent: Intent) {
        runCatching { startActivity(intent) }.onFailure { Log.w("Camelehome", "Réglage introuvable", it) }
    }

    private companion object {
        const val SILENT_REFUSAL_MS = 500L
    }
}
