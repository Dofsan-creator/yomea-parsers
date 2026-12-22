# MangaKawaii (MANGAKAWAII) — www.mangakawaii.fr

## Faits
- Catalogue, recherche, fiches, chapitres : OK sur téléphone.
- Pages de chapitre : 403 Cloudflare (sans défi) pour tout client non-navigateur (PC et OkHttp de Yomea), même avec cookies et référent après passage du navigateur intégré. Le navigateur intégré affiche le chapitre (liens CDN signés `e=`/`st=` présents en clair).

## Cause
Filtre anti-robots ciblé sur la lecture (empreinte client).

## Options légitimes
Lecteur « page du site » (E2) : la lecture se fait dans le navigateur intégré, sans extraction. Pas de téléchargement hors ligne pour cette source.

## Décision attendue
Garder catalogue et fiches, lecture via E2.

## Chantier 0.2.8 — 22/12/2026 (méthode WebView de rendu)
- Le lecteur ne contient plus les variables `chapter_slug` / `oeuvre_slug` / `chapter_server` : la page n'expose que des `<img>` CDN signés (`cdn2.mangakawaii.fr/i/manga/<œuvre>/chapters_fr/<n>/<page>.jpg?e=…&st=…`).
- La page de chapitre répond 403 (nginx d'origine) à OkHttp et à Chromium sans affichage ; la WebView Android l'affiche (24 pages uniques sur WITCHRIV ch. 42).
- Parseur : on essaie d'abord l'ancien format (variables de script), puis on laisse le site afficher le chapitre dans la WebView et on lit les adresses `src` telles qu'il les a écrites (aucune signature calculée par Yomea). Testé sur émulateur : liste de pages obtenue (ch. 44, signatures du site).
- Images : le CDN répond 403 « Attention Required | Cloudflare » à OkHttp, même avec référent et cookies partagés. Yomea n'imite pas un navigateur pour passer ce filtre.
- Donc : Yomea teste la première image ; si elle est refusée (403), la lecture s'ouvre sur le site (« Des mesures supplémentaires sont nécessaires » → Continuer → navigateur intégré). Si le CDN accepte de nouveau les clients HTTP, la lecture dans Yomea reprend sans changement.
- Pas de téléchargement hors ligne tant que le CDN refuse les clients hors navigateur.
