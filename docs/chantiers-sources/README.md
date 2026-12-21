# Chantiers des sources bloquées (audit 0.2.7, 21 décembre 2026)

Un fichier par source dont la lecture ne fonctionne pas dans Yomea. Chaque chantier distingue les faits observés, la cause, ce qui a été tenté, les options **légitimes** et la décision attendue du mainteneur. Aucune de ces sources n'est contournée : chiffrement, obfuscation, filtres anti-robots ciblés et accès payants sont respectés.

| Source | Identifiant | Blocage | Option légitime principale |
|---|---|---|---|
| EpsilonSoft | EPSILONSOFT | catalogue chiffré, pages en canvas dans un shadow DOM fermé | lecteur « page du site » (0.2.8 E2), accès officiel |
| JapScans.fr | JAPSCANSFR | adresses d'images générées par scripts obfusqués ; contenu sous licence | lecteur « page du site », retrait conseillé (droits) |
| MangaFire | MANGAFIRE_FR | API à signature anti-robot (vrf) changée | lecteur « page du site » |
| MangaKawaii | MANGAKAWAII | pages de chapitre refusées (403) aux clients non-navigateurs | lecteur « page du site » |
| ScantradUnion | SCANTRADUNION | pages servies uniquement dans son lecteur (bannière « Lisez ce chapitre ») | lecteur « page du site », contact de l'équipe |
| SushiScan.fr | SUSHISCANFR | certificat expiré + erreurs 504 | consentement existant ; attendre le site |
| NineManga | NINEMANGA_FR | délai dépassé | réessayer, surveiller |
| Toomics | TOOMICSFR | résolu sur émulateur (version mobile) ; épisodes réservés exclus | connexion par source (E3) |
| MangaHub | MANGAHUB | Turnstile propre au site devant chaque chapitre | lecteur « page du site » (E2) |
| Scan Manga | SCANMANGA | pages chiffrées dans le lecteur du site ; lecture renvoyée au navigateur (conception) | E2 |
| OniSaga | ONISAGA_FR | case Cloudflare humaine + présentation à revoir | à reprendre avec le mainteneur |


## OniSaga (ONISAGA_FR) — à reprendre avec le mainteneur (21 décembre, 22 h 35)
- Émulateur : le défi Cloudflare de `/browse` a été passé automatiquement une fois (`CaptchaCoordinator success=true`, titre « Browse · OniSaga »), puis le parseur n'a rien trouvé (« Rien n'a été trouvé »). Hypothèse : la page Livewire a changé (sélecteurs `div.relative.group`, `a[href*='/manga/']`).
- À la tentative suivante dans le navigateur intégré, Cloudflare exige la case « Vérifiez que vous êtes humain ». Je ne la coche pas. Suite : le mainteneur coche la case sur l'émulateur ou le téléphone, puis inspection de `/browse` par DevTools et adaptation du parseur.
- Nouvel essai à 23 h 25 : pas de session de résolution automatique ; le catalogue renvoie directement une liste vide (« Rien n'a été trouvé ») sans proposer « Résoudre », et le navigateur intégré reste sur « Un instant… ». C'est le même défaut de détection que Toomics (0.2.8 E1-bis) : la page de défi est analysée comme une liste vide. Nécessite la case cochée par le mainteneur pour avancer.
