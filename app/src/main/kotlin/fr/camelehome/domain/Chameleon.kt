package fr.camelehome.domain

/** Couleurs du fond « caméléon » (ARGB), selon le moment de la journée, le lieu et le thème du système. */
object Chameleon {
    private enum class Period { MORNING, DAY, EVENING, NIGHT }

    private fun period(minuteOfDay: Int) = when (minuteOfDay / MINUTES_PER_HOUR) {
        in MORNING until DAY -> Period.MORNING
        in DAY until EVENING -> Period.DAY
        in EVENING until NIGHT -> Period.EVENING
        else -> Period.NIGHT
    }

    // Teintes claires sous un texte sombre.
    private val LIGHT = mapOf(
        Period.MORNING to (0xFFFFE3C4 to 0xFFFFD1DC),
        Period.DAY to (0xFFCDEBFF to 0xFFD7F5E3),
        Period.EVENING to (0xFFFFD6C2 to 0xFFE4D4FF),
        Period.NIGHT to (0xFFDCE1FF to 0xFFD3E8F0),
    )

    // Teintes profondes sous un texte clair.
    private val DARK = mapOf(
        Period.MORNING to (0xFF4A2A1C to 0xFF4B1F3A),
        Period.DAY to (0xFF0E3A52 to 0xFF12432F),
        Period.EVENING to (0xFF4A2030 to 0xFF2C1F52),
        Period.NIGHT to (0xFF11163A to 0xFF0A2430),
    )

    fun colors(minuteOfDay: Int, place: PlaceKind?, dark: Boolean): List<Long> {
        val (first, second) = (if (dark) DARK else LIGHT).getValue(period(minuteOfDay))
        val accent = when (place) {
            PlaceKind.HOME -> if (dark) 0xFF17402F else 0xFFD9F2D0
            PlaceKind.WORK -> if (dark) 0xFF1F2F4D else 0xFFD5E3F7
            PlaceKind.OTHER -> if (dark) 0xFF3D2E12 else 0xFFFFEFC2
            null -> first
        }
        return listOf(first, second, accent)
    }

    private const val MINUTES_PER_HOUR = 60
    private const val MORNING = 5
    private const val DAY = 11
    private const val EVENING = 17
    private const val NIGHT = 22
}
