# MangaHub (MANGAHUB), mangahub.fr, source adulte

## Faits (émulateur, 21 décembre, 22 h 45, sans affichage des images)
- Le défi Cloudflare du site passe automatiquement. Catalogue (9 titres affichés) et fiche (12 chapitres) OK.
- Lecture : `IllegalArgumentException: No pages`. Le bloc `div.reading-content` de chaque chapitre ne contient aucune image, seulement une vérification « Vérification anti-bot » propre au site : widget Cloudflare Turnstile (`cf-turnstile`, sitekey du site), puis appel `admin-ajax.php action=mh_verify_turnstile` avant de charger le chapitre. Le site utilise aussi Paid Memberships Pro.

## Cause
CAPTCHA volontaire devant chaque chapitre.

## Options légitimes
- Lecteur « page du site » (0.2.8 E2) : l'utilisateur passe la vérification et lit dans le navigateur intégré.
- Vérifier si la validation Turnstile ouvre une session qui permettrait ensuite au parseur de lire les chapitres. À tester avec le mainteneur, qui coche lui-même ; ne jamais résoudre le Turnstile automatiquement.

## Décision attendue
Garder le catalogue, lire via E2.

## Chantier 0.2.8 — 22/12/2026
- Parseur : si la lecture Madara ne trouve aucune image et que le corps du chapitre est la vérification anti-robot du site (`cf-turnstile` ou `mh_verify_turnstile`), le chapitre est ouvert sur le site (action navigateur). C'est le lecteur qui coche la case ; Yomea ne répond jamais au Turnstile.
- Avec la 0.2.8, cette page s'affiche directement dans le lecteur (mode « page du site », E2).
- Si le site sert de nouveau les images, la lecture Madara normale reprend sans changement.
- Pas de téléchargement hors ligne tant que la vérification précède chaque chapitre.
