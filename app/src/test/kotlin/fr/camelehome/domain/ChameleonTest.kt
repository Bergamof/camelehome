package fr.camelehome.domain

import kotlin.math.pow
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChameleonTest {
    private fun luminance(color: Long): Double {
        fun channel(shift: Int): Double {
            val value = ((color shr shift) and 0xFF) / 255.0
            return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private fun contrast(a: Long, b: Long): Double {
        val (high, low) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (high + 0.05) / (low + 0.05)
    }

    @Test
    fun `le texte reste lisible sur tous les fonds`() {
        val places = PlaceKind.entries + null
        for (hour in 0..23) {
            for (place in places) {
                Chameleon.colors(hour * 60, place, dark = false).forEach {
                    assertTrue("clair $hour h $place", contrast(it, 0xFF16161A) >= 4.5)
                }
                Chameleon.colors(hour * 60, place, dark = true).forEach {
                    assertTrue("sombre $hour h $place", contrast(it, 0xFFF5F5F7) >= 4.5)
                }
            }
        }
    }

    @Test
    fun `le fond change avec l'heure et le lieu`() {
        val morning = Chameleon.colors(8 * 60, null, dark = false)
        assertNotEquals(morning, Chameleon.colors(20 * 60, null, dark = false))
        assertNotEquals(morning, Chameleon.colors(8 * 60, PlaceKind.WORK, dark = false))
    }
}
