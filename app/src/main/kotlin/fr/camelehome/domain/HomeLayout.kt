package fr.camelehome.domain

/** Mise en page de l'accueil, déduite de la fenêtre et du pli, jamais du modèle d'appareil. */
data class HomeLayout(
    val arrangement: Arrangement,
    val suggestions: Int,
    val columns: Int,
    val cards: Int,
    val cardColumns: Int,
) {
    enum class Arrangement {
        /** Une colonne. */
        SINGLE,

        /** Contexte à gauche, applications à droite. */
        SIDE_BY_SIDE,

        /** Appareil posé : à regarder en haut, à toucher en bas. */
        TABLETOP,
    }

    /** La liste complète montre les groupes à côté des applications. */
    val drawerHasGroupPane: Boolean get() = arrangement == Arrangement.SIDE_BY_SIDE

    companion object {
        private const val TWO_PANE_WIDTH = 600
        private const val TABLET_WIDTH = 840
        private const val SHORT_HEIGHT = 480

        fun of(widthDp: Int, heightDp: Int, posture: Posture): HomeLayout = when {
            posture == Posture.TABLETOP -> HomeLayout(
                Arrangement.TABLETOP,
                suggestions = 8,
                columns = 4,
                cards = 2,
                cardColumns = 2,
            )
            posture == Posture.BOOK -> HomeLayout(
                Arrangement.SIDE_BY_SIDE,
                suggestions = 12,
                columns = 4,
                cards = 4,
                cardColumns = 1,
            )
            // Téléphone en paysage ou écran partagé : peu de hauteur, quelle que soit la largeur.
            heightDp < SHORT_HEIGHT && widthDp >= TWO_PANE_WIDTH ->
                HomeLayout(Arrangement.SIDE_BY_SIDE, suggestions = 8, columns = 4, cards = 2, cardColumns = 1)
            heightDp < SHORT_HEIGHT ->
                HomeLayout(Arrangement.SINGLE, suggestions = 4, columns = 4, cards = 1, cardColumns = 1)
            widthDp >= TABLET_WIDTH && widthDp > heightDp ->
                HomeLayout(Arrangement.SIDE_BY_SIDE, suggestions = 15, columns = 5, cards = 6, cardColumns = 2)
            widthDp >= TWO_PANE_WIDTH && heightDp > widthDp * TALL_RATIO ->
                HomeLayout(Arrangement.SINGLE, suggestions = 15, columns = 5, cards = 4, cardColumns = 2)
            widthDp >= TWO_PANE_WIDTH -> HomeLayout(
                Arrangement.SIDE_BY_SIDE,
                suggestions = 12,
                columns = 4,
                cards = 4,
                cardColumns = 1,
            )
            else -> HomeLayout(Arrangement.SINGLE, suggestions = 8, columns = 4, cards = 3, cardColumns = 1)
        }

        private const val TALL_RATIO = 1.25
    }
}
