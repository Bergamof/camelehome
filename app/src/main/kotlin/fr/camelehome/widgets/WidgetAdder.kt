package fr.camelehome.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

private const val CONFIGURE_REQUEST = 42
private const val PENDING_ID = "pendingWidgetId"
private const val PENDING_PACKAGE = "pendingWidgetPackage"
private const val PENDING_HEIGHT = "pendingWidgetHeight"

/**
 * Ajout d'un widget en trois temps : réservation, accord de l'utilisateur, puis configuration si le widget
 * en demande une. L'état en attente survit à la recréation de l'écran.
 */
class WidgetAdder(
    private val activity: ComponentActivity,
    private val widgets: AndroidWidgets,
    private val onAdded: (widgetId: Int, packageName: String, heightDp: Int) -> Unit,
) {
    private var pending: Triple<Int, String, Int>? = null

    private val bind = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) configure() else cancel()
    }

    fun restore(state: Bundle?) {
        if (state == null || !state.containsKey(PENDING_ID)) return
        val packageName = state.getString(PENDING_PACKAGE).orEmpty()
        pending = Triple(state.getInt(PENDING_ID), packageName, state.getInt(PENDING_HEIGHT))
    }

    fun save(state: Bundle) {
        val (id, packageName, height) = pending ?: return
        state.putInt(PENDING_ID, id)
        state.putString(PENDING_PACKAGE, packageName)
        state.putInt(PENDING_HEIGHT, height)
    }

    fun add(provider: WidgetProvider) {
        val component = widgets.component(provider) ?: return
        val user = widgets.user(provider) ?: return
        val id = widgets.host.allocateAppWidgetId()
        pending = Triple(id, provider.packageName, provider.minHeightDp)
        if (widgets.bindIfAllowed(id, user, component)) {
            configure()
        } else {
            bind.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, component)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, user),
            )
        }
    }

    /** Résultat de l'écran de configuration du widget. */
    fun onActivityResult(requestCode: Int, resultCode: Int) {
        if (requestCode != CONFIGURE_REQUEST) return
        if (resultCode == Activity.RESULT_OK) finish() else cancel()
    }

    private fun configure() {
        val id = pending?.first ?: return
        val info = widgets.info(id)
        val optional = info != null &&
            info.widgetFeatures and android.appwidget.AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        if (info?.configure == null || optional) {
            finish()
            return
        }
        try {
            widgets.host.startAppWidgetConfigureActivityForResult(activity, id, 0, CONFIGURE_REQUEST, null)
        } catch (error: ActivityNotFoundException) {
            Log.w("Camelehome", "Configuration du widget introuvable", error)
            cancel()
        } catch (error: SecurityException) {
            Log.w("Camelehome", "Configuration du widget refusée", error)
            cancel()
        }
    }

    private fun finish() {
        val (id, packageName, height) = pending ?: return
        pending = null
        onAdded(id, packageName, height)
    }

    private fun cancel() {
        pending?.let { widgets.remove(it.first) }
        pending = null
    }
}
