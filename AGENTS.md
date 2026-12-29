# AGENTS.md — Cocon (petit-matin)

Application Android native de routines douces et chronométrées (Kotlin + Jetpack Compose).

## Stack
- **Langage & UI** : Kotlin, Jetpack Compose, Material 3, Navigation Compose (`compileSdk = 35`, `minSdk = 26`, JDK 17).
- **Thème & Apparence** : `ui/theme/Theme.kt` propose 4 palettes apaisantes (`AppColorPalette` : *Aube pêche*, *Sauge & forêt*, *Lavande du soir*, *Sable chaud*), chacune en mode clair et sombre.
- **Données locales** : Room (`PetitMatinDatabase`, schéma v7 avec `mood` et `note` sur `completion_logs`, KSP) + DataStore Preferences (`UserPreferencesRepository`).
- **Sauvegarde JSON** : format versionné `cocon-backup` (schéma v4 rétrocompatible v1→v4) dans `backup/`.
- **Tests** : JUnit 4 + `kotlinx-coroutines-test` (`app/src/test`).

## Commandes de vérification
```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```
Build release signé localement (si `keystore.properties` est présent) :
```bash
./gradlew testDebugUnitTest lintDebug assembleRelease
```

## Publication & mise à jour automatique (GitHub Releases)
La mise à jour automatique intégrée à Cocon (`AppUpdateManager`) s'appuie sur les **GitHub Releases** déclenchées par les tags `v*` (`.github/workflows/build-apk.yml`).
**Systématiquement (sans demander confirmation)**, dès qu'une évolution ou correction utilisateur est terminée et vérifiée — y compris lors du **lot final qui clôture `ROADMAP.md`** (ne pas publier sur les lots intermédiaires d'une roadmap en cours, publier une seule fois au lot final qui clôture la roadmap) :
1. Incrémenter `versionCode` (+1) et `versionName` (`X.Y.Z` : minor pour une fonctionnalité, patch pour un correctif) dans `app/build.gradle.kts`.
2. Vérifier la compilation (`./gradlew testDebugUnitTest lintDebug assembleRelease`).
3. Commiter, créer le tag `vX.Y.Z` et pousser la branche `main` **et** le tag (`git push origin main vX.Y.Z`) pour publier la GitHub Release automatiquement.

## Invariants d'architecture
1. **Découpage par couche** : `data/` (Room, DataStore, `RoutineRepository`), logique métier pure et testable sans Android dans `backup/` (codec/sérialisation JSON), `history/` (stats, habitudes lissées, suggestions de durée), `timer/`, `reminder/` (planification, snooze 15 min, mode pause/vacances), `util/`, `update/`, `feedback/`, et interface Compose dans `ui/`.
2. **Préservation des données** : toute évolution Room doit utiliser une `Migration` SQL explicite et non destructive (jamais de suppression silencieuse ni de `fallbackToDestructiveMigration`), et toute évolution du format JSON de sauvegarde doit rester rétrocompatible avec les versions précédentes.
3. **Cohérence des habitudes et du catalogue** : les idées intégrées supprimées utilisent un soft-delete (`isDeleted = true` + `sourceBuiltInId`), et tout renommage depuis la bibliothèque passe par `updateCustomActionAndSync` (routines, sous-actions, historique, priorités et suggestions ignorées).
4. **Philosophie produit Cocon** : ton bienveillant en français, pas de streak punitif remis à zéro (force d'habitude lissée par moyenne exponentielle), check-in d'humeur/note et rattrapage manuel toujours facultatifs.
5. **Secrets** : ne jamais commiter `keystore.properties`, les mots de passe ou les clés de signature.
