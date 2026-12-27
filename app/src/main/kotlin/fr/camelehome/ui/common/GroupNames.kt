package fr.camelehome.ui.common

import android.content.Context
import fr.camelehome.R
import fr.camelehome.domain.GroupKind

private val NAMES = mapOf(
    GroupKind.SOCIAL to R.string.group_social,
    GroupKind.COMMUNICATION to R.string.group_communication,
    GroupKind.GAMES to R.string.group_games,
    GroupKind.MUSIC to R.string.group_music,
    GroupKind.VIDEO to R.string.group_video,
    GroupKind.PHOTO to R.string.group_photo,
    GroupKind.TRAVEL to R.string.group_travel,
    GroupKind.PRODUCTIVITY to R.string.group_productivity,
    GroupKind.NEWS to R.string.group_news,
    GroupKind.FINANCE to R.string.group_finance,
    GroupKind.SHOPPING to R.string.group_shopping,
    GroupKind.HEALTH to R.string.group_health,
    GroupKind.TOOLS to R.string.group_tools,
    GroupKind.OTHER to R.string.group_other,
)

fun Context.groupName(kind: GroupKind): String = getString(NAMES.getValue(kind))
