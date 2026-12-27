package fr.camelehome.ui.common

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.camelehome.R
import fr.camelehome.domain.AppInfo
import fr.camelehome.notifications.BadgeKey
import fr.camelehome.ui.LauncherViewModel

/** Icône et nom d'une application : appui pour ouvrir, appui long pour le menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTile(
    app: AppInfo,
    model: LauncherViewModel,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
) {
    val icon by produceState(initialValue = model.cachedIcon(app.key), app) {
        value = model.icon(app.key)
    }
    val highlight = if (selected == true) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val outline = if (selected == true) MaterialTheme.colorScheme.primary else Color.Transparent
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(highlight)
            .border(if (selected == true) 2.dp else 0.dp, outline, RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = stringResource(if (selected == null) R.string.app_menu else R.string.check),
            )
            .semantics { if (selected != null) this.selected = selected }
            .fillMaxWidth()
            .heightIn(min = 88.dp)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(52.dp)) {
            icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(52.dp)) }
            val count = LocalBadges.current.counts[BadgeKey(app.key.packageName, app.key.userSerial)] ?: 0
            NotificationBadge(count, Modifier.align(Alignment.TopEnd))
        }
        Text(
            app.label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
