package fr.camelehome.ui.home

import fr.camelehome.context.DeviceContext
import fr.camelehome.context.UsageEvent
import fr.camelehome.data.AppDatabase
import fr.camelehome.data.SettingsStore
import fr.camelehome.data.toEntity
import fr.camelehome.domain.AppInfo
import fr.camelehome.domain.AppKey
import fr.camelehome.domain.Launch
import fr.camelehome.domain.Posture
import fr.camelehome.domain.Situation
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private const val MINUTES_PER_HOUR = 60
private const val RECENT_MS = 30 * 60_000L
private const val SEQUENCE_MS = 10 * 60_000L
private const val SAME_LAUNCH_MS = 10_000L
private const val IMPORT_MS = 14 * 86_400_000L
private const val HISTORY_MS = 90 * 86_400_000L

/** Historique des ouvertures : celles du launcher, et celles importées des statistiques d'utilisation. */
class LaunchRecorder(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val device: DeviceContext,
    private val current: () -> HomeState,
    private val clock: () -> Long,
) {
    /** La situation à [time] ; au-delà d'une demi-heure, seuls l'heure et le jour sont sûrs. */
    private fun context(time: Long, previousApp: String?): Situation {
        val local = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault())
        val recent = clock() - time < RECENT_MS
        return Situation(
            time = time,
            minuteOfDay = local.hour * MINUTES_PER_HOUR + local.minute,
            dayOfWeek = local.dayOfWeek.value,
            placeId = current().placeId.takeIf { recent },
            headset = recent && device.headset(),
            charging = recent && device.charging(),
            posture = if (recent) current().posture else Posture.FOLDED,
            previousApp = previousApp,
        )
    }

    /** La situation actuelle, telle qu'elle sera enregistrée avec un lancement. */
    suspend fun situation(time: Long = clock()): Situation =
        context(time, db.launches().lastBetween(time - SEQUENCE_MS, time))

    /** Ce que le launcher ouvre est enregistré avec son contexte, profil professionnel compris. */
    suspend fun record(app: String) {
        db.launches().insert(Launch(app, situation()).toEntity())
    }

    /** Ajoute les ouvertures faites hors du launcher ; celles qu'il a déjà notées sont ignorées. */
    suspend fun importUsage(installed: List<AppInfo>) {
        val stored = settings.settings.first().lastUsageSync
        val time = clock()
        db.launches().prune(time - HISTORY_MS)
        val since = maxOf(stored, time - IMPORT_MS)
        val events = withContext(Dispatchers.IO) { device.usageSince(since) } ?: return
        val apps = installed.groupBy { it.key.packageName }
        withContext(Dispatchers.Default) {
            val known = db.launches().since(since - SEQUENCE_MS)
            val knownByPackage = known.groupBy { AppKey.decode(it.app)?.packageName }
            var previous = known.lastOrNull { it.time <= since }?.let { it.app to it.time }
            var previousPackage: String? = null
            val imported = events.sortedBy(UsageEvent::time).mapNotNull { event ->
                // Passer d'un écran à l'autre d'une même application n'est pas une nouvelle ouverture.
                val changed = event.packageName != previousPackage
                previousPackage = event.packageName
                val app = apps[event.packageName]?.firstOrNull()?.key?.encode() ?: return@mapNotNull null
                if (!changed || event.time <= stored) return@mapNotNull null
                val recorded = knownByPackage[event.packageName].orEmpty()
                    .firstOrNull { abs(it.time - event.time) < SAME_LAUNCH_MS }
                val chained = previous?.takeIf { event.time - it.second < SEQUENCE_MS }?.first
                previous = (recorded?.app ?: app) to event.time
                if (recorded != null) null else Launch(app, context(event.time, chained)).toEntity()
            }
            db.launches().insert(*imported.toTypedArray())
        }
        settings.setLastUsageSync(time)
    }
}
