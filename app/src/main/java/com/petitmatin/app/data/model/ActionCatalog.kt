package com.petitmatin.app.data.model

enum class ActionCategory(
    val label: String,
    val emoji: String,
) {
    HYDRATATION("Boisson & Repas", "☕"),
    CORPS("Corps & Soin", "🌿"),
    ESPRIT("Esprit & Calme", "☁️"),
    SOIR("Soir & Sommeil", "🌙"),
    SPORT("Mouvement", "🧘"),
    MAISON("Maison & Orga", "🏡"),
}

data class EmojiCategory(
    val id: String,
    val label: String,
    val icon: String,
    val emojis: List<String>,
)

data class CatalogAction(
    val id: String,
    val title: String,
    val emoji: String,
    val defaultDurationSeconds: Int,
    val note: String = "",
    val category: ActionCategory,
    val featuredInOnboarding: Boolean = false,
)

object ActionCatalog {
    val items: List<CatalogAction> = listOf(
        // Boisson & Repas
        CatalogAction(
            id = "water",
            title = "Boire un grand verre d'eau",
            emoji = "💧",
            defaultDurationSeconds = 60,
            note = "Prendre un instant pour bien s'hydrater",
            category = ActionCategory.HYDRATATION,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "hot_drink",
            title = "Préparer un thé ou café",
            emoji = "☕",
            defaultDurationSeconds = 5 * 60,
            note = "Savourer les premières gorgées tranquillement",
            category = ActionCategory.HYDRATATION,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "herbal_tea",
            title = "Infuser une tisane",
            emoji = "🍵",
            defaultDurationSeconds = 4 * 60,
            note = "Camomille, verveine ou rooibos pour se poser",
            category = ActionCategory.HYDRATATION,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "breakfast",
            title = "Petit-déjeuner",
            emoji = "🥐",
            defaultDurationSeconds = 15 * 60,
            note = "Prendre le temps de manger sans courir",
            category = ActionCategory.HYDRATATION,
        ),
        CatalogAction(
            id = "lemon_water",
            title = "Eau tiède citronnée",
            emoji = "🍋",
            defaultDurationSeconds = 2 * 60,
            note = "Un petit coup de frais",
            category = ActionCategory.HYDRATATION,
        ),

        // Corps & Soin
        CatalogAction(
            id = "skincare",
            title = "Routine soin du visage",
            emoji = "🫧",
            defaultDurationSeconds = 5 * 60,
            note = "Nettoyage doux et hydratation",
            category = ActionCategory.CORPS,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "daylight",
            title = "Ouvrir les volets & prendre la lumière",
            emoji = "🌤️",
            defaultDurationSeconds = 2 * 60,
            note = "Respirer l'air frais à la fenêtre",
            category = ActionCategory.CORPS,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "shower",
            title = "Prendre une douche",
            emoji = "🚿",
            defaultDurationSeconds = 10 * 60,
            note = "",
            category = ActionCategory.CORPS,
        ),
        CatalogAction(
            id = "teeth",
            title = "Se brosser les dents",
            emoji = "🪥",
            defaultDurationSeconds = 2 * 60,
            note = "2 minutes tout en douceur",
            category = ActionCategory.CORPS,
        ),
        CatalogAction(
            id = "get_dressed",
            title = "S'habiller",
            emoji = "👚",
            defaultDurationSeconds = 5 * 60,
            note = "Choisir une tenue confortable",
            category = ActionCategory.CORPS,
        ),
        CatalogAction(
            id = "body_lotion",
            title = "Crème mains ou corps",
            emoji = "🧴",
            defaultDurationSeconds = 2 * 60,
            note = "Un petit geste cocooning",
            category = ActionCategory.CORPS,
        ),

        // Esprit & Calme
        CatalogAction(
            id = "breathe",
            title = "Respirer profondément",
            emoji = "🌬️",
            defaultDurationSeconds = 3 * 60,
            note = "Inspirer 4 s, expirer doucement 6 s",
            category = ActionCategory.ESPRIT,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "read",
            title = "Lire quelques pages",
            emoji = "📖",
            defaultDurationSeconds = 10 * 60,
            note = "Un roman ou un livre qui fait du bien",
            category = ActionCategory.ESPRIT,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "watch_video",
            title = "Regarder une vidéo",
            emoji = "🎬",
            defaultDurationSeconds = 15 * 60,
            note = "Un épisode, un vlog ou une vidéo inspirante",
            category = ActionCategory.ESPRIT,
        ),
        CatalogAction(
            id = "podcast",
            title = "Écouter un podcast",
            emoji = "🎧",
            defaultDurationSeconds = 15 * 60,
            note = "Un moment d'écoute tranquille",
            category = ActionCategory.ESPRIT,
        ),
        CatalogAction(
            id = "journal",
            title = "Écrire quelques lignes",
            emoji = "📓",
            defaultDurationSeconds = 5 * 60,
            note = "Une pensée, une gratitude ou vider sa tête",
            category = ActionCategory.ESPRIT,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "priorities",
            title = "Choisir ses priorités",
            emoji = "✨",
            defaultDurationSeconds = 3 * 60,
            note = "1 à 3 choses importantes maximum",
            category = ActionCategory.ESPRIT,
        ),
        CatalogAction(
            id = "music",
            title = "Écouter une musique douce",
            emoji = "🎵",
            defaultDurationSeconds = 5 * 60,
            note = "Se créer une bulle apaisante",
            category = ActionCategory.ESPRIT,
        ),

        // Soir & Sommeil
        CatalogAction(
            id = "evening_skincare",
            title = "Démaquillage & soin du soir",
            emoji = "🌙",
            defaultDurationSeconds = 5 * 60,
            note = "Enlever la journée en douceur",
            category = ActionCategory.SOIR,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "screens_off",
            title = "Couper les écrans",
            emoji = "📵",
            defaultDurationSeconds = 2 * 60,
            note = "Mettre le téléphone en mode silencieux / nuit",
            category = ActionCategory.SOIR,
        ),
        CatalogAction(
            id = "dim_lights",
            title = "Tamiser les lumières",
            emoji = "🕯️",
            defaultDurationSeconds = 60,
            note = "Passer en lumière douce pour préparer le sommeil",
            category = ActionCategory.SOIR,
        ),
        CatalogAction(
            id = "prep_tomorrow",
            title = "Préparer ses affaires de demain",
            emoji = "🎒",
            defaultDurationSeconds = 4 * 60,
            note = "Tenue, sac, clés : l'esprit tranquille",
            category = ActionCategory.SOIR,
        ),
        CatalogAction(
            id = "gratitude_evening",
            title = "Noter 3 moments doux du jour",
            emoji = "💛",
            defaultDurationSeconds = 3 * 60,
            note = "Même tout petits",
            category = ActionCategory.SOIR,
        ),

        // Mouvement
        CatalogAction(
            id = "stretch",
            title = "S'étirer en douceur",
            emoji = "🧘",
            defaultDurationSeconds = 5 * 60,
            note = "Nuque, dos, épaules et jambes",
            category = ActionCategory.SPORT,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "treadmill_walk",
            title = "Marche sur tapis",
            emoji = "🚶",
            defaultDurationSeconds = 30 * 60,
            note = "Parfait avec un livre, une vidéo ou un podcast",
            category = ActionCategory.SPORT,
        ),
        CatalogAction(
            id = "warmup",
            title = "Échauffement articulaire",
            emoji = "🌸",
            defaultDurationSeconds = 5 * 60,
            note = "Réveiller le corps avant de bouger",
            category = ActionCategory.SPORT,
        ),
        CatalogAction(
            id = "mobility",
            title = "Séance de mobilité / yoga",
            emoji = "🤸",
            defaultDurationSeconds = 10 * 60,
            note = "À son rythme, sans forcer",
            category = ActionCategory.SPORT,
        ),
        CatalogAction(
            id = "walk",
            title = "Petite marche",
            emoji = "👟",
            defaultDurationSeconds = 15 * 60,
            note = "S'aérer les idées",
            category = ActionCategory.SPORT,
        ),

        // Maison & Organisation
        CatalogAction(
            id = "make_bed",
            title = "Faire son lit",
            emoji = "🛏️",
            defaultDurationSeconds = 2 * 60,
            note = "Un petit geste apaisant",
            category = ActionCategory.MAISON,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "tidy_10",
            title = "Rangement express",
            emoji = "🧺",
            defaultDurationSeconds = 10 * 60,
            note = "Remettre chaque chose à sa place sans stress",
            category = ActionCategory.MAISON,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "air_room",
            title = "Aérer la pièce",
            emoji = "🪟",
            defaultDurationSeconds = 2 * 60,
            note = "Renouveler l'air frais",
            category = ActionCategory.MAISON,
        ),
        CatalogAction(
            id = "plants",
            title = "S'occuper des plantes",
            emoji = "🪴",
            defaultDurationSeconds = 3 * 60,
            note = "Vérifier la terre et arroser si besoin",
            category = ActionCategory.MAISON,
        ),
        CatalogAction(
            id = "laundry",
            title = "Lancer ou étendre une machine",
            emoji = "🫧",
            defaultDurationSeconds = 5 * 60,
            note = "",
            category = ActionCategory.MAISON,
        ),
        CatalogAction(
            id = "desk_reset",
            title = "Ranger son espace de travail",
            emoji = "🗂️",
            defaultDurationSeconds = 3 * 60,
            note = "Un bureau clair pour être sereine",
            category = ActionCategory.MAISON,
        ),
    )

