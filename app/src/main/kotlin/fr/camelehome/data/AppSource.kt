package fr.camelehome.data

import android.graphics.drawable.Drawable
import fr.camelehome.domain.AppInfo
import fr.camelehome.domain.AppKey
import kotlinx.coroutines.flow.Flow

data class Shortcut(val id: String, val label: String, val packageName: String, val userSerial: Long)

/** Applications installées et actions dessus. */
interface AppSource {
    val apps: Flow<List<AppInfo>>

    /** Paquets des applications par défaut du téléphone (appels, messages…), à proposer sans historique. */
    fun defaultPackages(): List<String>

    fun icon(key: AppKey): Drawable?

    /** Retourne false si l'application n'a pas pu être ouverte. */
    fun launch(key: AppKey): Boolean

    fun openDetails(key: AppKey)

    fun uninstall(key: AppKey)

    fun shortcuts(key: AppKey): List<Shortcut>

    fun startShortcut(shortcut: Shortcut)
}
