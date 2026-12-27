package fr.camelehome.data

import fr.camelehome.domain.GroupKind
import fr.camelehome.ui.BIRDS
import fr.camelehome.ui.FACEBOOK
import fr.camelehome.ui.MAIL
import fr.camelehome.ui.TestEnvironment
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GroupRepositoryTest {
    private val groups = GroupRepository(TestEnvironment().database)
    private val nameOf: (GroupKind) -> String = { it.name }

    private suspend fun content(): Map<String, Set<String>> {
        val names = groups.groups.first().associate { it.id to it.name }
        return groups.members.first().groupBy({ names.getValue(it.groupId) }, { it.app })
            .mapValues { it.value.toSet() }
    }

    @Test
    fun `un groupe de même nom est réutilisé et un nom vide refusé`() = runTest {
        assertFalse(groups.createGroup("  ", listOf("a")))
        groups.createGroup("Travail", listOf("a"))
        groups.createGroup("travail", listOf("b"))
        assertEquals(mapOf("Travail" to setOf("a", "b")), content())
    }

    @Test
    fun `le groupement automatique respecte le dernier choix fait à la main`() = runTest {
        groups.createGroup("Famille", listOf(FACEBOOK.key.encode()))
        groups.autoGroup(listOf(FACEBOOK, BIRDS, MAIL), nameOf)
        assertEquals(setOf(FACEBOOK.key.encode()), content()["Famille"])
        assertEquals(setOf(BIRDS.key.encode()), content()["GAMES"])
        assertEquals(setOf(MAIL.key.encode()), content()["COMMUNICATION"])
    }

    @Test
    fun `un groupe vidé disparaît`() = runTest {
        groups.createGroup("Travail", listOf("a"))
        groups.createGroup("Loisirs", listOf("a"))
        assertEquals(mapOf("Loisirs" to setOf("a")), content())
        groups.remove(listOf("a"))
        assertEquals(emptyMap<String, Set<String>>(), content())
    }
}
