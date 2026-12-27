package fr.camelehome.domain

/** Cartes intégrées. Chacune n'apparaît que lorsqu'elle a quelque chose d'utile à dire. */
sealed interface Card {
    data class Media(val title: String, val artist: String, val playing: Boolean, val packageName: String) : Card
    data class Event(val id: Long, val title: String, val begin: Long, val end: Long) : Card
    data class Alarm(val time: Long) : Card
    data class Battery(val percent: Int) : Card
}

private const val HOUR = 3_600_000L
private const val SOON = 12 * HOUR
private const val LOW_BATTERY = 20

/** Ordre d'intérêt : ce qui joue, le prochain rendez-vous, l'alarme, puis la batterie faible. */
fun relevantCards(
    now: Long,
    media: Card.Media?,
    events: List<Card.Event>,
    nextAlarm: Long?,
    batteryPercent: Int?,
    charging: Boolean,
): List<Card> = listOfNotNull(
    media,
    events.filter { it.end > now && it.begin - now < SOON }.minByOrNull { it.begin },
    nextAlarm?.takeIf { it > now && it - now < SOON }?.let(Card::Alarm),
    batteryPercent?.takeIf { it <= LOW_BATTERY && !charging }?.let(Card::Battery),
)
