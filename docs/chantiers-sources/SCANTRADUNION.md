# ScantradUnion (SCANTRADUNION) — scantrad-union.com

## Faits
- Catalogue (182), recherche, fiches, 557 chapitres datés : OK.
- Lecture : page 1 = bannière « LISEZ CE CHAPITRE — scantrad-union.com » ; vraies pages `/wp-manga/...` : 403 « Acces refuse » (o2switch) avec ou sans référent ou cookies ; anciens chapitres aussi refusés.

## Cause
L'équipe réserve la lecture à son site.

## Options légitimes
Lecteur « page du site » (E2) ; contacter l'équipe pour une autorisation.

## Décision attendue
Garder la fiche, lecture via E2 ou retrait.

## Chantier 0.2.8 — 22/12/2026
- Chromium (PC) : les images `/wp-manga/...` répondent 403 jusqu'à ce que le lecteur du site ait tourné ; elles passent ensuite grâce au cookie de défi de l'hébergeur (`o2s-chl`, httpOnly) et au cookie `stc_h` posé par le script du site.
- Une extraction des images via la WebView suivie d'un téléchargement OkHttp avec ces cookies a été écrite puis abandonnée : ce serait réutiliser hors du lecteur un défi anti-robot de l'hébergeur, alors que l'équipe affiche « LISEZ CE CHAPITRE — scantrad-union.com ».
- Décision appliquée : catalogue, recherche, fiches et chapitres dans Yomea ; « Lire » ouvre le chapitre sur le site (navigateur intégré). Pas de téléchargement hors ligne.
- Pour une lecture dans Yomea : demander l'accord de l'équipe ScantradUnion.
