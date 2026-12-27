package fr.camelehome.ui

import android.os.Looper
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import fr.camelehome.domain.Card
import fr.camelehome.widgets.MediaCommand
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

private const val TIMEOUT = 5_000L

@RunWith(RobolectricTestRunner::class)
class CardsTest {
    @get:Rule
    val compose = createComposeRule()

    private val environment = TestEnvironment()
    private lateinit var model: LauncherViewModel

    private fun open() {
        model = environment.model()
        compose.setContent { LauncherScreen(model, environment.host) }
    }

    private fun exists(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun await(condition: () -> Boolean) = compose.waitUntil(TIMEOUT) {
        shadowOf(Looper.getMainLooper()).idle()
        condition()
    }

    @Test
    fun `la carte de lecture commande le lecteur`() {
        environment.cards.cards = listOf(Card.Media("Podcast", "Radio", playing = true, packageName = "x"))
        open()
        await { exists("Podcast") }
        compose.onNodeWithText("Pause").performClick()
        assertEquals(listOf(MediaCommand.TOGGLE), environment.cards.commands)
    }

    @Test
    fun `un widget ajouté s'affiche et se retire`() {
        open()
        await { exists("Gmail") }
        compose.runOnIdle { model.widgets.added(7, MAIL.key.packageName, 120) }
        await { exists("Régler le widget") }
        compose.onNodeWithText("Régler le widget").performScrollTo().performClick()
        compose.onNodeWithText("Retirer").performClick()
        await { !exists("Régler le widget") }
        assertEquals(listOf(7), environment.widgets.removed)
    }
}
