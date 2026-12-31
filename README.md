# Lumen TV

Application IPTV (Xtream Codes) pour Android TV, pensée pour la Xiaomi Mi Box et le TV Stick.

## Fonctions

- Connexion Xtream Codes (identifiants chiffrés sur la box)
- Profils (dont un profil enfant), chacun avec ses favoris, reprises, historique et thème
- Accueil : film à la une, Reprendre, Ajouté récemment, Mes chaînes, Ma liste, catégories
- Guide TV en grille avec la ligne de l'heure actuelle
- Films et séries par catégorie, fiches détaillées, saisons et épisodes
- Lecteur Media3 : zapping Haut/Bas et CH+/CH-, numéro de chaîne au clavier, mini-guide (Gauche),
  dernière chaîne, pistes audio et sous-titres, reconnexion automatique, épisode suivant automatique
- Reprise à la seconde près, historique (au-delà de 2 minutes)
- Mise à jour du catalogue chaque nuit à 04:00 et comptage des nouveautés
- Masquage des catégories adultes, 5 thèmes, grande taille de texte

## Compiler

Chaque envoi sur la branche `main` lance la compilation dans l'onglet **Actions**.
L'APK est publié dans **Releases** et toujours disponible à l'adresse :

    https://github.com/<ton-compte>/lumen-tv/releases/latest/download/lumen-tv.apk

## Installer sur la Mi Box

1. Installer **Downloader** (AFTVnews) depuis le Play Store de la box.
2. Paramètres > Préférences de l'appareil > Sécurité et restrictions > Sources inconnues : autoriser Downloader.
3. Dans Downloader, taper l'adresse de l'APK ci-dessus, puis Installer.

Les mises à jour s'installent par-dessus l'ancienne version sans perdre les réglages
(l'APK est toujours signé avec la même clé, `app/lumen.keystore`).
