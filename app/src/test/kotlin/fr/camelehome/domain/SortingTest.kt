package fr.camelehome.domain

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SortingTest {
    private val apps = listOf(app("z", "Zoom", installedAt = 1), app("e", "Écran", installedAt = 3), app("a", "agenda"))
    private val usage = mapOf(
        app("z").key.encode() to UsageSummary(lastUsed = 10, count = 1),
        app("e").key.encode() to UsageSummary(lastUsed = 5, count = 9),
    )

    private fun sorted(mode: SortMode) = sortApps(apps, mode, usage, Locale.FRANCE).map { it.label }

    @Test
    fun `l'ordre alphabétique ignore casse et accents`() =
        assertEquals(listOf("agenda", "Écran", "Zoom"), sorted(SortMode.ALPHABETICAL))

    @Test
    fun `les autres tris classent les applications jamais utilisées en dernier`() {
        assertEquals(listOf("Zoom", "Écran", "agenda"), sorted(SortMode.LAST_USED))
        assertEquals(listOf("Écran", "Zoom", "agenda"), sorted(SortMode.MOST_USED))
        assertEquals(listOf("Écran", "Zoom", "agenda"), sorted(SortMode.INSTALL_DATE))
    }

    @Test
    fun `la recherche ignore les accents`() {
        assertTrue(matchesQuery("Météo", "meteo"))
        assertTrue(matchesQuery("Météo", " "))
        assertFalse(matchesQuery("Météo", "mail"))
    }

    @Test
    fun `une clé d'application survit à l'encodage`() {
        val key = AppKey("a.b", "a.b.Main", 12)
        assertEquals(key, AppKey.decode(key.encode()))
        assertNull(AppKey.decode("n'importe quoi"))
    }
}
