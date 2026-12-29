# AGENTS.md — Cocon (petit-matin)

Application Android native de routines douces et chronométrées (Kotlin + Jetpack Compose).

## Stack
- **Langage & UI** : Kotlin, Jetpack Compose, Material 3, Navigation Compose (`compileSdk = 35`, `minSdk = 26`, JDK 17).
- **Données locales** : Room (`PetitMatinDatabase`, schéma v7, KSP) + DataStore Preferences (`UserPreferencesRepository`).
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
Dès qu'une évolution ou correction utilisateur est terminée et vérifiée (ou quand l'utilisateur demande un « commit et push » pour publier) :
1. Incrémenter `versionCode` (+1) et `versionName` (`X.Y.Z` : minor pour une fonctionnalité, patch pour un correctif) dans `app/build.gradle.kts`.
2. Vérifier la compilation (`./gradlew testDebugUnitTest lintDebug assembleRelease`).
3. Commiter, créer le tag `vX.Y.Z` et pousser la branche `main` **et** le tag (`git push origin main vX.Y.Z`) pour publier la GitHub Release automatiquement.

## Invariants d'architecture
1. **Découpage par couche** : `data/` (Room, DataStore, `RoutineRepository`), logique métier pure et testable sans Android dans `backup/`, `history/`, `timer/`, `reminder/`, `util/`, `update/`, `feedback/`, et interface Compose dans `ui/`.
2. **Préservation des données** : toute évolution Room doit utiliser une `Migration` SQL explicite et non destructive (jamais de suppression silencieuse ni de `fallbackToDestructiveMigration`).
3. **Cohérence des habitudes et du catalogue** : les idées intégrées supprimées utilisent un soft-delete (`isDeleted = true` + `sourceBuiltInId`), et tout renommage depuis la bibliothèque passe par `updateCustomActionAndSync` (routines, sous-actions, historique et priorités).
4. **Philosophie produit Cocon** : ton bienveillant en français, pas de streak punitif remis à zéro (force d'habitude lissée par moyenne exponentielle).
5. **Secrets** : ne jamais commiter `keystore.properties`, les mots de passe ou les clés de signature.
