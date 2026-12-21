# Scan Manga (SCANMANGA), scan-manga.com

## Faits (émulateur, 21 décembre, 23 h 30)
- Catalogue (m.scan-manga.com), fiche et liste des chapitres OK (A Divine Masquerade : 15 chapitres).
- Lecture : le parseur appelle volontairement `requestBrowserAction` (« Des mesures supplémentaires sont nécessaires »). La page de lecture charge crypto-js et utilise `atob`, `eval` et `fromCharCode` : la liste des pages est chiffrée et obfusquée côté client.

## Décision
Conserver la lecture dans le navigateur, sans déchiffrement par Yomea. Le lecteur « page du site » (0.2.8 E2) pourra intégrer cette lecture et suivre la progression.
