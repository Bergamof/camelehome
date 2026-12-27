package fr.camelehome.domain

import org.junit.Assert.assertEquals
import org.junit.Test

private const val HOUR = 3_600_000L

class CardsAndWidgetsTest {
    @Test
    fun `seules les cartes utiles sont montrées`() {
        val far = Card.Event(1, "Demain", NOW + 20 * HOUR, NOW + 21 * HOUR)
        val soon = Card.Event(2, "Bientôt", NOW + HOUR, NOW + 2 * HOUR)
        val cards = relevantCards(NOW, null, listOf(far, soon), NOW - HOUR, batteryPercent = 80, charging = false)
        assertEquals(listOf<Card>(soon), cards)
    }

    @Test
    fun `la batterie faible n'est signalée que hors charge`() {
        fun cards(charging: Boolean) = relevantCards(NOW, null, emptyList(), null, 12, charging)
        assertEquals(listOf<Card>(Card.Battery(12)), cards(charging = false))
        assertEquals(emptyList<Card>(), cards(charging = true))
    }

    @Test
    fun `le widget de l'application probable passe devant`() {
        val widgets = listOf(PlacedWidget(1, "a", 100, 100), PlacedWidget(2, "b", 100, 100))
        val ranked = rankWidgets(widgets, mapOf(AppKey("b", "Main", 0).encode() to 3.0))
        assertEquals(listOf(2, 1), ranked.map { it.id })
    }

    @Test
    fun `un emplacement reste toujours à un widget`() {
        assertEquals(2 to 1, shareSlots(slots = 3, cards = 4, widgets = 2))
        assertEquals(1 to 2, shareSlots(slots = 3, cards = 1, widgets = 5))
        assertEquals(0 to 1, shareSlots(slots = 1, cards = 2, widgets = 1))
        assertEquals(3 to 0, shareSlots(slots = 3, cards = 4, widgets = 0))
    }
}
