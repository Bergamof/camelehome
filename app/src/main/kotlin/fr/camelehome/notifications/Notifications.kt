package fr.camelehome.notifications

import kotlinx.coroutines.flow.StateFlow

/** Bouton proposé par une notification ; [isReply] quand il attend un texte. */
data class NotificationAction(val index: Int, val label: String, val isReply: Boolean)

/** Une notification en cours. Elle reste en mémoire vive et n'est jamais enregistrée ni journalisée. */
data class AppNotification(
    val id: String,
    val packageName: String,
    val userSerial: Long,
    val title: String,
    val text: String,
    val time: Long,
    val count: Int = 1,
    val clearable: Boolean = true,
    /** Notification permanente (lecture, navigation…). */
    val ongoing: Boolean = false,
    val silent: Boolean = false,
    val actions: List<NotificationAction> = emptyList(),
)

interface NotificationSource {
    val notifications: StateFlow<List<AppNotification>>

    fun open(id: String): Boolean

    fun dismiss(id: String)

    /** Déclenche l'action, avec [reply] pour une réponse directe. Retourne false en cas d'échec. */
    fun act(id: String, actionIndex: Int, reply: String? = null): Boolean
}

/** Identifie l'application d'une notification, quel que soit l'écran de lancement. */
data class BadgeKey(val packageName: String, val userSerial: Long)

/** Nombre affiché sur l'icône de chaque application ; les notifications permanentes ne comptent pas. */
fun badgeCounts(notifications: List<AppNotification>): Map<BadgeKey, Int> = notifications
    .filterNot { it.ongoing }
    .groupBy { BadgeKey(it.packageName, it.userSerial) }
    .mapValues { (_, all) -> all.sumOf { it.count.coerceAtLeast(1) } }
