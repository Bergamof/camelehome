package fr.camelehome.widgets

import android.Manifest
import android.app.AlarmManager
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.util.Log
import fr.camelehome.domain.Card
import fr.camelehome.domain.relevantCards
import fr.camelehome.notifications.NotificationListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val WINDOW_MS = 12 * 3_600_000L
private const val COLUMN_BEGIN = 2
private const val COLUMN_END = 3

class AndroidCardSource(private val context: Context) : CardSource {
    override suspend fun cards(now: Long): List<Card> = withContext(Dispatchers.IO) {
        val battery = context.getSystemService(BatteryManager::class.java)
        relevantCards(
            now = now,
            media = controller()?.let(::toCard),
            events = events(now),
            nextAlarm = context.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime,
            batteryPercent = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY),
            charging = battery.isCharging,
        )
    }

    /** La lecture en cours demande l'accès aux notifications. */
    private fun controller(): MediaController? = try {
        context.getSystemService(MediaSessionManager::class.java)
            .getActiveSessions(ComponentName(context, NotificationListener::class.java))
            .firstOrNull { it.metadata != null }
    } catch (error: SecurityException) {
        Log.d("Camelehome", "Lecture en cours inaccessible sans accès aux notifications", error)
        null
    }

    private fun toCard(controller: MediaController): Card.Media? {
        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: return null
        return Card.Media(
            title = title,
            artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
            playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING,
            packageName = controller.packageName,
        )
    }

    private fun events(now: Long): List<Card.Event> {
        val granted = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) return emptyList()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, now)
            ContentUris.appendId(it, now + WINDOW_MS)
        }.build()
        val columns = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
        )
        // Les événements sur la journée entière ne sont pas des rendez-vous à venir.
        val where = "${CalendarContract.Instances.ALL_DAY} = 0 AND ${CalendarContract.Instances.VISIBLE} = 1"
        return context.contentResolver
            .query(uri, columns, where, null, CalendarContract.Instances.BEGIN)
            ?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val title = cursor.getString(1).orEmpty()
                        add(
                            Card.Event(
                                id = cursor.getLong(0),
                                title = title,
                                begin = cursor.getLong(COLUMN_BEGIN),
                                end = cursor.getLong(COLUMN_END),
                            ),
                        )
                    }
                }
            }.orEmpty()
    }

    override fun media(command: MediaCommand) {
        val controller = controller() ?: return
        val controls = controller.transportControls
        when (command) {
            MediaCommand.PREVIOUS -> controls.skipToPrevious()
            MediaCommand.NEXT -> controls.skipToNext()
            MediaCommand.TOGGLE ->
                if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
                    controls.pause()
                } else {
                    controls.play()
                }
        }
    }

    override fun open(card: Card) {
        val intent = when (card) {
            is Card.Event -> Intent(
                Intent.ACTION_VIEW,
                ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, card.id),
            )
            is Card.Alarm -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            is Card.Battery -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            is Card.Media -> context.packageManager.getLaunchIntentForPackage(card.packageName)
        } ?: return
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Log.w("Camelehome", "Aucune application pour ouvrir la carte", it) }
    }
}