    val onboardingIdeas: List<CatalogAction>
        get() = items.filter { it.featuredInOnboarding }

    /**
     * 72 icônes/emojis soigneusement choisis dans l'univers doux de Cocon, organisés en 6 thèmes.
     */
    val emojiCategories: List<EmojiCategory> = listOf(
        EmojiCategory(
            id = "drinks_food",
            label = "Boisson & Repas",
            icon = "☕",
            emojis = listOf("💧", "☕", "🍵", "🧋", "🍋", "🥐", "🥣", "🍓", "🥑", "🥗", "🍯", "🫖"),
        ),
        EmojiCategory(
            id = "body_care",
            label = "Corps & Soin",
            icon = "🫧",
            emojis = listOf("🫧", "🚿", "🛁", "🪥", "🧴", "💆", "💅", "💄", "👚", "🧦", "💊", "🪞"),
        ),
        EmojiCategory(
            id = "sport_move",
            label = "Sport & Marche",
            icon = "🚶",
            emojis = listOf("🚶", "🏃", "🧘", "🤸", "🚴", "🏋️", "🏊", "🥾", "🩰", "🎾", "⛰️", "👟"),
        ),
        EmojiCategory(
            id = "read_screen",
            label = "Lecture & Créatif",
            icon = "📖",
            emojis = listOf("📖", "📚", "🎬", "📺", "🎧", "🎵", "🎙️", "📓", "✍️", "🎨", "🧶", "📷"),
        ),
        EmojiCategory(
            id = "calm_moments",
            label = "Calme & Moments",
            icon = "🌙",
            emojis = listOf("☀️", "🌤️", "🌅", "🌙", "⭐", "☁️", "🌬️", "🕯️", "📵", "🛌", "✨", "💛"),
        ),
        EmojiCategory(
            id = "home_nature",
            label = "Maison & Nature",
            icon = "🏡",
            emojis = listOf("🏡", "🛏️", "🪟", "🪴", "🌸", "🌿", "🧺", "🧹", "🗂️", "🎒", "🐾", "🐱"),
        ),
    )

    val allActionEmojis: List<String> = emojiCategories.flatMap { it.emojis }.distinct()

    val routineEmojis: List<String> = listOf(
        "☀️", "🌙", "🌤️", "🌸", "☕", "🍵", "🌿", "✨", "🧘", "🏡", "⚡", "💛",
        "🚶", "📖", "🫧", "🕯️", "🪴", "☁️"
    )
}
