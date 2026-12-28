package fr.camelehome.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

private const val HOME = 1L
private const val WORK = 2L

class SuggestionEngineTest {
    private val engine = SuggestionEngine()
    private val available = setOf("radio", "mail", "jeu", "tel", "sms")

    private val history = (1..5).flatMap { day ->
        listOf(
            Launch("radio", situation(daysAgo = day, hour = 8, place = HOME)),
            Launch("mail", situation(daysAgo = day, hour = 10, place = WORK)),
            Launch("jeu", situation(daysAgo = day, hour = 21, place = HOME)),
        )
    }

    private fun top(now: Situation, count: Int = 1, preferences: Preferences = Preferences()) =
        engine.suggest(history, now, available, count, preferences).map { it.app }

    @Test
    fun `une application épinglée reste écartée des lieux refusés`() {
        val now = history.first().situation.copy(placeId = 7)
        val preferences = Preferences(pinned = listOf("tel"), blockedPlaces = mapOf("tel" to setOf(7L)))
        assertFalse("tel" in top(now, 5, preferences))
    }

    @Test
    fun `la suggestion suit l'heure et le lieu`() {
        assertEquals(listOf("radio"), top(situation(hour = 8, place = HOME)))
        assertEquals(listOf("mail"), top(situation(hour = 10, place = WORK)))
        assertEquals(listOf("jeu"), top(situation(hour = 21, place = HOME)))
    }

    @Test
    fun `la proximité horaire traverse minuit`() {
        val night = listOf(
            Launch("jeu", situation(daysAgo = 1, hour = 23, minute = 50)),
            Launch("mail", situation(daysAgo = 1, hour = 12)),
        )
        val result = engine.suggest(night, situation(hour = 0, minute = 10), available, 1)
        assertEquals("jeu", result.single().app)
        assertEquals(Reason.TIME, result.single().reason)
    }

    @Test
    fun `sans historique les applications par défaut complètent`() {
        val result = engine.suggest(emptyList(), situation(), available, 3, defaults = listOf("tel", "sms", "absente"))
        assertEquals(listOf("tel", "sms"), result.map { it.app })
    }

    @Test
    fun `les préférences épinglent, masquent et bloquent par lieu`() {
        val morning = situation(hour = 8, place = HOME)
        assertEquals(listOf("tel", "radio"), top(morning, 2, Preferences(pinned = listOf("tel"))))
        assertEquals(listOf("jeu"), top(morning, 1, Preferences(neverSuggest = setOf("radio"))))
        assertEquals(listOf("jeu"), top(morning, 1, Preferences(blockedPlaces = mapOf("radio" to setOf(HOME)))))
    }

    @Test
    fun `une application déjà affichée garde sa place`() {
        val morning = situation(hour = 8, place = HOME)
        val first = top(morning, 3)
        val previous = first.reversed()
        val again = engine.suggest(history, morning, available, 3, previous = previous).map { it.app }
        assertEquals(previous, again)
    }

    @Test
    fun `les lancements anciens pèsent moins`() {
        val old = List(3) { Launch("mail", situation(daysAgo = 80)) } + Launch("sms", situation(daysAgo = 1))
        assertEquals("sms", engine.suggest(old, situation(), available, 1).single().app)
    }
}
