# MangaFire (MANGAFIRE_FR) — mangafire.to

## Faits
- `/api/titles` répond 404. Le parseur hérité calculait une signature `vrf` rétro-ingéniérée pour passer le contrôle anti-robot de l'API ; le mécanisme a changé.

## Cause
Signature anti-robot volontaire ; source agrégatrice.

## Options légitimes
Lecteur « page du site » (E2) ; ne pas re-casser la signature.

## Décision attendue
Retrait du catalogue actif ou ouverture sur le site.
