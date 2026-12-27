package fr.camelehome.data

import androidx.room.withTransaction
import fr.camelehome.domain.AppInfo
import fr.camelehome.domain.AutoGrouper
import fr.camelehome.domain.GroupKind

/** Opérations de groupement. Un groupe vide disparaît toujours. */
class GroupRepository(private val db: AppDatabase) {
    val groups = db.groups().observeGroups()
    val members = db.groups().observeMembers()

    /** Crée le groupe, ou réutilise celui qui porte déjà ce nom. Un nom vide est refusé. */
    suspend fun createGroup(name: String, apps: List<String>): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || apps.isEmpty()) return false
        db.withTransaction { assign(findOrCreate(trimmed), apps, remember = true) }
        return true
    }

    suspend fun addToGroup(groupId: Long, apps: List<String>) =
        db.withTransaction { assign(groupId, apps, remember = true) }

    /** Chaque application rejoint le groupe de son type, créé au besoin. */
    suspend fun autoGroup(apps: List<AppInfo>, nameOf: (GroupKind) -> String) = db.withTransaction {
        apps.groupBy { info ->
            db.preferences().find(info.key.encode())?.preferredGroup ?: nameOf(AutoGrouper.classify(info))
        }.forEach { (name, members) ->
            assign(findOrCreate(name), members.map { it.key.encode() }, remember = false)
        }
    }

    suspend fun remove(apps: List<String>) = db.withTransaction {
        db.groups().removeMembers(apps)
        apps.forEach { remember(it, null) }
        db.groups().deleteEmpty()
    }

    suspend fun rename(groupId: Long, name: String) {
        if (name.isNotBlank()) db.groups().rename(groupId, name.trim())
    }

    suspend fun delete(groupId: Long) = db.withTransaction {
        db.groups().removeMembersOf(groupId)
        db.groups().delete(groupId)
    }

    private suspend fun findOrCreate(name: String): Long =
        db.groups().groups().firstOrNull { it.name.equals(name, ignoreCase = true) }?.id
            ?: db.groups().insert(GroupEntity(name = name))

    private suspend fun assign(groupId: Long, apps: List<String>, remember: Boolean) {
        db.groups().upsert(apps.map { MemberEntity(it, groupId) })
        if (remember) {
            val name = db.groups().groups().first { it.id == groupId }.name
            apps.forEach { remember(it, name) }
        }
        db.groups().deleteEmpty()
    }

    private suspend fun remember(app: String, group: String?) {
        val current = db.preferences().find(app) ?: PreferenceEntity(app)
        db.preferences().upsert(current.copy(preferredGroup = group))
    }
}
