package fr.camelehome.ui.widgets

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card as MaterialCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.camelehome.R
import fr.camelehome.domain.Card
import fr.camelehome.widgets.CardSource
import fr.camelehome.widgets.MediaCommand
import java.util.Date

@Composable
fun CardView(card: Card, source: CardSource, onMedia: (MediaCommand) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    fun time(millis: Long) = DateFormat.getTimeFormat(context).format(Date(millis))
    MaterialCard(onClick = { source.open(card) }, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            when (card) {
                is Card.Media -> {
                    Title(card.title, card.artist)
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        MediaButton(R.string.media_previous) { onMedia(MediaCommand.PREVIOUS) }
                        MediaButton(if (card.playing) R.string.media_pause else R.string.media_play) {
                            onMedia(MediaCommand.TOGGLE)
                        }
                        MediaButton(R.string.media_next) { onMedia(MediaCommand.NEXT) }
                    }
                }
                is Card.Event -> Title(card.title, "${time(card.begin)} – ${time(card.end)}")
                is Card.Alarm -> Title(stringResource(R.string.next_alarm), time(card.time))
                is Card.Battery -> Title(
                    stringResource(R.string.low_battery),
                    stringResource(R.string.battery_left, card.percent),
                )
            }
        }
    }
}

@Composable
private fun Title(title: String, subtitle: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (subtitle.isNotEmpty()) {
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MediaButton(label: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(stringResource(label)) }
}
