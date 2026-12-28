package fr.camelehome.context

/** Ouverture d'une application vue par Android, y compris hors du launcher. */
data class UsageEvent(val packageName: String, val time: Long)

data class Position(val latitude: Double, val longitude: Double)

/** Ce que l'appareil sait de la situation. Chaque lecture tolère l'absence de permission. */
interface DeviceContext {
    fun headset(): Boolean

    fun charging(): Boolean

    /** Vrai si la position est autorisée et la localisation active. */
    fun canLocate(): Boolean

    /** Position approximative, ou null si elle n'est pas accessible. */
    suspend fun position(): Position?

    /** Ouvertures depuis [since], ou null sans accès aux statistiques d'utilisation. */
    fun usageSince(since: Long): List<UsageEvent>?
}
