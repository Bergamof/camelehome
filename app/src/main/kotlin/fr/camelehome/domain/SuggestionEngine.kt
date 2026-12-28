package fr.camelehome.domain

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min

private const val DAY_MS = 86_400_000.0
private const val MINUTES_PER_DAY = 1440

/** Pourquoi une application est proposée : le facteur qui pèse le plus. */
enum class Reason { PINNED, TIME, PLACE, HEADSET, CHARGING, POSTURE, SEQUENCE, FREQUENT, DEFAULT }

data class Suggestion(val app: String, val score: Double, val reason: Reason)

data class Preferences(
    val pinned: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val neverSuggest: Set<String> = emptySet(),
    /** Application vers les lieux où elle ne doit pas être proposée. */
    val blockedPlaces: Map<String, Set<Long>> = emptyMap(),
)

/**
 * Score = somme des lancements passés, chacun pondéré par son ancienneté et sa ressemblance avec la situation
 * actuelle. Calcul local, déterministe et explicable.
 */
class SuggestionEngine(private val halfLifeDays: Double = 14.0) {

    fun scores(history: List<Launch>, now: Situation): Map<String, Suggestion> {
        val totals = HashMap<String, Double>()
        val gains = HashMap<String, HashMap<Reason, Double>>()
        for (launch in history) {
            val age = (now.time - launch.situation.time).coerceAtLeast(0) / DAY_MS
            val decay = exp(-ln(2.0) * age / halfLifeDays)
            val factors = factors(launch.situation, now)
            val weight = factors.values.fold(decay) { acc, factor -> acc * factor }
            totals.merge(launch.app, weight, Double::plus)
            val appGains = gains.getOrPut(launch.app) { HashMap() }
            factors.forEach { (reason, factor) ->
                if (factor >
                    1.0
                ) {
                    appGains.merge(reason, (factor - 1) * decay, Double::plus)
                }
            }
        }
        return totals.mapValues { (app, score) ->
            val reason = gains[app]?.maxByOrNull { it.value }?.key ?: Reason.FREQUENT
            Suggestion(app, score, reason)
        }
    }

    /**
     * Applications à afficher. Les épinglées d'abord, puis les meilleurs scores, complétés par [defaults].
     * [previous] est l'affichage précédent : une application y garde sa place si son score reste proche.
     */
    @Suppress("LongParameterList")
    fun suggest(
        history: List<Launch>,
        now: Situation,
        available: Set<String>,
        count: Int,
        preferences: Preferences = Preferences(),
        defaults: List<String> = emptyList(),
        notifying: Set<String> = emptySet(),
        previous: List<String> = emptyList(),
    ): List<Suggestion> {
        fun allowed(app: String) = app in available &&
            app !in preferences.hidden &&
            app !in preferences.neverSuggest &&
            now.placeId !in preferences.blockedPlaces[app].orEmpty()

        val pinned = preferences.pinned
            .filter {
                it in available && it !in preferences.hidden && now.placeId !in preferences.blockedPlaces[it].orEmpty()
            }
            .take(count)
            .map { Suggestion(it, Double.MAX_VALUE, Reason.PINNED) }
        val taken = pinned.mapTo(HashSet()) { it.app }
        val ranked = scores(history, now).values
            .filter { allowed(it.app) && it.app !in taken }
            .map { if (it.app in notifying) it.copy(score = it.score * NOTIFICATION_BONUS) else it }
            // Une légère prime aux applications déjà affichées évite qu'elles se croisent sans cesse.
            .sortedWith(
                compareByDescending<Suggestion> { if (it.app in previous) it.score * STICKINESS else it.score }
                    .thenBy { it.app },
            )
            .take(count - pinned.size)
        ranked.forEach { taken += it.app }
        val filler = defaults.filter { allowed(it) && it !in taken }.distinct()
            .take(count - pinned.size - ranked.size)
            .map { Suggestion(it, 0.0, Reason.DEFAULT) }
        return pinned + keepPositions(ranked + filler, previous.drop(pinned.size))
    }

    private fun keepPositions(chosen: List<Suggestion>, previous: List<String>): List<Suggestion> {
        val byApp = chosen.associateBy { it.app }
        val slots = arrayOfNulls<Suggestion>(chosen.size)
        previous.take(chosen.size).forEachIndexed { index, app -> slots[index] = byApp[app] }
        val placed = slots.filterNotNull().mapTo(HashSet()) { it.app }
        val rest = chosen.filter { it.app !in placed }.iterator()
        return slots.map { it ?: rest.next() }
    }

    private fun factors(then: Situation, now: Situation): Map<Reason, Double> = buildMap {
        put(Reason.TIME, timeFactor(then, now))
        if (then.placeId != null && now.placeId != null) {
            put(Reason.PLACE, if (then.placeId == now.placeId) PLACE_MATCH else PLACE_MISS)
        }
        if (now.headset) put(Reason.HEADSET, if (then.headset) FLAG_MATCH else 1.0)
        if (now.charging) put(Reason.CHARGING, if (then.charging) CHARGING_MATCH else 1.0)
        put(Reason.POSTURE, if (then.posture == now.posture) POSTURE_MATCH else 1.0)
        if (now.previousApp != null && then.previousApp == now.previousApp) put(Reason.SEQUENCE, SEQUENCE_MATCH)
    }

    private fun timeFactor(then: Situation, now: Situation): Double {
        val raw = abs(then.minuteOfDay - now.minuteOfDay)
        val distance = min(raw, MINUTES_PER_DAY - raw)
        val closeness = exp(-(distance * distance) / (2.0 * TIME_SIGMA * TIME_SIGMA))
        val dayKind = if (then.isWeekend == now.isWeekend) 1.0 else OTHER_DAY_KIND
        return (TIME_FLOOR + TIME_PEAK * closeness) * dayKind
    }

    private companion object {
        const val TIME_SIGMA = 75.0
        const val TIME_FLOOR = 0.25
        const val TIME_PEAK = 2.0
        const val OTHER_DAY_KIND = 0.5
        const val PLACE_MATCH = 2.0
        const val PLACE_MISS = 0.35
        const val FLAG_MATCH = 2.0
        const val CHARGING_MATCH = 1.3
        const val POSTURE_MATCH = 1.3
        const val SEQUENCE_MATCH = 1.8
        const val NOTIFICATION_BONUS = 1.25
        const val STICKINESS = 1.15
    }
}
