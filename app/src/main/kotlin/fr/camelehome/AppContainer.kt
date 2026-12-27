package fr.camelehome

import android.app.Application
import android.content.Context
import fr.camelehome.context.AndroidDeviceContext
import fr.camelehome.context.DeviceContext
import fr.camelehome.data.AppDatabase
import fr.camelehome.data.AppSource
import fr.camelehome.data.SettingsStore
import fr.camelehome.data.SystemAppSource
import fr.camelehome.data.settingsDataStore
import fr.camelehome.notifications.NotificationHub
import fr.camelehome.notifications.NotificationSource

/** Injection manuelle des dépendances. */
class AppContainer(context: Context) {
    val database by lazy { AppDatabase.create(context) }
    val apps: AppSource by lazy { SystemAppSource(context) }
    val device: DeviceContext by lazy { AndroidDeviceContext(context) }
    val notifications: NotificationSource = NotificationHub
    val settings by lazy { SettingsStore(context.settingsDataStore) }
}

class CamelehomeApp : Application() {
    val container by lazy { AppContainer(this) }
}
