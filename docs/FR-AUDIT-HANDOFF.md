# Yomea — Reprise du chantier des parseurs FR (Codex)

Dernière revue : 18 décembre 2026 (UTC).  
Branche de travail : `chatgpt/fr-retirement-20261217`.  
Dépôt : `Dofsan-creator/yomea-parsers`.

## Périmètre et contraintes

- Poursuivre le chantier des sources francophones, une source à la fois. Ne pas modifier les sources des autres langues ni l'application Android dans ce chantier.
- Ne pas fusionner vers `main`, modifier le mécanisme de publication ni produire un APK avant validation et décision explicite du mainteneur.
- Ne pas supprimer les identifiants historiques : les 64 sources à retirer sont désactivées avec `@Broken`, ce qui préserve favoris et références historiques.
- Ne pas déduire qu'un site fonctionne dans Yomea d'un simple HTTP 200, d'une page visible ou d'un domaine accessible. Exiger des preuves distinctes pour catalogue, recherche, détails, lecture autorisée et intégration Android.
- Ne pas contourner les contrôles d'accès, CAPTCHA, restrictions de distribution, paywalls ou erreurs de certificat. Une vérification Cloudflare interactive dans l'application doit respecter les protections du fournisseur. Évaluer les droits d'intégration avant les tests réels.
- Yomea est prévu gratuit et sans publicité. Conserver les crédits et les conditions de réutilisation, notamment pour MangaDex et les contenus libres.

## État exact du registre

110 entrées françaises analysées, dont 64 retraits, 33 à conserver, 8 migrations signalées et 5 en attente. Décision du 18 décembre 2026 après la révision 81a19fc : réserver le catalogue actif aux sources avec preuve de lecture autorisée. Pepper&Carrot et Wikisource conservent leur place sur la base des essais antérieurs. Les 108 entrées marquées @Broken comprennent 64 retraits, 14 entrées déjà bloquées et 30 suspensions temporaires. Une suspension pour validation ne prouve pas une panne. Le registre conserve les identifiants historiques.

Pour lever une suspension, documenter les droits, le catalogue, la recherche si proposée, la fiche et la lecture réelle avant de modifier la ligne concernée et le test FrenchSourcesInventoryTest. Vérifier séparément le masquage dans Android.

| Identifiant | Décision du mainteneur (audit) | État du registre |
|---|---|---|
| `HENTAISCANTRADVF` | Migration signalée | Suspendue pour validation |
| `SUSHISCANFR` | En attente | Suspendue pour validation |
| `TOOMICSFR` | À conserver | Suspendue pour validation |
| `LINEWEBTOONS_FR` | À conserver | Bloquée |
| `MANGAPLUSPARSER_FR` | À conserver | Suspendue pour validation |
| `PEPPER_CARROT_FR` | À conserver | Non bloquée |
| `WIKISOURCE_FR` | À conserver | Non bloquée |
| `WEBTOONS_FR` | À conserver | Suspendue pour validation |
| `EDSCANLATION` | En attente | Suspendue pour validation |
| `ANIMESAMA` | Migration signalée | Bloquée |
| `BLUESOLO` | Migration signalée | Bloquée |
| `LIRESCAN` | En attente | Bloquée |
| `SCANMANGA` | Migration signalée | Bloquée |
| `ASTRALMANGA` | À conserver | Bloquée |
| `BENTOMANGA` | En attente | Bloquée |
| `EPSILONSOFT` | À conserver | Bloquée |
| `JAPSCANSFR` | Migration signalée | Bloquée |
| `LEGACY_SCANS` | En attente | Bloquée |
| `NINEMANGA_FR` | À conserver | Bloquée |
| `POSEIDONSCANS` | Migration signalée | Bloquée |
| `REVOLUTIONSCANTRAD` | Migration signalée | Bloquée |
| `FMTEAM` | À conserver | Suspendue pour validation |
| `FURYOSOCIETY` | À conserver | Suspendue pour validation |
| `HNISCANTRAD` | À conserver | Suspendue pour validation |
| `LELMANGA` | À conserver | Suspendue pour validation |
| `LELSCANVF` | À conserver | Suspendue pour validation |
| `MANGABALL_FR` | À conserver | Suspendue pour validation |
| `MANGAFIRE_FR` | À conserver | Suspendue pour validation |
| `MANGAKAWAII` | Migration signalée | Suspendue pour validation |
| `MANGAMOINS` | À conserver | Suspendue pour validation |
| `MANGASORIGINES` | À conserver | Suspendue pour validation |
| `MANGA_SCANTRAD` | À conserver | Suspendue pour validation |
| `ONISAGA_FR` | À conserver | Suspendue pour validation |
| `PANTHEONSCAN` | À conserver | Suspendue pour validation |
| `RAIJINSCANS` | À conserver | Suspendue pour validation |
| `RIMUSCANS` | À conserver | Suspendue pour validation |
| `SCANTRADUNION` | À conserver | Suspendue pour validation |
| `SCANVF` | À conserver | Suspendue pour validation |
| `SUSHISCAN` | À conserver | Suspendue pour validation |
| `XCOMIC_FR` | À conserver | Suspendue pour validation |
| `EPSILONSCAN` | À conserver | Bloquée |
| `HENTAIORIGINES` | À conserver | Suspendue pour validation |
| `HENTAIZONE` | À conserver | Suspendue pour validation |
| `MANGAHUB` | À conserver | Suspendue pour validation |
| `SCANHENTAIMENU` | À conserver | Suspendue pour validation |
| `TOONFR` | À conserver | Suspendue pour validation |

