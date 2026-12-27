package fr.camelehome.ui.theme

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import fr.camelehome.domain.Chameleon
import fr.camelehome.domain.PlaceKind
import java.time.LocalTime
import kotlinx.coroutines.launch

private const val COLOR_MS = 1_500
private const val DRIFT_MS = 4_000

/**
 * Dégradé qui change avec l'heure et le lieu. Il glisse quelques secondes à chaque retour sur l'accueil puis
 * s'arrête, pour ne pas consommer de batterie ; il reste immobile si les animations sont désactivées.
 */
@Composable
fun ChameleonBackground(place: PlaceKind?, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val dark = isSystemInDarkTheme()
    val now = LocalTime.now()
    val colors = Chameleon.colors(now.hour * 60 + now.minute, place, dark).mapIndexed { index, value ->
        val color by animateColorAsState(Color(value), tween(COLOR_MS), label = "fond$index")
        color
    }
    val context = LocalContext.current
    // La portée de composition fournit l'horloge d'images nécessaire à l'animation.
    val scope = rememberCoroutineScope()
    val drift = remember { Animatable(0f) }
    LifecycleResumeEffect(Unit) {
        val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        val job = scope.launch {
            if (scale > 0f) drift.animateTo(if (drift.value < 0.5f) 1f else 0f, tween(DRIFT_MS))
        }
        onPauseOrDispose { job.cancel() }
    }
    Box(
        modifier.fillMaxSize().drawBehind {
            val shift = size.width * drift.value
            drawRect(Brush.linearGradient(colors, Offset(shift, 0f), Offset(size.width - shift, size.height)))
        },
    ) {
        val ink = if (dark) Color(0xFFF5F5F7) else Color(0xFF16161A)
        CompositionLocalProvider(LocalContentColor provides ink) { content() }
    }
}
