package fr.camelehome.ui

import android.os.Looper
import fr.camelehome.context.Position
import fr.camelehome.context.UsageEvent
import fr.camelehome.data.GroupRepository
import fr.camelehome.data.LaunchEntity
import fr.camelehome.data.PlaceEntity
import fr.camelehome.data.WidgetEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class HomeModelTest {
    private val environment = TestEnvironment()
    private val database = environment.database

    private fun await(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "délai dépassé" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    private fun launches() = runBlocking { database.launches().since(0) }

    private fun synced() = runBlocking { environment.settings.settings.first().lastUsageSync } != 0L

    private fun launch(app: String, time: Long) = runBlocking {
        database.launches().insert(LaunchEntity(0, app, time, 0, 1, null, false, false, "FOLDED", null))
    }

    @Test
    fun `deux reprises rapprochées n'importent chaque ouverture qu'une fois`() {
        val mail = environment.source.apps.value.last()
        environment.device.usage = listOf(UsageEvent(mail.key.packageName, NOW - 1_000))
        val model = environment.model()
        model.home.resume()
        model.home.resume()
        await { synced() }
        await { launches().isNotEmpty() }
        assertEquals(1, launches().size)
    }

    @Test
    fun `une ouverture déjà notée par le launcher n'est pas importée`() {
        val mail = environment.source.apps.value.last()
        launch(mail.key.encode(), NOW - 2_000)
        environment.device.usage = listOf(UsageEvent(mail.key.packageName, NOW - 1_000))
        environment.model().home.resume()
        await { synced() }
        assertEquals(1, launches().size)
    }

    @Test
    fun `l'historique ancien est importé sans le contexte du moment`() {
        val (first, second) = environment.source.apps.value
        val old = NOW - 3 * 86_400_000L
        environment.device.usage = listOf(
            UsageEvent(first.key.packageName, old),
            UsageEvent(second.key.packageName, old + 3_600_000),
        )
        environment.model().home.resume()
        await { launches().size == 2 }
        assertNull(launches().last().previousApp)
        assertNull(launches().last().placeId)
    }

    @Test
    fun `effacer les habitudes ne laisse rien à réimporter`() {
        environment.device.usage = emptyList()
        val model = environment.model()
        model.preferences.clearHistory()
        await { synced() }
    }

    @Test
    fun `les lieux anonymes anciens sont oubliés, pas les lieux nommés`() = runBlocking {
        val places = database.places()
        places.upsert(PlaceEntity(0, 0.0, 0.0, 1, 0, 0, null, lastSeen = 1))
        places.upsert(PlaceEntity(0, 1.0, 1.0, 1, 0, 0, "Chez Mamie", lastSeen = 1))
        places.prune(2)
        assertEquals(listOf("Chez Mamie"), places.all().map { it.name })
    }

    @Test
    fun `renommer un groupe vers un nom existant les fusionne et le choix est retenu`() = runBlocking {
        val groups = GroupRepository(database)
        groups.createGroup("Loisirs", listOf("a"))
        groups.createGroup("Jeux", listOf("b"))
        val leisure = database.groups().groups().first { it.name == "Loisirs" }
        groups.rename(leisure.id, "jeux")
        assertEquals(listOf("Jeux"), database.groups().groups().map { it.name })
        assertEquals("Jeux", database.preferences().find("a")?.preferredGroup)
        groups.delete(database.groups().groups().single().id)
        assertNull(database.preferences().find("a")?.preferredGroup)
    }

    @Test
    fun `un widget n'est oublié que si son application a disparu`() = runBlocking {
        val widgets = database.widgets()
        widgets.upsert(WidgetEntity(1, environment.source.apps.value.last().key.packageName, 160, 160))
        widgets.upsert(WidgetEntity(2, "desinstallee", 160, 160))
        environment.widgets.unknown += listOf(1, 2)
        environment.model()
        await { runBlocking { widgets.observe().first().size } == 1 }
        assertEquals(1, widgets.observe().first().single().widgetId)
    }

    @Test
    fun `une position tardive ne déplace pas les icônes`() {
        val last = environment.source.apps.value.last().key.encode()
        val model = environment.model()
        model.home.resume()
        await { model.home.state.value.suggestions.isNotEmpty() }
        val shown = model.home.state.value.suggestions.map { it.app }
        environment.device.position = Position(48.0, 2.0)
        // Pendant que la position se fait attendre, une autre application devient la plus utilisée.
        environment.device.onPosition = {
            environment.now += 5_000
            repeat(5) { launch(last, NOW - 1_000L * it) }
        }
        model.home.resume()
        await { model.home.state.value.placeId != null && launches().size == 5 }
        Thread.sleep(200)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(shown, model.home.state.value.suggestions.map { it.app })
    }

    @Test
    fun `sans accès à la position, l'ancien lieu est oublié`() {
        environment.device.position = Position(48.0, 2.0)
        val model = environment.model()
        model.home.resume()
        await { model.home.state.value.placeId != null }
        environment.device.position = null
        // La première reprise peut finir encore : on redemande jusqu'à ce qu'elle soit prise en compte.
        await {
            model.home.resume()
            model.home.state.value.placeId == null
        }
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
