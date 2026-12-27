package fr.camelehome.ui

import android.os.Looper
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import fr.camelehome.domain.Card
import fr.camelehome.domain.DeclaredCategory
import fr.camelehome.domain.Posture
import fr.camelehome.notifications.AppNotification
import fr.camelehome.ui.theme.CamelehomeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val TIMEOUT = 5_000L

/**
 * Captures pour relecture visuelle, aux formats visés. Elles ne sont écrites qu'avec
 * `-Proborazzi.test.record=true`, dans `app/build/outputs/roborazzi/`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val environment = TestEnvironment().apply {
        source.apps.value = listOf(
            "Gmail", "Facebook", "Angry Birds", "Plans", "Spotify", "Agenda", "Photos", "Messages", "Téléphone",
            "Appareil photo", "Banque", "Météo", "Notes", "YouTube", "Réglages", "Horloge",
        ).map { testApp("test.${it.lowercase().replace(' ', '.')}", it, DeclaredCategory.UNDEFINED) }
        cards.cards = listOf(
            Card.Event(1, "Point d'équipe", NOW + 3_600_000, NOW + 5_400_000),
            Card.Media("Les matins", "France Culture", playing = true, packageName = "x"),
        )
        notifications.notifications.value = listOf(
            AppNotification("1", "test.messages", 0, "Camille", "Salut", NOW, count = 3),
        )
    }

    private fun capture(name: String, screen: Screen = Screen.HOME, posture: Posture = Posture.FOLDED) {
        val model = environment.model()
        model.show(screen)
        model.home.setPosture(posture)
        compose.setContent { CamelehomeTheme { LauncherScreen(model, environment.host) } }
        compose.waitUntil(TIMEOUT) {
            shadowOf(Looper.getMainLooper()).idle()
            val expected = if (screen == Screen.SETTINGS) "Pastilles" else "Gmail"
            compose.onAllNodes(hasText(expected)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    @Config(qualifiers = "fr-rFR-w384dp-h854dp-xhdpi")
    fun telephone() = capture("telephone")

    @Test
    @Config(qualifiers = "fr-rFR-w384dp-h854dp-night-xhdpi")
    fun telephoneSombre() = capture("telephone-sombre")

    @Test
    @Config(qualifiers = "fr-rFR-w384dp-h854dp-xhdpi")
    fun liste() = capture("liste", Screen.DRAWER)

    @Test
    @Config(qualifiers = "fr-rFR-w384dp-h854dp-xhdpi")
    fun reglages() = capture("reglages", Screen.SETTINGS)

    @Test
    @Config(qualifiers = "fr-rFR-w720dp-h760dp-xhdpi")
    fun pliableOuvert() = capture("pliable-ouvert", posture = Posture.UNFOLDED)

    @Test
    @Config(qualifiers = "fr-rFR-w720dp-h760dp-night-xhdpi")
    fun pliablePose() = capture("pliable-pose", posture = Posture.TABLETOP)

    @Test
    @Config(qualifiers = "fr-rFR-w800dp-h1280dp-mdpi")
    fun tablettePortrait() = capture("tablette-portrait")

    @Test
    @Config(qualifiers = "fr-rFR-w1280dp-h800dp-mdpi")
    fun tablettePaysage() = capture("tablette-paysage")
}
