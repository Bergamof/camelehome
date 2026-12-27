package fr.camelehome.ui

import android.os.Looper
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.window.layout.FoldingFeature
import androidx.window.testing.layout.FoldingFeature
import androidx.window.testing.layout.TestWindowLayoutInfo
import fr.camelehome.context.Position
import fr.camelehome.context.UsageEvent
import fr.camelehome.context.postureOf
import fr.camelehome.domain.Posture
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

private const val MINUTE = 60_000L
private const val TIMEOUT = 5_000L

@RunWith(RobolectricTestRunner::class)
class HomeTest {
    @get:Rule
    val compose = createComposeRule()

    private val environment = TestEnvironment()
    private lateinit var model: LauncherViewModel

    private fun open() {
        model = environment.model()
        compose.setContent { LauncherScreen(model, environment.host) }
    }

    private fun exists(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    /** Les reprises de coroutines sur le fil principal ne sont pas traitées par `waitUntil` seul. */
    private fun await(condition: () -> Boolean) = compose.waitUntil(TIMEOUT) {
        shadowOf(Looper.getMainLooper()).idle()
        condition()
    }

    private fun waitFor(text: String) = await { exists(text) }

    private fun launches() = runBlocking { environment.database.launches().since(0) }

    @Test
    fun `sans historique l'accueil propose quand même des applications`() {
        open()
        waitFor("Gmail")
        waitFor("Toutes les apps")
    }

    @Test
    fun `un lancement est enregistré avec sa situation`() {
        environment.device.headset = true
        open()
        waitFor("Facebook")
        compose.onNodeWithText("Facebook").performClick()
        await { launches().isNotEmpty() }
        assertEquals(true, launches().single().headset)
    }

    @Test
    fun `les ouvertures hors launcher sont importées une seule fois`() {
        val facebook = FACEBOOK.key.packageName
        environment.device.usage = listOf(
            UsageEvent(facebook, NOW - 3 * MINUTE),
            UsageEvent(facebook, NOW - 2 * MINUTE),
            UsageEvent("inconnu", NOW - MINUTE),
        )
        open()
        await { launches().size == 1 }
        compose.runOnIdle { model.home.resume() }
        compose.waitForIdle()
        assertEquals(1, launches().size)
    }

    @Test
    fun `la position crée un lieu et l'application peut y être écartée`() {
        environment.device.position = Position(48.85, 2.35)
        open()
        await { model.home.state.value.placeId != null }
        waitFor("Facebook")
        compose.onNodeWithText("Facebook").performTouchInput { longClick() }
        waitFor("Ne plus proposer ici")
        compose.onNodeWithText("Ne plus proposer ici").performClick()
        await { !exists("Facebook") }
    }

    @Test
    fun `le pli donne la position de l'appareil`() {
        val activity = Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup().get()
        fun posture(state: FoldingFeature.State, orientation: FoldingFeature.Orientation) = postureOf(
            TestWindowLayoutInfo(listOf(FoldingFeature(activity, state = state, orientation = orientation))),
        )
        val horizontal = FoldingFeature.Orientation.HORIZONTAL
        assertEquals(Posture.TABLETOP, posture(FoldingFeature.State.HALF_OPENED, horizontal))
        assertEquals(Posture.BOOK, posture(FoldingFeature.State.HALF_OPENED, FoldingFeature.Orientation.VERTICAL))
        assertEquals(Posture.UNFOLDED, posture(FoldingFeature.State.FLAT, horizontal))
        assertEquals(Posture.FOLDED, postureOf(TestWindowLayoutInfo(emptyList())))
    }
}
