package fr.camelehome.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.UserHandle
import android.os.UserManager
import android.util.SizeF
import android.view.View

private const val HOST_ID = 1024

class AndroidWidgets(private val context: Context) : WidgetGateway {
    private val manager = AppWidgetManager.getInstance(context)
    private val users = context.getSystemService(UserManager::class.java)
    val host = AppWidgetHost(context, HOST_ID)

    override fun providers(): List<WidgetProvider> = users.userProfiles.flatMap { user ->
        manager.getInstalledProvidersForProfile(user).map { toProvider(it, user) }
    }

    private fun toProvider(info: AppWidgetProviderInfo, user: UserHandle) = WidgetProvider(
        component = info.provider.flattenToString(),
        userSerial = users.getSerialNumberForUser(user),
        label = info.loadLabel(context.packageManager),
        packageName = info.provider.packageName,
        minHeightDp = (info.minHeight / context.resources.displayMetrics.density).toInt(),
    )

    fun component(provider: WidgetProvider): ComponentName? = ComponentName.unflattenFromString(provider.component)

    fun user(provider: WidgetProvider): UserHandle? = users.getUserForSerialNumber(provider.userSerial)

    fun info(widgetId: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(widgetId)

    fun bindIfAllowed(widgetId: Int, user: UserHandle, component: ComponentName): Boolean =
        manager.bindAppWidgetIdIfAllowed(widgetId, user, component, Bundle())

    override fun createView(context: Context, widgetId: Int, widthDp: Int, heightDp: Int): View? {
        val info = info(widgetId) ?: return null
        return host.createView(context, widgetId, info).apply {
            updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp.toFloat(), heightDp.toFloat())))
        }
    }

    override fun exists(widgetId: Int): Boolean = info(widgetId) != null

    override fun remove(widgetId: Int) = host.deleteAppWidgetId(widgetId)
}
