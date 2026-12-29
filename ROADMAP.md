# Roadmap

## Lot 1 — Sauvegarde et restauration des données
- [x] Concevoir un format de sauvegarde JSON versionné couvrant les routines, étapes, sous-actions, bibliothèque d'actions (y compris les suppressions), l'historique détaillé et les préférences utilisateur (avec tests unitaires aller-retour et gestion des fichiers invalides).
- [x] Ajouter dans les Réglages les boutons « Exporter ma sauvegarde » et « Importer une sauvegarde » via le sélecteur de fichiers Android (compatible Google Drive et stockage local).
- [x] Valider le fichier avant import, afficher un aperçu clair du contenu (nombre de routines, d'actions et de sessions) avec confirmation avant remplacement atomique en base, puis replanifier les rappels actifs.

## Lot 2 — Valider une routine faite « sans le chrono »
- [x] Ajouter une méthode dans le dépôt de données pour enregistrer une routine complétée manuellement pour une date donnée (avec choix des étapes et sous-actions faites ou passées) et ses tests unitaires.
- [x] Ajouter une action discrète « Déjà faite » sur les cartes de routines de l'Accueil (pour aujourd'hui) et dans l'Historique (pour le jour sélectionné dans le calendrier).
- [x] Proposer une feuille de confirmation simple permettant de décocher les étapes éventuellement sautées avant d'enregistrer et de mettre à jour instantanément l'historique et les courbes d'habitudes.

## Lot 3 — Mini check-in d'humeur et petite note après la routine
- [x] Ajouter les champs optionnels d'humeur (`mood`) et de note (`note`) sur les sessions complétées avec une migration Room explicite v6 → v7 non destructive et mettre à jour le format de sauvegarde/restauration JSON + tests unitaires.
- [x] Proposer un check-in d'humeur facultatif en 1 tap (ex. Apaisé, En forme, Fatigué, Doucement) et un champ de petite note sur l'écran de fin de routine (et en option lors du rattrapage manuel).
- [x] Afficher l'humeur et la note sur les sessions dans l'Historique avec possibilité de les ajouter ou modifier a posteriori.

## Lot 4 — Ajustement malin des durées réelles
- [ ] Créer la logique métier pure (testée unitairement) qui analyse l'historique récent d'une routine pour détecter les étapes non sautées dont la durée réelle diffère régulièrement de la durée prévue et calculer une durée suggérée arrondie.
- [ ] Afficher une suggestion douce et non intrusive (dans l'éditeur de routine et/ou le bilan de fin) permettant d'appliquer la nouvelle durée en 1 tap ou d'ignorer la suggestion.
- [ ] Mémoriser les suggestions ignorées pour ne pas redemander tant que les habitudes ne changent pas significativement.

## Lot 5 — Rappels plus souples : snooze et mode vacances
- [ ] Ajouter une action « Dans 15 min » directement sur la notification de rappel pour programmer un report ponctuel sans modifier l'horaire habituel de la routine (avec tests unitaires).
- [ ] Ajouter un « Mode pause / vacances » dans les préférences utilisateur et les Réglages pour suspendre tous les rappels en un clic puis les replanifier automatiquement à la désactivation (y compris au redémarrage via `BootReceiver`).
- [ ] Afficher un bandeau discret dans les Réglages et l'éditeur de routine lorsque les rappels sont en pause vacances, et inclure ce réglage dans la sauvegarde JSON.

## Lot 6 — Palettes de couleurs douces et mise à jour de la documentation
- [ ] Ajouter 4 palettes de couleurs apaisantes dans `Theme.kt` et `UserPreferencesRepository` (*Aube pêche* actuelle, *Sauge & forêt*, *Lavande du soir*, *Sable chaud*), chacune déclinée en mode clair et mode sombre, et les inclure dans la sauvegarde JSON.
- [ ] Ajouter un sélecteur visuel de palette (pastilles aperçu) dans la section Apparence des Réglages avec application immédiate et tests unitaires.
- [ ] Mettre à jour `README.md` et `AGENTS.md` pour refléter toutes les nouvelles fonctionnalités et la nouvelle version du schéma Room.
