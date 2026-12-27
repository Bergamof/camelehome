package fr.camelehome.context

import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo
import fr.camelehome.domain.Posture

/** Sans pli visible (téléphone, tablette, écran externe d'un pliable), l'appareil compte comme fermé. */
fun postureOf(layout: WindowLayoutInfo): Posture {
    val fold = layout.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull() ?: return Posture.FOLDED
    return when {
        fold.state != FoldingFeature.State.HALF_OPENED -> Posture.UNFOLDED
        fold.orientation == FoldingFeature.Orientation.HORIZONTAL -> Posture.TABLETOP
        else -> Posture.BOOK
    }
}
