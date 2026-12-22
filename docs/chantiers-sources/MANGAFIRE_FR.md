# MangaFire (MANGAFIRE_FR), mangafire.to

## Faits (22 décembre 2026, 4 h 45 à 5 h 20, observation dans Chromium et curl)
- Transport : 200 sans défi Cloudflare (`cf_clearance` délivré sans interaction). Aucun blocage TLS.
- Le site est devenu une application JavaScript. Les anciennes routes (`/api/titles`, `/filter`) donnent 404. L'API `/api/v2` exige un paramètre `vrf` calculé par le script du site à chaque requête (403 `missing_token` sans lui), et répond en `application/octet-stream`.
- Les pages rendues contiennent tout le nécessaire : catalogue `/browse?languages=fr` (cartes `a.manga-row`), recherche `keyword=`, fiche `/title/{hid}-{slug}` (titre, couverture, résumé, genres, auteurs), chapitres filtrés par le menu de langue du site, 20 par page.
- Lecture : les images sont en clair dans le DOM (`m3z.mfcdn1.xyz/mf/...`), téléchargeables avec les cookies de session et le Referer du site, mais **brouillées en tuiles** que le site remet en ordre à l'affichage.

## Choix (validé par le mainteneur le 22/12 : « le WebView comme couche de rendu »)
- Yomea ne calcule pas `vrf` et ne décode pas les réponses de l'API.
- La WebView de l'application charge la page normalement ; Yomea lit le DOM rendu (`context.evaluateJs`) pour le catalogue, la recherche, la fiche et la liste des chapitres français (menu de langue du site, pages parcourues au plus une toutes les 600 ms).
- Un défi Cloudflare ou Turnstile n'est jamais validé automatiquement : `requestCloudflareVerification` le confie à l'utilisateur.
- Lecture : pas de reconstitution des tuiles ; le chapitre s'ouvre sur le site (`requestBrowserAction`), comme Scan Manga.
- Identifiants conservés : `/title/{hid}-{slug}` (format historique). Les chapitres ont de nouvelles adresses (`/chapter/{id}`), donc de nouveaux identifiants.

## État
- Parseur réécrit (`site/all/MangaFireParser.kt`, 7 langues), `MangaFireDomTest` 6/6, inventaire 3/3.
- Mesures Chromium : catalogue 4 s, recherche vide 4 s, fiche courte 17 s, Jujutsu Kaisen (274 chapitres FR, 14 pages) 64 s.
- Limite : l'ouverture d'une longue fiche prend jusqu'à une minute (le site sert 20 chapitres par page).

## Validation Android (émulateur API 34, rendu logiciel, 22/12/2026 05:35)
- APK audit27 (0.2.7, versionCode 19) recompilé avec ce parseur.
- Catalogue « MangaFire (French) » : 9 titres sur la recherche « MangaFire », couvertures affichées.
- Fiche « Tawawa on Monday » : auteur, tags, synopsis, 38 chapitres FR. Même résultat sur PC avec Chromium (38) ; « /131 » sur le site est le total toutes langues.
- « Lire » affiche « Des mesures supplémentaires sont nécessaires » → Continuer → navigateur intégré sur Ch. 1 FR. Images lues sur le site (tuiles brouillées, non reconstruites).
- Aucune case Cloudflare ni confirmation d'âge touchée.
