package fr.camelehome.widgets

import fr.camelehome.domain.Card

enum class MediaCommand { PREVIOUS, TOGGLE, NEXT }

interface CardSource {
    suspend fun cards(now: Long): List<Card>

    fun media(command: MediaCommand)

    /** Ouvre ce que montre la carte (rendez-vous, alarmes…). */
    fun open(card: Card)
}
