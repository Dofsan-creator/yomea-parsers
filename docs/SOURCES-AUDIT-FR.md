# Yomea Sources — audit francophone

Base : bundle public API 2, version 1797488697, révision source 8914240698c997d93d93ba7df06a6664924a948b. Branche isolée chatgpt/sources-audit-fr. Ne pas publier ni modifier Android, main ou le bundle officiel avant validation.

## Inventaire reproductible (hors réseau)

La CI exécute FrenchSourcesInventoryTest en plus des tests existants. L'artefact yomea-parsers-reports contient build/reports/yomea-sources/registry.csv, french-audit.csv et summary.txt. La file d'audit réunit les locales fr et les 108 identifiants historiques ; les sources multilingues peuvent nécessiter une revue distincte. Le drapeau isBroken est un état du registre, pas un diagnostic réseau. Aucun contenu n'est téléchargé par ce test.

## Méthode

Pour chaque fournisseur, établir l'autorisation et les conditions d'accès avant un test réel. Priorité aux éditeurs officiels, œuvres sous licence ouverte et contenus du domaine public dans la juridiction concernée. Les autres entrées restent à évaluer, sans présumer de leurs droits. Pas de contournement de protections, de paywall, de géoblocage ou de limitation d'accès.

Statuts distincts : NOT_TESTED, REGISTRY_BROKEN (indication statique), AUTH_REQUIRED, ACCESS_RESTRICTED, NETWORK_ERROR, EMPTY_CATALOGUE, PARSE_ERROR, METADATA_OK, READING_OK (uniquement contenus autorisés effectivement lus). Ne jamais déduire READING_OK d'une compilation, d'un statut HTTP 200 ou d'une liste de pages. Conserver la date, la version, la preuve et le périmètre de chaque vérification.

Ordre : catalogue, recherche lorsqu'elle est prise en charge, fiche, chapitres accessibles, lecture autorisée, stabilité des identifiants historiques, contrôles de régression hors réseau. Distinguer fonctionnalité non proposée et erreur. Les tests live restent opt-in et limités aux contenus et accès autorisés. Pepper&Carrot (CC BY 4.0) dispose déjà d'un test facultatif ; le vérifier séparément avant de déclarer la lecture réelle validée.

## Distribution

Contrat API 2 inchangé. Ne pas réutiliser un numéro de bundle publié, ni supprimer les identifiants historiques. Une candidate non signée ne remplace jamais un bundle public. Signature avec la clé Yomea existante, vérification sur appareil, validation explicite puis ZIP à nom unique avant manifeste. Conserver le précédent ZIP. Voir docs/YOMEA-DISTRIBUTION.md.
