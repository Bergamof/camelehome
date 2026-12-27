package fr.camelehome.domain

import fr.camelehome.domain.HomeLayout.Arrangement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlacesAndLayoutTest {
    private val paris = Place(1, 48.8566, 2.3522)

    @Test
    fun `une position proche appartient au lieu, une lointaine non`() {
        assertEquals(paris, PlaceClusterer.nearest(listOf(paris), 48.8600, 2.3600))
        assertNull(PlaceClusterer.nearest(listOf(paris), 48.95, 2.35))
    }

    @Test
    fun `les nuits désignent la maison et les journées de semaine le travail`() {
        var home = Place(1, 0.0, 0.0)
        var work = Place(2, 1.0, 1.0)
        repeat(4) {
            home = PlaceClusterer.absorb(home, 0.0, 0.0, situation(hour = 23))
            work = PlaceClusterer.absorb(work, 1.0, 1.0, situation(hour = 10))
        }
        assertEquals(
            mapOf(1L to PlaceKind.HOME, 2L to PlaceKind.WORK),
            PlaceClusterer.kinds(listOf(home, work)),
        )
    }

    @Test
    fun `la mise en page suit la fenêtre et le pli`() {
        fun arrangement(width: Int, height: Int, posture: Posture = Posture.FOLDED) =
            HomeLayout.of(width, height, posture).let { it.arrangement to it.suggestions }

        assertEquals(Arrangement.SINGLE to 8, arrangement(360, 800))
        assertEquals(Arrangement.SIDE_BY_SIDE to 12, arrangement(670, 720, Posture.UNFOLDED))
        assertEquals(Arrangement.SIDE_BY_SIDE to 15, arrangement(1280, 800))
        assertEquals(Arrangement.SINGLE to 15, arrangement(800, 1280))
        assertEquals(Arrangement.TABLETOP to 8, arrangement(670, 720, Posture.TABLETOP))
        assertEquals(Arrangement.SINGLE to 4, arrangement(560, 360))
    }
}
