package fr.camelehome.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AutoGrouperTest {
    @Test
    fun `Facebook et Angry Birds vont chacun dans leur groupe`() {
        assertEquals(GroupKind.SOCIAL, AutoGrouper.classify(app("com.facebook.katana", "Facebook")))
        assertEquals(GroupKind.GAMES, AutoGrouper.classify(app("com.rovio.baba", "Angry Birds")))
    }

    @Test
    fun `la table prime sur la catégorie déclarée, qui prime sur les mots-clés`() {
        assertEquals(
            GroupKind.COMMUNICATION,
            AutoGrouper.classify(app("com.whatsapp", category = DeclaredCategory.SOCIAL)),
        )
        assertEquals(GroupKind.VIDEO, AutoGrouper.classify(app("x.music", category = DeclaredCategory.VIDEO)))
        assertEquals(GroupKind.FINANCE, AutoGrouper.classify(app("fr.x.app", "Ma Banque")))
    }

    @Test
    fun `une application inconnue va dans Autres`() {
        assertEquals(GroupKind.OTHER, AutoGrouper.classify(app("fr.x.truc", "Truc")))
    }
}
