package fr.camelehome.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import fr.camelehome.R
import fr.camelehome.ui.Access
import fr.camelehome.ui.HostActions
import fr.camelehome.ui.common.actionOn

private fun texts(access: Access) = when (access) {
    Access.HOME_ROLE -> R.string.access_home to R.string.access_home_why
    Access.LOCATION -> R.string.access_location to R.string.access_location_why
    Access.CALENDAR -> R.string.access_calendar to R.string.access_calendar_why
    Access.USAGE -> R.string.access_usage to R.string.access_usage_why
    Access.NOTIFICATIONS -> R.string.access_notifications to R.string.access_notifications_why
}

/** Chaque autorisation, avec ce qu'elle apporte et son état actuel. */
@Composable
fun AccessList(host: HostActions) {
    // L'état change dans les réglages Android : il est relu à chaque retour.
    var revision by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        revision++
        onPauseOrDispose {}
    }
    Column {
        Access.entries.forEach { access ->
            val (title, why) = texts(access)
            val granted = remember(revision, access) { host.isGranted(access) }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(why), style = MaterialTheme.typography.bodyMedium)
                }
                if (granted) {
                    Text(stringResource(R.string.granted), style = MaterialTheme.typography.labelLarge)
                } else {
                    Button(
                        onClick = { host.request(access) },
                        modifier = Modifier.actionOn(R.string.allow, stringResource(title)),
                    ) { Text(stringResource(R.string.allow)) }
                }
            }
        }
        Text(stringResource(R.string.restricted_hint), style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = host::openOwnDetails) { Text(stringResource(R.string.open_app_details)) }
    }
}
