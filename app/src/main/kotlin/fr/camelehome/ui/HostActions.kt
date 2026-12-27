package fr.camelehome.ui

import fr.camelehome.widgets.WidgetProvider

/** Autorisations facultatives, toutes accordées par l'utilisateur. */
enum class Access { HOME_ROLE, LOCATION, CALENDAR, USAGE, NOTIFICATIONS }

/** Ce qui exige l'écran Android lui-même. */
interface HostActions {
    fun isGranted(access: Access): Boolean

    fun request(access: Access)

    /** Fiche de l'application, où lever les « paramètres restreints » d'Android. */
    fun openOwnDetails()

    fun addWidget(provider: WidgetProvider)
}
