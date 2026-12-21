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
