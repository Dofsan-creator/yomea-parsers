# EpsilonSoft (EPSILONSOFT) — epsilonsoft.to

## Faits
- Navigateurs intégrés (agent « ; wv ») : 403 « Ouvrez dans votre navigateur ». Agent Chrome : défi Cloudflare.
- Correctif appliqué (décision du mainteneur) : agent du moteur sans « ; wv » ; Cloudflare passe (case cochée par le mainteneur).
- Site refait (Laravel + Inertia, plus Madara). Catalogue servi chiffré (`/api/v1/l`, clés dans des props Inertia aux noms obfusqués).
- Lecteur : pages dessinées dans des `<canvas>` à l'intérieur d'un shadow DOM fermé.

## Cause
Protections anti-extraction volontaires.

## Options légitimes
1. Lecteur « page du site » de Yomea (0.2.8, E2) : afficher le site tel quel dans un WebView, suivre la progression dans Yomea.
2. Demander un accès officiel ou une API à l'équipe (Discord du site).

## Décision attendue
Retirer du catalogue actif jusqu'à E2, ou garder visible avec ouverture sur le site.
