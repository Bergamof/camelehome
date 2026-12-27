package fr.camelehome.ui.common

import androidx.compose.material3.Badge
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import fr.camelehome.R
import fr.camelehome.data.BadgeMode
import fr.camelehome.notifications.BadgeKey

data class Badges(val counts: Map<BadgeKey, Int> = emptyMap(), val mode: BadgeMode = BadgeMode.COUNT)

val LocalBadges = compositionLocalOf { Badges() }

private const val MAX_SHOWN = 99

/** Pastille avec le nombre, simple point, ou rien, selon le réglage. */
@Composable
fun NotificationBadge(count: Int, modifier: Modifier = Modifier) {
    val mode = LocalBadges.current.mode
    if (count <= 0 || mode == BadgeMode.NONE) return
    val description = pluralStringResource(R.plurals.notification_count, count, count)
    val described = modifier.semantics { contentDescription = description }
    if (mode == BadgeMode.DOT) {
        Badge(described)
    } else {
        Badge(described) { Text(if (count > MAX_SHOWN) "$MAX_SHOWN+" else "$count") }
    }
}
