package fr.camelehome.domain

/** Groupes proposés par le classement automatique. */
enum class GroupKind {
    SOCIAL,
    COMMUNICATION,
    GAMES,
    MUSIC,
    VIDEO,
    PHOTO,
    TRAVEL,
    PRODUCTIVITY,
    NEWS,
    FINANCE,
    SHOPPING,
    HEALTH,
    TOOLS,
    OTHER,
}

/**
 * Classe une application : table des applications connues, puis catégorie déclarée, puis mots-clés.
 * Le choix antérieur de l'utilisateur est prioritaire et géré par l'appelant.
 */
object AutoGrouper {
    fun classify(app: AppInfo): GroupKind =
        known(app.key.packageName) ?: declared(app.category) ?: keywords(app) ?: GroupKind.OTHER

    private fun known(packageName: String): GroupKind? =
        KNOWN.firstOrNull { (prefix, _) -> packageName == prefix || packageName.startsWith("$prefix.") }?.second

    private fun declared(category: DeclaredCategory): GroupKind? = when (category) {
        DeclaredCategory.GAME -> GroupKind.GAMES
        DeclaredCategory.AUDIO -> GroupKind.MUSIC
        DeclaredCategory.VIDEO -> GroupKind.VIDEO
        DeclaredCategory.IMAGE -> GroupKind.PHOTO
        DeclaredCategory.SOCIAL -> GroupKind.SOCIAL
        DeclaredCategory.NEWS -> GroupKind.NEWS
        DeclaredCategory.MAPS -> GroupKind.TRAVEL
        DeclaredCategory.PRODUCTIVITY -> GroupKind.PRODUCTIVITY
        DeclaredCategory.ACCESSIBILITY -> GroupKind.TOOLS
        DeclaredCategory.UNDEFINED -> null
    }

    private fun keywords(app: AppInfo): GroupKind? {
        val words = fold("${app.key.packageName} ${app.label}").split(Regex("[^a-z0-9]+")).toSet()
        return KEYWORDS.entries.firstOrNull { (_, keys) -> keys.any(words::contains) }?.key
    }

    private val KEYWORDS: Map<GroupKind, Set<String>> = mapOf(
        GroupKind.GAMES to setOf("game", "games", "jeu", "jeux", "puzzle", "sudoku", "chess"),
        GroupKind.FINANCE to setOf("bank", "banque", "banking", "wallet", "pay", "finance", "bourse", "budget"),
        GroupKind.HEALTH to setOf("health", "sante", "fitness", "sport", "run", "running", "yoga", "med"),
        GroupKind.SHOPPING to setOf("shop", "shopping", "store", "market", "courses"),
        GroupKind.TRAVEL to setOf("maps", "map", "navigation", "train", "bus", "travel", "voyage", "taxi"),
        GroupKind.MUSIC to setOf("music", "musique", "radio", "podcast", "audio"),
        GroupKind.VIDEO to setOf("video", "tv", "movie", "cinema"),
        GroupKind.PHOTO to setOf("camera", "photo", "photos", "gallery", "galerie"),
        GroupKind.COMMUNICATION to setOf(
            "mail", "email", "message", "messages", "messaging", "chat", "phone",
            "dialer", "contacts",
        ),
        GroupKind.NEWS to setOf("news", "actu", "journal", "info"),
        GroupKind.PRODUCTIVITY to setOf("calendar", "agenda", "docs", "drive", "note", "notes", "office", "task"),
        GroupKind.TOOLS to setOf(
            "settings", "calculator", "calculatrice", "clock", "horloge", "files", "weather",
            "meteo", "scanner", "vpn",
        ),
    )

    private val KNOWN: List<Pair<String, GroupKind>> = buildList {
        fun add(kind: GroupKind, vararg packages: String) = packages.forEach { add(it to kind) }
        add(
            GroupKind.SOCIAL, "com.facebook.katana", "com.facebook.lite", "com.instagram", "com.twitter",
            "com.zhiliaoapp.musically", "com.snapchat", "com.linkedin", "com.reddit", "com.pinterest",
            "org.joinmastodon", "xyz.blueskyweb", "com.bereal", "com.tumblr",
        )
        add(
            GroupKind.COMMUNICATION, "com.whatsapp", "org.telegram", "org.thoughtcrime.securesms",
            "com.facebook.orca", "com.discord", "com.Slack", "com.google.android.gm", "com.microsoft.teams",
            "com.google.android.apps.messaging", "com.samsung.android.messaging", "us.zoom",
            "com.google.android.dialer", "com.samsung.android.dialer", "com.microsoft.office.outlook",
        )
        add(GroupKind.GAMES, "com.rovio", "com.king", "com.supercell", "com.mojang", "com.nianticlabs")
        add(
            GroupKind.MUSIC,
            "com.spotify",
            "deezer.android",
            "com.google.android.apps.youtube.music",
            "com.audible",
            "com.radiofrance",
            "com.soundcloud",
        )
        add(
            GroupKind.VIDEO, "com.google.android.youtube", "com.netflix", "com.disney", "com.amazon.avod",
            "org.videolan.vlc", "com.plexapp", "tv.twitch", "tv.molotov",
        )
        add(
            GroupKind.PHOTO,
            "com.google.android.apps.photos",
            "com.sec.android.gallery3d",
            "com.sec.android.app.camera",
            "com.adobe.lrmobile",
        )
        add(
            GroupKind.TRAVEL, "com.google.android.apps.maps", "com.waze", "com.vsct", "com.ubercab",
            "com.booking", "com.airbnb", "fr.ratp", "com.citymapper",
        )
        add(
            GroupKind.PRODUCTIVITY,
            "com.google.android.calendar",
            "com.google.android.apps.docs",
            "com.google.android.keep",
            "notion.id",
            "com.microsoft.office",
            "com.dropbox",
            "com.todoist",
        )
        add(
            GroupKind.FINANCE,
            "com.paypal",
            "com.boursorama",
            "fr.creditagricole",
            "net.bnpparibas",
            "com.revolut",
        )
        add(GroupKind.SHOPPING, "com.amazon.mShop", "fr.leboncoin", "fr.vinted", "com.alibaba")
        add(
            GroupKind.HEALTH,
            "com.strava",
            "com.coros",
            "fr.doctolib",
            "com.sec.android.app.shealth",
            "com.garmin",
        )
    }
}
