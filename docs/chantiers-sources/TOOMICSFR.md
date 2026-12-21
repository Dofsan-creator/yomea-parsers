# Toomics (TOOMICSFR) — toomics.com/fr (plateforme officielle, épisodes payants)

## Faits
- PC (agent bureau) : 168 titres, pages OK.
- Téléphone : agent bureau imposé par HotComicsParser → défi Cloudflare insoluble dans le WebView ; Yomea ne le détecte pas (302 puis page de défi : 0.2.8 E1-bis).
- Correctif : agent du moteur → Cloudflare passe seul. Mais version mobile rendue en JavaScript : catalogue = 9 emplacements vides ; fiche sans `li.normal_ep`.
- JSON disponible : `/fr/webtoon/get_ranking_genre` (X-Requested-With) → `toon_idx`, `display_title`, `img_path`, `genre`.

## Plan
1. Liste depuis ce JSON, URL historique `/webtoon/episode/toon/{toon_idx}` (identifiants conservés).
2. Trouver les appels mobiles de la fiche et des épisodes ; ne proposer que les épisodes gratuits.
3. Pages du lecteur en mobile.
4. Tests hors ligne + téléphone.

## Avancement (21 décembre, 22 h, émulateur Android 14)
- Sur émulateur, Cloudflare passe seul avec l'agent du moteur.
- Mobile : `/fr/webtoon/episode/toon/{idx}` contient la liste complète sous forme de `a.js-episode-link` (98 épisodes pour 4866). Épisodes lisibles librement : `onclick` avec `location.href='/fr/webtoon/detail/code/{code}/ep/{n}/toon/{idx}'` (3 sur 98 sans compte). Les autres : `Base.popupForStat('modal-login', …)` (connexion ou pièces). Exclus, sans contournement.
- Lecteur mobile : 61 pages dans `div[id^=load_image_] img` (sélecteur existant inchangé).
- Parseur réécrit (local) : catalogue depuis `get_ranking_genre` (dédupliqué, titres 18+ exclus comme dans la recherche, filtre par genre) ; fiche mobile (titre og:title, description, épisodes gratuits avec titre, numéro et date française) ; repli sur l'ancien analyseur bureau si aucun lien mobile. URL historiques conservées (`/webtoon/episode/toon/{idx}`, `/webtoon/detail/code/…`). FrenchSourcesTest 33/33 (test de routes adapté, nouveau test mobile).
- Accès aux épisodes réservés : dépendra de la connexion par source (0.2.8 E3), avec le compte de l'utilisateur.
