package fr.camelehome.widgets

import android.content.Context
import android.view.View

/** Widget proposé par une application installée. */
data class WidgetProvider(
    val component: String,
    val userSerial: Long,
    val label: String,
    val packageName: String,
    val minHeightDp: Int,
)

interface WidgetGateway {
    fun providers(): List<WidgetProvider>

    /** Vue du widget à la taille donnée, ou null s'il n'existe plus. */
    fun createView(context: Context, widgetId: Int, widthDp: Int, heightDp: Int): View?

    fun exists(widgetId: Int): Boolean

    fun remove(widgetId: Int)
}
