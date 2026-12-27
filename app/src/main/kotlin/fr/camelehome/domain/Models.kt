package fr.camelehome.domain

/** Une activité lançable, dans un profil donné (personnel ou professionnel). */
data class AppKey(val packageName: String, val activityName: String, val userSerial: Long) {
    fun encode(): String = "$packageName/$activityName#$userSerial"

    companion object {
        private val ENCODED = Regex("([^/]+)/(.*)#(\\d+)")

        fun decode(value: String): AppKey? {
            val match = ENCODED.matchEntire(value) ?: return null
            val (packageName, activityName, serial) = match.destructured
            return serial.toLongOrNull()?.let { AppKey(packageName, activityName, it) }
        }
    }
}

/** Catégorie déclarée par l'application, traduite depuis ApplicationInfo. */
enum class DeclaredCategory { GAME, AUDIO, VIDEO, IMAGE, SOCIAL, NEWS, MAPS, PRODUCTIVITY, ACCESSIBILITY, UNDEFINED }

data class AppInfo(
    val key: AppKey,
    val label: String,
    val installedAt: Long,
    val category: DeclaredCategory = DeclaredCategory.UNDEFINED,
    val isSystem: Boolean = false,
)

enum class Posture { FOLDED, UNFOLDED, TABLETOP, BOOK }

/** Situation au moment d'un lancement ou d'un affichage de l'accueil. */
data class Situation(
    val time: Long,
    val minuteOfDay: Int,
    /** 1 = lundi … 7 = dimanche. */
    val dayOfWeek: Int,
    val placeId: Long? = null,
    val headset: Boolean = false,
    val charging: Boolean = false,
    val posture: Posture = Posture.FOLDED,
    val previousApp: String? = null,
) {
    val isWeekend: Boolean get() = dayOfWeek >= 6
}

/** Lancement enregistré : l'application et la situation d'alors. */
data class Launch(val app: String, val situation: Situation)