Les 64 autres identifiants figurent dans `src/test/resources/audit-fr-retired.txt`. Les 108 identifiants historiques figurent dans `audit-fr.txt` ; Pepper&Carrot et Wikisource complètent le total de 110.

## Preuves déjà acquises

- ScantradUnion distingue les séries abandonnées des séries terminées. Le test couvre les deux orthographes du statut d’abandon et les libellés « Terminé » et « One Shot ».

- MangaKawaii conserve chaque titre alternatif de la fiche. Une fixture couvre deux titres distincts. La migration signalée reste à vérifier.

- 18 décembre 2026, 01 h 06 UTC, révision `c81da00` — deux essais réseau réussis en local. Pepper&Carrot a passé le contrôle de la couverture et des pages des deux premiers épisodes. Wikisource a renvoyé les quatre textes sélectionnés. Rapport local `build/reports/live-c81da00`. Aucun essai Android.

- Reprise du 18 décembre 2026 (UTC) à partir de `e63303f`, [CI réussie](https://github.com/Dofsan-creator/yomea-parsers/actions/runs/50192105208). Les filtres des deux sources libres ont passé cette CI.
- Wikisource FR (`1a763a9`) — échec reproduit sur les liens publics, puis résolution locale des quatre œuvres avec leurs clés et chapitres du catalogue. Après correction, 35 tests réussis, 3 ignorés et contrôle DEX réussi.
- Pepper&Carrot FR — les liens de l’ancienne archive et de l’archive actuelle retrouvent la même fiche avec ses crédits, son identifiant historique et ses chapitres. Après correction, 36 tests réussis, 3 ignorés et contrôle DEX réussi. Ces deux contrôles locaux portent sur les liens des fiches, avec données simulées pour Pepper&Carrot. Aucun nouvel essai réseau ou Android.

- Révision `03a6c1ccd0392cb94aaf1c6eea965661cc4a67b2` : [CI 50167046395](https://github.com/Dofsan-creator/yomea-parsers/actions/runs/50167046395) au vert, 25 tests hors ligne réussis, 3 conditionnels ignorés, compilation et vérification DEX réussies.
- Rapport PowerShell du mainteneur, 17 décembre 2026 : deux tests en conditions réelles réussis sur `d672efc0074122b73722ec6dc54a6fe4a556413c`, code de sortie 0. Pepper&Carrot : catalogue, recherche, couverture et pages des deux premiers épisodes. Wikisource : quatre œuvres intégrales. Ces résultats ne constituent pas une validation Android.
- Fixtures hors ligne : Mangas Origines, Manga Scantrad, FMTeam, HniScantrad, ScantradUnion, LelScanVF, RimuScans et métadonnées françaises/crédits MangaDex ; pas de preuve de lecture en conditions réelles.
- Les deux parseurs libres appliquent les filtres locaux de langue et de statut. Pepper&Carrot applique son classement SAFE connu et annonce le filtrage combiné et l’exclusion des tags. Wikisource conserve le classement de contenu inconnu. Recherche et identifiants existants restent inchangés.
- MangaDex : filtre de catalogue français et crédit de groupe testés sur fixtures synthétiques. Le parseur est global/multilingue ; le flux de chapitres reste multilingue. Validation réseau non acquise ; pas de duplication de l'identifiant. [Conditions API](https://gitlab.com/mangadex-pub/mangadex-api-docs/-/blob/main/index.md).
- La révision `d672efc...` exporte les CSV de configuration : 32/32 identités correctes, 31/32 domaines conformes au contrôle syntaxique, 29/32 recherches déclarées, aucune clé de configuration en double.

## Points techniques à réexaminer

| Sujet | Constat et décision prudente |
|---|---|
| 8 migrations | Signalements de nouvelle adresse, pas de preuve de continuité, de droits ou de fonctionnement du parseur ; ne pas activer ou substituer automatiquement un domaine. |
| SUSHISCANFR | Erreur TLS rapportée ; conserver le diagnostic, ne pas dégrader la vérification des certificats. Domaine distinct de SUSHISCAN. |
| EDSCANLATION | Ancien domaine indisponible selon le mainteneur ; pas de remplacement direct établi. |
| BENTOMANGA | Erreur Cloudflare 522 signalée ; conserver en attente et hors catalogue actif. |
| LIRESCAN, LEGACY_SCANS | Fermeture/continuité non établie ; pas de réactivation sans preuve. |
| WEBTOON | WEBTOONS_FR reconnaît les jours français sans confondre VENDREDI et END. Test hors ligne du classement, de la recherche, de la fiche et du calendrier. Le paramètre de locale littéral appartient à l’ancienne variante LINEWEBTOONS_FR, laissée bloquée sans modification. Les deux entrées restent désactivées. |
| LELMANGA, SCANVF, JAPSCANSFR, SCANMANGA | Le registre est français et le parseur utilise Locale.ENGLISH pour les dates. Les essais JVM sur exemples synthétiques confirment que les formats anglais nécessitent la locale anglaise. Vérifier le format réel avant correction ; ne pas remplacer aveuglément. |
| MANGAMOINS | Recherche locale par titre et auteur sur les cinq entrées fixes. Le test contrôle les identifiants et les résultats sans réseau. Source suspendue, accès et lecture à valider. |
| FURYOSOCIETY | Recherche par titre sur la liste alphabétique, distincte des mises à jour récentes. Test sur HTML simulé. Source suspendue, accès et lecture à valider. |
| TOOMICSFR | Domaine par défaut corrigé en `toomics.com`. Le préfixe `/fr` reste dans les requêtes et les liens publics. Test hors ligne du catalogue, des identifiants de fiche et de chapitre et du chemin d’image. Recherche indisponible. La source suspendue ne prend pas en charge les liens partagés. Droits et lecture à vérifier. |
| ONISAGA_FR, SUSHISCAN | Paramètre Cloudflare spécifique déclaré actif par défaut ; ne prouve pas son fonctionnement. |
| Sources commerciales | Confirmer les conditions de distribution, les API et les autorisations avant intégration. Ne pas répliquer de contenu sans droit. |

## Suite pour Codex

1. Commencer par récupérer la branche de travail et vérifier le dernier résultat CI, avant toute nouvelle correction. Travailler dans un arbre propre ou un worktree séparé ; ne pas écraser les fichiers locaux du mainteneur.
2. Lire `docs/FR-AUDIT-FINDINGS.md`, `docs/FR-DEVICE-REPORT.md`, `docs/SOURCES-AUDIT-FR.md`, le présent document, et les ressources de registre.
3. Pour chaque source : distinguer l'état du domaine, la configuration, le contrat du parseur, les droits d'accès et la lecture dans Android. Utiliser des fixtures synthétiques hors ligne pour les tests de régression ; accès réel uniquement lorsque permis.
4. Effectuer des commits petits et ciblés ; préserver les identifiants et exécuter le contrôle CI ci-dessous. Mettre à jour la matrice de décisions avant de modifier un drapeau Broken validé par le mainteneur.
5. Prioriser les corrections et tests de sources officiellement autorisées ; ne déclarer un résultat réellement fonctionnel qu'avec preuve.

### Test de régression recommandé (Windows)

```powershell
.\gradlew.bat test --tests '*FrenchSourcesTest' --tests '*FrenchSourcesInventoryTest' --tests '*FrenchSourcePreflightTest' --tests '*FrenchDomainAuditTest' --tests '*WikisourceFrTest' --tests '*PepperCarrotFrTest' --tests '*LireScan*UtilsTest' --tests '*ParsersBundleTest' checkParsersBundle --no-daemon --max-workers=2 -Pkotlin.compiler.execution.strategy=in-process
```

Java 17 et SDK Android requis pour reproduire la CI complète. Les tests réseau libres sont opt-in et ne doivent pas être activés par défaut dans la CI.

## À reporter au chantier Android

- Activer et afficher automatiquement les sources admissibles de la langue principale lors d'une installation neuve, sans obliger l'utilisateur à les ajouter manuellement. Respecter les drapeaux Broken, les catégories de contenu et les préférences utilisateur ; traiter les sources multilingues via filtre de langue.
- Vérification Cloudflare interactive intégrée à Yomea, avec participation de l'utilisateur quand le fournisseur la requiert ; ne pas contourner les protections.
- Pour les erreurs TLS : avertissement compréhensible et comportement sûr, sans désactiver les contrôles de certificat. Réparer/valider le certificat ou attendre la résolution côté fournisseur.
