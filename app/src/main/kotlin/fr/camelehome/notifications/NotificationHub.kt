package fr.camelehome.notifications

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Relie le service d'écoute, créé par Android, au reste de l'application. */
object NotificationHub : NotificationSource {
    private val mutable = MutableStateFlow(emptyList<AppNotification>())
    override val notifications: StateFlow<List<AppNotification>> = mutable.asStateFlow()

    private val worker = Executors.newSingleThreadExecutor()
    private val pending = AtomicBoolean()

    @Volatile
    private var service: NotificationListener? = null

    @Volatile
    private var originals: Map<String, Notification> = emptyMap()

    fun attach(listener: NotificationListener?) {
        service = listener
        refresh()
    }

    /** Les notifications arrivées en rafale sont relues en une fois. */
    fun refresh() {
        if (pending.compareAndSet(false, true)) {
            worker.execute {
                pending.set(false)
                load()
            }
        }
    }

    private fun load() {
        val listener = service
        val current = listener?.let { runCatching { it.activeNotifications }.getOrNull() }.orEmpty()
            .filter { it.packageName != listener?.packageName && !it.isGroupSummary() }
        originals = current.associate { it.key to it.notification }
        mutable.value = if (listener == null) {
            emptyList()
        } else {
            current.map { toModel(listener, it) }.sortedByDescending { it.time }
        }
    }

    private fun StatusBarNotification.isGroupSummary() = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0

    private fun toModel(context: Context, source: StatusBarNotification): AppNotification {
        val notification = source.notification
        val extras = notification.extras
        val ranking = NotificationListenerService.Ranking()
        val ranked = service?.currentRanking?.getRanking(source.key, ranking) == true
        return AppNotification(
            id = source.key,
            packageName = source.packageName,
            userSerial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(source.user),
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
            time = source.postTime,
            count = notification.number,
            clearable = source.isClearable,
            ongoing = source.isOngoing,
            silent = ranked && ranking.importance < NotificationManager.IMPORTANCE_DEFAULT,
            actions = notification.actions.orEmpty().mapIndexed { index, action ->
                NotificationAction(index, action.title?.toString().orEmpty(), action.freeInput() != null)
            }.filter { it.label.isNotEmpty() },
        )
    }

    /** Seul un champ qui accepte un texte libre permet de répondre. */
    private fun Notification.Action.freeInput() = remoteInputs?.firstOrNull { it.allowFreeFormInput }

    override fun open(id: String): Boolean {
        val notification = originals[id] ?: return false
        val opened = notification.contentIntent?.let { send(it) } == true
        if (opened && notification.flags and Notification.FLAG_AUTO_CANCEL != 0) dismiss(id)
        return opened
    }

    override fun dismiss(id: String) {
        service?.cancelNotification(id)
    }

    override fun act(id: String, actionIndex: Int, reply: String?): Boolean {
        val action = originals[id]?.actions?.getOrNull(actionIndex)
        val intent = action?.actionIntent
        val input = action?.freeInput()
        return when {
            intent == null -> false
            reply == null -> send(intent)
            input == null -> false
            else -> send(intent, replyIntent(input, reply))
        }
    }

    private fun replyIntent(input: RemoteInput, reply: String) = Intent().also { fill ->
        val results = Bundle().apply { putCharSequence(input.resultKey, reply) }
        RemoteInput.addResultsToIntent(arrayOf(input), fill, results)
    }

    private fun send(intent: PendingIntent, fill: Intent? = null): Boolean {
        val context = service ?: return false
        // Android 14 exige d'autoriser explicitement l'ouverture d'écran demandée par l'utilisateur.
        // À partir d'Android 16, le droit n'est prêté que si le launcher est à l'écran.
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
        } else {
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
        }
        val options = ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(mode)
        return try {
            intent.send(context, 0, fill, null, null, null, options.toBundle())
            true
        } catch (error: PendingIntent.CanceledException) {
            Log.w("Camelehome", "Action de notification expirée", error)
            false
        }
    }
}
