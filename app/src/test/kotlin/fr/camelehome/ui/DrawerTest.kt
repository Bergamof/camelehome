package fr.camelehome.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import fr.camelehome.domain.SortMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DrawerTest {
    @get:Rule
    val compose = createComposeRule()

    private val environment = TestEnvironment()
    private lateinit var model: LauncherViewModel

    private fun open() {
        model = environment.model()
        model.show(Screen.DRAWER)
        compose.setContent { LauncherScreen(model, environment.host) }
        waitFor("Facebook")
    }

    private fun exists(text: String) = compose.onAllNodes(androidx.compose.ui.test.hasText(text))
        .fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(text: String) = compose.waitUntil(TIMEOUT) { exists(text) }

    private fun click(text: String) {
        waitFor(text)
        compose.onNodeWithText(text).performClick()
    }

    private fun select(first: String, vararg others: String) {
        compose.onNodeWithText(first).performTouchInput { longClick() }
        click("Sélectionner")
        others.forEach(::click)
    }

    @Test
    fun `par défaut rien n'est groupé`() {
        open()
        assertEquals(false, exists("Non groupées"))
    }

    @Test
    fun `le groupement automatique range chaque application dans son groupe`() {
        open()
        select("Facebook", "Angry Birds")
        click("Grouper")
        click("Groupement automatique")
        waitFor("Jeux")
        compose.onNodeWithText("Réseaux sociaux").assertIsDisplayed()
        compose.onNodeWithText("Non groupées").assertIsDisplayed()
    }

    @Test
    fun `un nouveau groupe exige un nom`() {
        open()
        select("Gmail")
        click("Grouper")
        click("Nouveau groupe")
        compose.onNodeWithText("Valider").assertIsNotEnabled()
        compose.onNodeWithText("Nom du groupe").performTextInput("Travail")
        click("Valider")
        waitFor("Travail")
    }

    @Test
    fun `la recherche filtre et un appui ouvre l'application`() {
        open()
        compose.onNodeWithText("Rechercher").performTextInput("ang")
        compose.waitUntil(TIMEOUT) { !exists("Facebook") }
        click("Angry Birds")
        assertEquals(listOf(BIRDS.key), environment.source.launched)
        assertEquals(Screen.HOME, model.viewState.value.screen)
    }

    @Test
    fun `le tri choisi est mémorisé`() {
        open()
        click("Tri : alphabétique")
        click("dernière utilisation")
        waitFor("Tri : dernière utilisation")
        assertEquals(SortMode.LAST_USED, model.library.value.settings.sort)
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
