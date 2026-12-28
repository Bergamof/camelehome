package fr.camelehome.ui.appmenu

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.camelehome.R
import fr.camelehome.notifications.AppNotification
import fr.camelehome.notifications.NotificationAction
import fr.camelehome.notifications.NotificationSource

/** Une notification dans le menu : appui pour l'ouvrir, glissement ou bouton pour la supprimer. */
@Composable
fun NotificationEntry(notification: AppNotification, source: NotificationSource, onOpened: () -> Unit) {
    SwipeToDismissBox(
        state = rememberSwipeToDismissBoxState(),
        backgroundContent = {},
        gesturesEnabled = notification.clearable,
        onDismiss = { source.dismiss(notification.id) },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(R.string.open_notification)) {
                        if (source.open(notification.id)) onOpened()
                    }
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp),
            ) {
                Text(notification.title, style = MaterialTheme.typography.titleSmall)
                Text(notification.text, style = MaterialTheme.typography.bodyMedium, maxLines = 4)
                Text(
                    DateUtils.getRelativeTimeSpanString(notification.time).toString(),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            NotificationButtons(notification, source)
        }
    }
}

@Composable
private fun NotificationButtons(notification: AppNotification, source: NotificationSource) {
    var replying by rememberSaveable(notification.id) { mutableStateOf<Int?>(null) }
    var sent by rememberSaveable(notification.id) { mutableStateOf(false) }
    FlowRow(Modifier.padding(horizontal = 8.dp)) {
        notification.actions.forEach { action ->
            TextButton(onClick = {
                sent = false
                if (action.isReply) replying = action.index else source.act(notification.id, action.index)
            }) { Text(action.label) }
        }
        if (notification.clearable) {
            TextButton(onClick = { source.dismiss(notification.id) }) { Text(stringResource(R.string.dismiss)) }
        }
    }
    val reply = notification.actions.firstOrNull { it.index == replying && it.isReply }
    if (reply != null) {
        ReplyField(notification, reply, source) {
            replying = null
            sent = true
        }
    }
    if (sent) {
        Text(
            stringResource(R.string.reply_sent),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics {
                liveRegion = LiveRegionMode.Polite
            },
        )
    }
}

@Composable
private fun ReplyField(
    notification: AppNotification,
    action: NotificationAction,
    source: NotificationSource,
    onSent: () -> Unit,
) {
    var text by rememberSaveable(notification.id) { mutableStateOf("") }
    var failed by rememberSaveable(notification.id) { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(action.label) },
            isError = failed,
            supportingText = if (failed) {
                {
                    Text(
                        stringResource(R.string.reply_failed),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(
                enabled = text.isNotBlank(),
                onClick = {
                    // En cas d'échec, le texte saisi est conservé.
                    failed = !source.act(notification.id, action.index, text)
                    if (!failed) {
                        text = ""
                        onSent()
                    }
                },
            ) { Text(stringResource(R.string.send)) }
        }
    }
}
