# ✨ Cocon

Application Android native de routines chronométrées (matin, journée, soir, bien-être, maison…) — simple, douce, mignonne et sans pression.

## Fonctionnalités

- **Routines pour toute la journée** : crée autant de routines que tu veux (*Matin doux*, *Soirée calme*, *Sport*, *Rangement express*…), découpe les étapes longues en sous-actions optionnelles et associe un moment (*Matin ☀️*, *Journée 🌤️*, *Soir 🌙*, *Libre ✨*) pour que l'accueil mette automatiquement la bonne routine en avant selon l'heure.
- **Catalogue d'idées enrichi & bibliothèque d'actions** : idées classées par thème (*Boisson & Repas*, *Corps & Soin*, *Esprit & Calme*, *Soir & Sommeil*, *Mouvement*, *Maison & Orga*) + création, renommage synchronisé et suppression d'actions libres (emoji, durée, note douce).
- **Chronomètre apaisant en arrière-plan** :
  - Transition manuelle par défaut (carillon doux + vibration, puis *Passer à la suite* ou *+1 min*), avec option d'enchaînement automatique.
  - Heure de fin estimée affichée en temps réel (recalculée même en pause).
  - Fonctionne écran éteint grâce au service en arrière-plan (`PARTIAL_WAKE_LOCK` + notification interactive *Pause / Suivant*).
- **Ajustement malin des durées réelles** : détecte automatiquement les étapes qui prennent régulièrement plus ou moins de temps que prévu et propose en douceur d'ajuster leur durée en 1 tap (ou d'ignorer la suggestion).
- **Validation « sans le chrono »** : coche une routine comme *Déjà faite* depuis l'Accueil (pour aujourd'hui) ou l'Historique (pour n'importe quel jour du calendrier), en décochant au besoin les étapes ou sous-actions sautées.
- **Mini check-in d'humeur & petite note** : note en option ton ressenti en 1 tap (*Apaisé*, *En forme*, *Fatigué*, *Doucement*) et quelques mots en fin de routine, lors d'un rattrapage manuel ou a posteriori dans l'Historique.
- **Rappels programmés souples** : configurables par routine selon les jours et l'heure, avec action *Dans 15 min* (snooze ponctuel) directement depuis la notification et *Mode pause / vacances* dans les Réglages pour suspendre puis replanifier tous les rappels en un clic.
- **Historique détaillé & suivi d'habitudes bienveillant** : calendrier mensuel multi-routines, détail par étape (`✓ Fait` vs `⏭ Passée`), force d'habitude lissée sans streak punitif remis à zéro et épinglage d'habitudes prioritaires.
- **Apparence douce personnalisable** : mode *Automatique*, *Clair* ou *Sombre* et 4 palettes apaisantes (*Aube pêche*, *Sauge & forêt*, *Lavande du soir*, *Sable chaud*), toutes déclinées en mode clair et sombre.
- **Sauvegarde et restauration JSON** : exporte et restaure toutes tes routines, ta bibliothèque d'actions, ton historique (humeurs et notes incluses) et tes préférences via Google Drive ou le stockage local, avec validation et aperçu avant remplacement atomique.
- **Mascotte évolutive & sons doux intégrés** : *Petit Soleil* en journée et *Petite Lune souriante* le soir ; *Carillon doux*, *Marimba doux* ou *Vibration seule*, toujours respectueux du mode silencieux.
- **Mises à jour & retours intégrés** : notification discrète dès qu'une mise à jour GitHub Release est disponible (téléchargement + installation en 2 clics) et formulaire de retour connecté à Google Sheets.

## Vérifier et compiler l'APK en local

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Pour un APK release signé (avec `keystore.properties` configuré) :

```bash
./gradlew testDebugUnitTest lintDebug assembleRelease
```

L'APK signé prêt à installer sur Android se trouve dans :
`app/build/outputs/apk/release/app-release.apk`
