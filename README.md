# ☀️ Petit Matin

Application Android native de morning routine chronométrée — simple, douce, mignonne et 100 % hors-ligne.

## Fonctionnalités

- **Routines personnalisables** : crée plusieurs routines (*Matin doux*, *Week-end*, *Express*…) avec une routine favorite mise en avant.
- **Catalogue d'idées par thème + actions libres** : choisis des actions prêtes à l'emploi (*Hydratation*, *Corps & Soin*, *Esprit*, *Maison*, *Préparation*) ou crée tes propres étapes avec emoji, durée et note douce.
- **Chronomètre apaisant en arrière-plan** :
  - Transition manuelle par défaut (carillon doux + vibration, puis *Passer à la suite* ou *+1 min*), avec option d'enchaînement automatique.
  - Heure de fin estimée affichée en temps réel.
  - Fonctionne écran éteint grâce au service en arrière-plan et sa notification interactive (*Pause / Suivant*).
  - Option *Garder l'écran allumé*.
- **Sons doux intégrés** : *Carillon doux*, *Marimba doux* ou *Vibration seule*, toujours respectueux du mode silencieux du téléphone.
- **Rappels du matin** : programmables par routine selon les jours de la semaine.
- **Calendrier bienveillant** : un suivi mensuel discret sans séries culpabilisantes, ni points ni badges.
- **Mises à jour intégrées** : recherche automatique discrète et bouton dédié dans les *Réglages* pour télécharger et installer directement la dernière version depuis *GitHub Releases*.

## Compiler l'APK en local

```bash
./gradlew testDebugUnitTest lintDebug assembleRelease
```

L'APK signé prêt à installer sur Android se trouve dans :
`app/build/outputs/apk/release/app-release.apk`

## Mises à jour via GitHub

Chaque push sur `main` compile automatiquement un APK signé en artifact GitHub Actions. Créer un tag `v1.x.x` publie automatiquement une *GitHub Release* que l'application détecte et propose d'installer en 2 clics depuis le téléphone.
