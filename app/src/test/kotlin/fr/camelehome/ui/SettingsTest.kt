package fr.camelehome.ui

import android.os.Looper
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import fr.camelehome.data.BadgeMode
import fr.camelehome.data.LaunchEntity
import fr.camelehome.data.WidgetEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

private const val TIMEOUT = 5_000L

@RunWith(RobolectricTestRunner::class)
class SettingsTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var environment: TestEnvironment
    private lateinit var model: LauncherViewModel

    private fun open(onboarded: Boolean = true, screen: Screen = Screen.SETTINGS) {
        environment = TestEnvironment(onboarded)
        model = environment.model()
        model.show(screen)
        compose.setContent { LauncherScreen(model, environment.host) }
    }

    private fun exists(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun await(condition: () -> Boolean) = compose.waitUntil(TIMEOUT) {
        shadowOf(Looper.getMainLooper()).idle()
        condition()
    }

    private fun scrollTo(text: String) = compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))

    private fun click(text: String) {
        scrollTo(text)
        compose.onNodeWithText(text).performClick()
    }

    @Test
    fun `au premier lancement chaque autorisation est proposée et aucune n'est exigée`() {
        open(onboarded = false, screen = Screen.HOME)
        await { exists("Bienvenue dans Caméléhome") }
        compose.onAllNodesWithText("Autoriser").onFirst().performScrollTo().performClick()
        assertEquals(listOf(Access.HOME_ROLE), environment.host.requested)
        compose.onNodeWithText("Commencer").performScrollTo().performClick()
        await { exists("Toutes les apps") }
    }

    @Test
    fun `le style des pastilles est mémorisé`() {
        open()
        click("Point")
        await { model.library.value.settings.badges == BadgeMode.DOT }
    }

    @Test
    fun `effacer les habitudes demande une confirmation`() {
        open()
        fun count() = runBlocking { environment.database.launches().count() }
        runBlocking {
            environment.database.launches().insert(
                LaunchEntity(0, "a", NOW, 0, 1, null, false, false, "FOLDED", null),
            )
        }
        click("Effacer mes habitudes et mes lieux")
        assertEquals(1, count())
        compose.onNodeWithText("Confirmer l'effacement").performClick()
        await { count() == 0 }
    }

    @Test
    fun `tout widget ajouté peut être retiré depuis les réglages`() {
        open()
        runBlocking { environment.database.widgets().upsert(WidgetEntity(7, "a.b", 160, 160)) }
        await { model.widgets.placed.value.isNotEmpty() }
        click("Retirer")
        await { model.widgets.placed.value.isEmpty() }
        assertEquals(listOf(7), environment.widgets.removed)
    }

    @Test
    fun `un widget se choisit dans la liste`() {
        open()
        await { model.library.value.loaded }
        click("Ajouter")
        assertEquals("a/b", environment.host.addedWidgets.single().component)
    }
}
