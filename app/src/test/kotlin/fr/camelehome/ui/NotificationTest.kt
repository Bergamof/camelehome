package fr.camelehome.ui

import android.os.Looper
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import fr.camelehome.notifications.AppNotification
import fr.camelehome.notifications.NotificationAction
import fr.camelehome.notifications.badgeCounts
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

private const val TIMEOUT = 5_000L

private fun message(id: String, count: Int = 0, ongoing: Boolean = false) = AppNotification(
    id = id,
    packageName = MAIL.key.packageName,
    userSerial = 0,
    title = "Camille $id",
    text = "On se voit ce soir ?",
    time = NOW,
    count = count,
    ongoing = ongoing,
    actions = listOf(NotificationAction(0, "Répondre", isReply = true)),
)

@RunWith(RobolectricTestRunner::class)
class NotificationTest {
    @get:Rule
    val compose = createComposeRule()

    private val environment = TestEnvironment()

    @Before
    fun openMenu() {
        environment.notifications.notifications.value = listOf(message("1"))
        val model = environment.model()
        compose.setContent { LauncherScreen(model, environment.host) }
        waitFor("Gmail")
        compose.onNodeWithText("Gmail").performTouchInput { longClick() }
        waitFor("Camille 1")
    }

    private fun exists(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(text: String) = compose.waitUntil(TIMEOUT) {
        shadowOf(Looper.getMainLooper()).idle()
        exists(text)
    }

    private fun click(text: String) {
        waitFor(text)
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun reply(text: String) {
        click("Répondre")
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput(text)
        click("Envoyer")
    }

    @Test
    fun `l'icône porte une pastille`() {
        val badges = compose.onAllNodes(hasContentDescription("1 notification"), useUnmergedTree = true)
        assertEquals(true, badges.fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun `une réponse directe est envoyée`() {
        reply("Oui !")
        assertEquals(listOf<String?>("Oui !"), environment.notifications.replies)
        waitFor("Réponse envoyée")
    }

    @Test
    fun `un envoi en échec est signalé et le texte conservé`() {
        environment.notifications.replyFails = true
        reply("Oui !")
        waitFor("Envoi impossible. Ouvrez l'application pour répondre.")
        compose.onNode(hasSetTextAction()).assertTextContains("Oui !")
    }

    @Test
    fun `une notification peut être supprimée sans geste`() {
        click("Supprimer")
        compose.waitUntil(TIMEOUT) { !exists("Camille 1") }
    }

    @Test
    fun `les notifications permanentes ne comptent pas dans la pastille`() {
        val counts = badgeCounts(listOf(message("a", count = 3), message("b"), message("c", ongoing = true)))
        assertEquals(listOf(4), counts.values.toList())
    }
}
