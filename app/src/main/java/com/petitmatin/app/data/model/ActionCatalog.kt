package com.petitmatin.app.data.model

enum class ActionCategory(
    val label: String,
    val emoji: String,
) {
    HYDRATATION("Hydratation", "💧"),
    CORPS("Corps & Soin", "🌿"),
    ESPRIT("Esprit", "☁️"),
    MAISON("Maison", "🏡"),
    DEPART("Préparation", "🎒"),
}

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
        // Hydratation & Petit-déjeuner
        CatalogAction(
            id = "water",
            title = "Boire un grand verre d'eau",
            emoji = "💧",
            defaultDurationSeconds = 60,
            note = "À température ambiante pour se réveiller en douceur",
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
            id = "breakfast",
            title = "Petit-déjeuner",
            emoji = "🥐",
            defaultDurationSeconds = 15 * 60,
            note = "Prendre le temps de bien manger sans courir",
            category = ActionCategory.HYDRATATION,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "lemon_water",
            title = "Eau tiède citronnée",
            emoji = "🍋",
            defaultDurationSeconds = 2 * 60,
            note = "Un petit coup de frais au réveil",
            category = ActionCategory.HYDRATATION,
        ),

        // Corps & Soin
        CatalogAction(
            id = "stretch",
            title = "S'étirer en douceur",
            emoji = "🧘",
            defaultDurationSeconds = 5 * 60,
            note = "Nuque, dos, épaules et jambes",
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
            id = "skincare",
            title = "Routine soin du visage",
            emoji = "🫧",
            defaultDurationSeconds = 5 * 60,
            note = "Nettoyage, hydratation et crème solaire",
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
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "get_dressed",
            title = "S'habiller",
            emoji = "👚",
            defaultDurationSeconds = 5 * 60,
            note = "Choisir une tenue confortable pour la journée",
            category = ActionCategory.CORPS,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "yoga",
            title = "Petite séance de mobilité",
            emoji = "🌸",
            defaultDurationSeconds = 10 * 60,
            note = "Réveiller le corps à son rythme",
            category = ActionCategory.CORPS,
        ),

        // Esprit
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
            id = "journal",
            title = "Écrire quelques lignes",
            emoji = "📓",
            defaultDurationSeconds = 5 * 60,
            note = "Une intention ou une petite gratitude",
            category = ActionCategory.ESPRIT,
        ),
        CatalogAction(
            id = "read",
            title = "Lire quelques pages",
            emoji = "📖",
            defaultDurationSeconds = 10 * 60,
            note = "Un roman ou un livre inspirant",
            category = ActionCategory.ESPRIT,
        ),
        CatalogAction(
            id = "priorities",
            title = "Choisir sa priorité du jour",
            emoji = "✨",
            defaultDurationSeconds = 3 * 60,
            note = "1 à 3 choses importantes maximum",
            category = ActionCategory.ESPRIT,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "music",
            title = "Écouter une musique douce",
            emoji = "🎵",
            defaultDurationSeconds = 5 * 60,
            note = "Se mettre dans une bonne ambiance",
            category = ActionCategory.ESPRIT,
        ),

        // Maison
        CatalogAction(
            id = "make_bed",
            title = "Faire son lit",
            emoji = "🛏️",
            defaultDurationSeconds = 2 * 60,
            note = "Un premier petit geste apaisant",
            category = ActionCategory.MAISON,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "air_room",
            title = "Aérer la chambre",
            emoji = "🪟",
            defaultDurationSeconds = 2 * 60,
            note = "Renouveler l'air frais du matin",
            category = ActionCategory.MAISON,
        ),
        CatalogAction(
            id = "plants",
            title = "Dire bonjour aux plantes",
            emoji = "🪴",
            defaultDurationSeconds = 2 * 60,
            note = "Vérifier la terre et arroser si besoin",
            category = ActionCategory.MAISON,
        ),
        CatalogAction(
            id = "tidy",
            title = "Petit rangement express",
            emoji = "🧺",
            defaultDurationSeconds = 5 * 60,
            note = "Laisser un espace agréable pour le retour",
            category = ActionCategory.MAISON,
        ),

        // Préparation / Départ
        CatalogAction(
            id = "pack_bag",
            title = "Préparer son sac",
            emoji = "🎒",
            defaultDurationSeconds = 3 * 60,
            note = "Clés, gourde, téléphone, écouteurs",
            category = ActionCategory.DEPART,
            featuredInOnboarding = true,
        ),
        CatalogAction(
            id = "weather",
            title = "Vérifier la météo",
            emoji = "🌦️",
            defaultDurationSeconds = 60,
            note = "Parapluie ou lunettes de soleil ?",
            category = ActionCategory.DEPART,
        ),
    )

    val onboardingIdeas: List<CatalogAction>
        get() = items.filter { it.featuredInOnboarding }

    val routineEmojis: List<String> = listOf(
        "☀️", "🌤️", "🌸", "☕", "🌿", "✨", "🥐", "⚡", "🌙", "🪴", "💛", "🦋"
    )

    val actionEmojis: List<String> = listOf(
        "💧", "☕", "🥐", "🍋", "🧘", "🌤️", "🫧", "🚿", "🪥", "👚",
        "🌸", "🌬️", "📓", "📖", "✨", "🎵", "🛏️", "🪟", "🪴", "🧺",
        "🎒", "🌦️", "💊", "🍵", "🧴", "💄", "🎧", "🐾", "🚶", "💌"
    )
}
