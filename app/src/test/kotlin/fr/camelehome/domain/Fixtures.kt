package fr.camelehome.domain

const val DAY = 86_400_000L
const val NOW = 1_000 * DAY

fun app(
    packageName: String,
    label: String = packageName,
    category: DeclaredCategory = DeclaredCategory.UNDEFINED,
    installedAt: Long = 0,
) = AppInfo(AppKey(packageName, "Main", 0), label, installedAt, category)

fun situation(
    daysAgo: Int = 0,
    hour: Int = 8,
    minute: Int = 0,
    day: Int = 2,
    place: Long? = null,
    headset: Boolean = false,
    previous: String? = null,
) = Situation(NOW - daysAgo * DAY, hour * 60 + minute, day, place, headset, previousApp = previous)
