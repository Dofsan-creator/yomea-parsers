# Distribution Yomea Parsers

Ce chantier ne modifie aucune source. Le contrat reste API 2. Les parseurs actuels sont intégrés à l'APK ; les futures versions compatibles peuvent être distribuées indépendamment.

Le workflow .github/workflows/parsers-candidate.yml construit le ZIP DEX vérifié sans clé privée, puis, uniquement sur main via une exécution manuelle sign=true, signe son manifeste dans un job isolé. Il ne publie pas automatiquement de release. Configurer l'environnement yomea-parsers-signing, le limiter à main et protéger son accès ; ajouter le secret YOMEA_PARSERS_SIGNING_KEY (PEM EC PKCS#8) et la variable YOMEA_PARSERS_PUBLIC_KEY (clé publique DER X.509 base64, identique à celle du dépôt Android). Ne jamais publier les clés privées.

Après validation, télécharger l'artefact signé et publier les deux fichiers parsers-v2-<version>.zip et parsers-v2.json dans la release publique au tag parsers-bundle. En premier, publier le nouveau ZIP à nom unique ; ensuite seulement actualiser le manifeste. Garder les ZIP précédents disponibles. Vérifier que la version est strictement supérieure à la précédente. Préserver la révision source et contrôler que la clé correspond à l'APK. Les APK doivent embarquer la clé publique propre à Yomea, jamais celle d'un autre projet.

Avant toute publication automatisée, valider sur un téléphone l'installation du bundle compatible, le refus d'une signature invalide, la persistance des données et le fallback intégré. Toute modification du contrat incompatible nécessite une mise à jour de l'application. Aucune publication publique ni configuration de secret effectuée par ce commit.

Clé publique officielle enregistrée dans gradle.properties (17 décembre 2026). La signature de distribution doit correspondre à cette clé; la variable d'environnement publique peut être laissée vide ou identique. Le secret de signature reste à configurer dans l'environnement protégé.

CI : migration des actions vers Node.js 24, sans changement de Java 17, de Gradle 9 ni de sources. Vérification des workflows en cours.
