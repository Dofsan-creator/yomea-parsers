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
