package fr.camelehome.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import fr.camelehome.R

/** Pour un bouton dont le libellé se répète à l'écran : annonce aussi sa cible. */
@Composable
fun Modifier.actionOn(action: Int, target: String): Modifier {
    val description = stringResource(R.string.action_on, stringResource(action), target)
    return semantics { contentDescription = description }
}
