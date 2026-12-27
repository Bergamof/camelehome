package fr.camelehome.notifications

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Actif seulement si l'utilisateur accorde l'accès aux notifications. */
class NotificationListener : NotificationListenerService() {
    override fun onListenerConnected() = NotificationHub.attach(this)

    override fun onListenerDisconnected() = NotificationHub.attach(null)

    override fun onNotificationPosted(notification: StatusBarNotification) = NotificationHub.refresh()

    override fun onNotificationRemoved(notification: StatusBarNotification) = NotificationHub.refresh()
}
