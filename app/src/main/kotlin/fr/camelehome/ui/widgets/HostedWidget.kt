package fr.camelehome.ui.widgets

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import fr.camelehome.R
import fr.camelehome.domain.PlacedWidget

/** Un widget Android, avec son réglage de taille et de retrait. */
@Composable
fun HostedWidget(widget: PlacedWidget, wide: Boolean, model: WidgetModel, modifier: Modifier = Modifier) {
    val height = if (wide) widget.heightWide else widget.heightCompact
    Column(modifier, horizontalAlignment = Alignment.End) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(height.dp)) {
            val width = maxWidth.value.toInt()
            key(widget.id, width, height) {
                AndroidView(
                    factory = { context ->
                        model.gateway.createView(context, widget.id, width, height) ?: android.view.View(context)
                    },
                    modifier = Modifier.fillMaxWidth().height(height.dp),
                )
            }
        }
        var open by remember { mutableStateOf(false) }
        fun entry(action: () -> Unit) = {
            open = false
            action()
        }
        TextButton(onClick = { open = true }) {
            Text(stringResource(R.string.widget_settings))
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.widget_larger)) },
                    onClick = entry { model.resize(widget, wide, larger = true) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.widget_smaller)) },
                    onClick = entry { model.resize(widget, wide, larger = false) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.widget_remove)) },
                    onClick = entry { model.remove(widget.id) },
                )
            }
        }
    }
}
