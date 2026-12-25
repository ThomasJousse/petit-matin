# ✨ Cocon

Application Android native de routines chronométrées (matin, journée, soir, bien-être, maison…) — simple, douce, mignonne et sans pression.

## Fonctionnalités

- **Routines pour toute la journée** : crée autant de routines que tu veux (*Matin doux*, *Soirée calme*, *Sport*, *Rangement express*…) et associe-leur optionnellement un moment (*Matin ☀️*, *Journée 🌤️*, *Soir 🌙*, *Libre ✨*) pour que l'accueil mette automatiquement la bonne routine en avant selon l'heure.
- **Catalogue d'idées enrichi + actions libres** : idées classées par thème (*Boisson & Repas*, *Corps & Soin*, *Esprit & Calme*, *Soir & Sommeil*, *Mouvement*, *Maison & Orga*) + création d'actions libres (emoji, durée, note douce).
- **Chronomètre apaisant en arrière-plan** :
  - Transition manuelle par défaut (carillon doux + vibration, puis *Passer à la suite* ou *+1 min*), avec option d'enchaînement automatique.
  - Heure de fin estimée affichée en temps réel (recalculée même en pause).
  - Fonctionne écran éteint grâce au service en arrière-plan (`PARTIAL_WAKE_LOCK` + notification interactive *Pause / Suivant*).
- **Mascotte évolutive** : *Petit Soleil* en journée et *Petite Lune souriante* le soir.
- **Sons doux intégrés** : *Carillon doux*, *Marimba doux* ou *Vibration seule*, toujours respectueux du mode silencieux.
- **Rappels programmés** : configurables par routine selon les jours et l'heure.
- **Historique détaillé** : calendrier mensuel (avec pastilles multi-routines), détail par étape (`✓ Fait` vs `⏭ Passée`), vue *Par action* filtrable par routine et repérage doux des étapes souvent passées.
- **Mises à jour & retours intégrés** : notification discrète dès qu'une mise à jour GitHub Release est disponible (téléchargement + installation en 2 clics) et formulaire de retour connecté à Google Sheets.

## Compiler l'APK en local

```bash
./gradlew testDebugUnitTest lintDebug assembleRelease
```

L'APK signé prêt à installer sur Android se trouve dans :
`app/build/outputs/apk/release/app-release.apk`
