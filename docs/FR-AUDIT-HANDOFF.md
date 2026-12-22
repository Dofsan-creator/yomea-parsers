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
| `SUSHISCANFR` | Retirée par le mainteneur le 22/12/2026 | Site en panne |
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
| `EPSILONSOFT` | Retirée par le mainteneur le 22/12/2026 | Pages chiffrées |
| `JAPSCANSFR` | Retirée par le mainteneur le 22/12/2026 | Pages brouillées |
| `LEGACY_SCANS` | En attente | Bloquée |
| `NINEMANGA_FR` | Retirée par le mainteneur le 22/12/2026 | Site en panne |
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
| `PANTHEONSCAN` | À conserver | Validée sur émulateur le 22/12/2026, réintégrée |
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

- Vérification manuelle du mainteneur sur la liste de 46 sources. Le fichier `docs/Liens-FR-a-verifier.txt` contient 41 entrées dont le mainteneur confirme l’accessibilité, avec un avertissement de sécurité signalé pour SUSHISCANFR. Par rapport au relevé initial, huit hôtes et trois chemins ont changé. LINEWEBTOONS_FR, EDSCANLATION, BLUESOLO, BENTOMANGA et LEGACY_SCANS ont été enlevés de la liste manuelle. Les identifiants historiques restent au registre. Cette preuve porte sur les adresses ouvertes par le mainteneur. La lecture dans Yomea requiert un contrôle distinct.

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

### 21 décembre 2026 — Astral Manga, reprise Android 0.2.7

- Référence Android v0.2.7 (0005616), parseurs locaux a371822, manifeste public API 2 annonçant 8c0938c1a0. Le TECNO CH6i répond par ADB et le paquet de production annonce 0.2.7 (19).
- Relevé du lecteur public avant correction : Dice, chapitre 0, 18 positions continues de 1 à 18. Dear Missing Star, chapitre 1, 12 positions continues de 0 à 11. Le parseur exigeait une première position égale à zéro.
- Correction locale : accepter les deux bases, conserver le contrôle de continuité et les identifiants de page. Suite Gradle AstralManga après correction : 23 tests réussis, aucun ignoré, dont le test de catalogue en ligne.
- Le CDN a renvoyé HTTP 403 aux deux requêtes directes échantillonnées sur PC. La validation du lecteur, du téléchargement et de la réouverture hors connexion sur téléphone reste à établir.
- Suite du 21 décembre, TECNO CH6i, paquet isolé com.dofsan.yomea.audit27 (0.2.7, code 19). Dice chapitre 0 : les 18 pages s'affichent. Dear Missing Star chapitre 1 : les 12 pages s'affichent en ligne puis depuis le CBZ, données mobiles coupées (accès réseau vérifié indisponible, puis rétabli). Catalogue trié par nom, pagination jusqu'aux titres en S, couvertures, recherche « Dice » et fiches contrôlés.
- Défaut « Chapitre N - null » reproduit sur les 212 chapitres de Dice. Cause : `optString` d'org.json renvoie le texte « null » pour un nom JSON nul. Correction locale par `chapterTitle`, qui teste `isNull`. Les identifiants de chapitre sont inchangés. Suite AstralManga : 24 tests réussis, aucun ignoré, dont le test en ligne étendu à Dice sans titre « - null ». L'APK audit27 recompilée avec `-PyomeaVersionCode=19 -PyomeaVersionName=0.2.7` puis installée en mise à jour (données conservées) affiche « Chapitre 0 » et ouvre toujours 18 pages. Sans ces propriétés, la compilation produit le code 6 et Android refuse la mise à jour. Astral Manga est validée sur téléphone.

### 21 décembre 2026 — Aniverse (RAIJINSCANS), Android 0.2.7

- Même appareil et même paquet. Catalogue « Mis à jour » identique à l'API, 280 titres sur 10 pages sans doublon, couvertures chargées, recherche « Omniscient » (2 résultats). Fiche Omniscient Reader's Viewpoint complète : 319 chapitres, auteurs, note, synopsis français.
- Lecture : chapitre 1, 14 pages sur 14, et High-Martial World chapitre 91, publié le jour même, 12 pages sur 12. Téléchargement CBZ du chapitre 1 avec 14 WEBP décodés sur PC, puis relecture des 14 pages hors connexion. Aucune erreur critique. Aniverse est validée sur téléphone, sans correction.
- Limites. Les titres de chapitre sont en coréen, tels que fournis par le site. Aucun chapitre ne portait de `premiumUntil` actif : le filtre premium n'est pas vérifié en réel. Pendant une recherche, le tri affiché reste « Mis à jour » alors que le site classe par pertinence.

### Ordre d'affichage dans Yomea

- « Mes sources » classe la langue principale par identifiant interne et non par libellé. Aniverse (RAIJINSCANS) apparaît donc entre Poseidon Scans et MangAnimEDen (REVOLUTIONSCANTRAD), et non après AnimeSama. EpsilonScan n'est plus au registre de l'APK, EpsilonSoft suit Astral Manga. Ordre affiché : AnimeSama, Astral Manga, EpsilonSoft, FmTeam, FuryoSociety, HentaiOrigines, Hentai-Scantrad, HentaiZone, HniScantrad, JapScans.fr, LelManga, LelScanFr, LireScan, Manga Ball (French), MangaFire (French), MangaHub, MangaKawaii Fr, MangaMoins, MANGA Plus French, Mangas Kaï, Manga Scantrad, NineManga Français, OniSaga, Pepper&Carrot, Poseidon Scans, Aniverse, MangAnimEDen, Rimu Comics, ScanHentai.Menu, ScanManga, ScantradUnion, ScanVf, SushiScan.Net, SushiScan.fr, TooMicsFr, ToonFr, Webtoons French, Wikisource, XComic (French).

### Défauts Android relevés pendant ces contrôles (hors parseurs)

- En défilement vertical, le compteur de page reste figé (1 / 12, 2 / 18, 12 / 12) alors que le curseur et la page affichée avancent. Constaté en ligne et hors connexion.
- Après la lecture de pages volumineuses (PNG de 5 à 17 Mo), le cache des pages (environ 107 Mo) a supprimé la page 1 de Dice. Le lecteur rouvert depuis la pile affichait « Fichier introuvable » avec le chemin du cache. Un nouvel affichage de la page la recharge.
- Dice déclenche la proposition du mode incognito pour contenu adulte, avec « Ne plus demander » coché par défaut.

### 21 décembre 2026 — EpsilonSoft, Android 0.2.7 — bloquée

- 12 h 36 UTC, TECNO CH6i, paquet audit27, données mobiles. Le catalogue affiche « Accès refusé (403) ». Journal : `org.jsoup.HttpStatusException Status=403` sur `https://epsilonsoft.to/?s=&post_type=wp-manga&m_orderby=latest`. « Réessayer » donne le même résultat.
- Depuis le PC, une requête vers `https://epsilonsoft.to/` renvoie HTTP 403, `Server: cloudflare`, `Cf-Mitigated: challenge`, avec la page « Just a moment... » qui contient `challenge-error-text`. Ce marqueur est reconnu par `CloudFlareHelper`, mais sur le téléphone l'application n'a pas levé `CloudFlareProtectedException` ni proposé la vérification. Il faut vérifier côté Android si la page servie à l'appareil diffère ou si l'intercepteur n'est pas appliqué.
- « Ouvrir dans le navigateur » ouvre BrowserActivity. Le défi passe, puis le site affiche sa propre page « Ouvrez cette page dans votre navigateur… Notre lecteur a besoin d'un vrai navigateur ». C'est une restriction volontaire du fournisseur envers les navigateurs intégrés : ne pas la contourner (pas de changement d'agent utilisateur). Recherche, fiches, chapitres, lecture et téléchargement ne sont pas testés.
- Mise à jour 13 h 15 UTC, après la décision du mainteneur de rendre les sources fonctionnelles. Diagnostic exact : avec l'agent du WebView (`; wv`), le 403 vient du site lui-même (page « Ouvrez dans votre navigateur », sans `cf-mitigated`). Avec un agent Chrome, on obtient le défi Cloudflare. Le premier constat ci-dessus sur `CloudFlareHelper` était donc erroné : l'application se comportait correctement.
- Correction locale `EpsilonSoft.userAgentKey` : l'agent du moteur sans `; wv` ni `Version/x`, testé par `EpsilonSoftUserAgentTest` (2 tests). Sur audit27, Cloudflare est résolu automatiquement pour le catalogue, puis le mainteneur a validé à la main le défi interactif des chapitres.
- Blocage restant, de nature technique et non contourné : le site n'est plus un thème Madara. C'est une application Laravel et Inertia. Le catalogue est livré chiffré (`/api/v1/l`, clés injectées dans les props Inertia aux noms obfusqués). Les pages des chapitres sont dessinées dans des `<canvas>` à l'intérieur d'un shadow DOM fermé. Les extraire exigerait de casser ce chiffrement ou de lire le contenu de ces canvas protégés, ce que les règles du projet excluent. Le catalogue de l'application affiche « Rien n'a été trouvé ». Source à garder hors du catalogue actif tant que le fournisseur ne propose pas d'accès ouvert.

### 21 décembre 2026 — FmTeam, Android 0.2.7

- Catalogue de 20 titres identique à `/api/comics`, couvertures chargées, recherche « Blue » concluante. La fiche de Blue Lock compte 3 chapitres, soit tout ce que le site publie (370.1, 370.2, 371). Chapitre 371 : 20 pages sur 20. Le CBZ (20 pages et une couverture, toutes décodées) se relit hors connexion avec des pages identiques.
- Défaut corrigé : `PizzaReaderParser` numérotait les chapitres par leur rang (1, 2, 3) et datait par `updated_at`. FmTeam ne garde en ligne que les derniers chapitres, donc les numéros auraient changé à chaque sortie. La base expose désormais `chapterNumber` et `chapterDate`, dont le comportement par défaut est inchangé pour les autres langues. FmTeam les surcharge pour utiliser chapitre et sous-chapitre (370.1) et `published_on`. Identifiants inchangés. `FmTeamChapterTest` : 3 tests. Vérifié sur audit27 : « #370.1 • 27 nov. 2026 ».
- Constats Android : le compteur se met bien à jour en mode page par page, donc le défaut du compteur figé ne concerne que le défilement vertical. L'archive de Dear Missing Star est nommée `_1.cbz`, sans titre.

### 21 décembre 2026 — FuryoSociety, Android 0.2.7

- État initial dans l'application : tri « Mis à jour » par défaut, avec seulement les 8 dernières mises à jour de l'accueil et 4 couvertures vides. Sur `/mangas`, chaque série apparaît dans les 4 onglets et dans les mises en page bureau et mobile (152 cartes pour 38 séries). Des chapitres étaient datés du « 21 déc. 1965 », parce que le site affiche « Il y a 61 ans » pour les chapitres sans vraie date.
- Corrections locales : `parseList` ne lit que l'onglet `#fs-tous`, déduplique par URL et prend le titre dans `.fs-comic-title a[title]`. Une couverture vide devient nulle. Les tris sont un ensemble ordonné, alphabétique en premier, puisque Yomea ouvre une source sur le premier tri annoncé (`ParserMangaRepository` ignore `defaultSortOrder`). Une date antérieure à 1990 devient inconnue. `FuryoSocietyListTest` : 6 tests, `FrenchSourcesTest` toujours au vert.
- Sur audit27 après correction : tri « Nom » par défaut, 38 séries sans doublon, « #1 » sans date fictive. GANGKING ch.136 : 23 pages sur 23, et le CBZ contient 23 images décodées. 4 séries (KYO KARA ORE WA !!, SHONAN BAKUSOZOKU, Dustland, A-BOUT!!) n'ont pas de couverture sur le site lui-même.
- Hors connexion non conclu, à cause d'un ANR de l'application décrit ci-dessous.

### 21 décembre 2026 — ANR de Yomea (application, hors parseurs)

- 14 h 01 UTC, audit27, Collection puis Téléchargés, juste après la coupure des données mobiles : « Yomea Dev ne répond pas ». `AnrManager` : « Input dispatching timed out … MainActivity … Waited 5001ms for MotionEvent ». Le processus était à 142 % de CPU, et un autre ANR avait déjà eu lieu à 13 h 45. Le dropbox système montre de nombreux ANR d'applications les 19 et 20 décembre, mais leur contenu est perdu et leur paquet n'est pas attribué.
- Constats : le thread principal reste en état R et consomme du CPU en continu (plus de 2 min 24 s cumulées). Le journal de l'application montre 99 « Explicit concurrent copying GC » en 5 minutes, ainsi que des attentes de `ProfileSaver` (69 s) et de `HeapTrim` (36 s). Aucun appel à `System.gc()` dans le code de l'application : la source est probablement une bibliothèque. Les données mobiles ont été rétablies ensuite.
- Pile Java non obtenue : la connexion JDWP échoue à la poignée de main, et `simpleperf` exige `setprop security.perf_harden 0`, un réglage de sécurité non modifié sans accord. Piste suivante : avec l'accord du mainteneur, `simpleperf` ou un rapport `adb bugreport` traité localement. Lien probable avec le « blocage antérieur » noté dans ETAT-YOMEA.md.
- Profilage avec l'accord du mainteneur, 14 h 09 UTC : `security.perf_harden` passé temporairement à 0, puis remis à 1 (vérifié). `simpleperf --app` sur le thread principal, 413 échantillons, mais après l'ANR. Le thread principal ne fait alors que redessiner un `CircularProgressIndicator` indéterminé dans un `CoordinatorLayout` (`onDescendantInvalidated`, `updateDisplayListIfDirty`), sans cadre `org.koitharu`. L'écran Collection hors connexion paraît bloqué sur un chargement sans fin, mais la boucle initiale qui a dépassé 5 s n'est pas capturée. À reproduire en lançant `simpleperf` avant l'ouverture de Collection hors connexion. Le fichier temporaire du téléphone a été supprimé.
- Remarque : après le rapport `simpleperf report`, la valeur était revenue à 0. Elle a été remise à 1 et l'est restée (vérifiée deux fois, aucun processus simpleperf restant).
- Nouvel essai à 14 h 15 UTC après fermeture de l'application figée : Collection, Téléchargés puis GANGKING hors connexion, chapitre 136 relu sur 23 pages identiques à la lecture en ligne. L'ANR ne s'est pas reproduit. FuryoSociety est validée.
- Reproduit à 14 h 20 UTC dans le même enchaînement : Collection, Téléchargés, puis coupure des données mobiles. Profil `simpleperf` pendant l'ANR (685 échantillons, `perf_harden` remis à 1 et vérifié, fichier supprimé du téléphone) : le thread principal reconstruit les display lists à chaque image (`updateDisplayListIfDirty`, `recreateChildDisplayList`). Ces reconstructions viennent de `core.ui.image.AnimatedPlaceholderDrawable.onTimeUpdate` et `AnimatedFaviconDrawable.onTimeUpdate`, appelés depuis `CoverImageView`.
- Cause probable : `AnimatedPlaceholderDrawable` relance un `TimeAnimator` à chaque image tant que son callback n'est pas nul, c'est-à-dire tant que la couverture ne s'est ni chargée ni soldée par une erreur, même si la vue est hors écran ou dans le pool du RecyclerView. Hors connexion, les chargements de couvertures restent en attente : toutes les tuiles animent alors indéfiniment et saturent le thread principal du TECNO jusqu'au délai de saisie. Pistes de correction côté Android, pour la 0.2.8 ou un correctif 0.2.7 selon la décision du mainteneur : arrêter l'animation dans `setVisible(false)` ou au détachement de la vue, partager une seule horloge entre les placeholders, faire échouer vite les couvertures réseau hors connexion, ou limiter la fréquence des invalidations.
- Relecture hors connexion de HentaiOrigines : non effectuée, à cause de l'ANR reproduit. Catalogue (207 titres paginés, couvertures chargées), fiche, 9 chapitres, chapitre 1 lu sur 49 pages sans erreur et CBZ de 49 images décodées sont validés. Les contrôles d'images de cette source adulte ont été faits par mesures automatiques, sans affichage des images.
- Correctif de l'ANR, décidé par le mainteneur. Il est appliqué à `core/ui/image/AnimatedPlaceholderDrawable.kt` et `AnimatedFaviconDrawable.kt` dans le dépôt Android (fichiers non touchés par le chantier 0.2.8, modifications non commitées) et dans la copie d'audit. L'animation s'arrête dès que le drawable n'est plus affiché : `isDisplayed()` vérifie la visibilité du drawable et de ses enveloppes, puis que la vue hôte est attachée et `isShown`. `setVisible(false)` déclenche `stop()`. Le démarrage dans `draw()` exige `isVisible`, et l'invalidation est limitée à une image toutes les 50 ms.
- Vérifié sur audit27 (APK recompilée en code 19, installée en mise à jour avec les données conservées) dans le scénario reproductible : Explorer, Collection, Téléchargés, puis coupure des données. Le thread principal consomme 14 ticks CPU dans les 10 premières secondes, puis 0, contre environ 30 ticks par seconde avant la correction. Pas d'ANR et interface réactive. Relecture hors connexion de HentaiOrigines ensuite : 49 pages sur 49. Aucun test JVM ajouté : le projet n'a pas Robolectric, et la preuve est la reproduction sur l'appareil.

### 21 décembre 2026 — Hentai-Scantrad (HENTAISCANTRADVF), Android 0.2.7

- Contrôles faits par mesures automatiques, sans affichage des images. Catalogue de 135 titres paginés sans doublon, 9 couvertures sur 9 chargées. La recherche « Habite » renvoie le titre attendu en premier. Fiche complète, chapitres datés, chapitre 1 lu sur 45 pages sans erreur dans le journal. Le CBZ (45 images décodées puis copie supprimée du PC) se relit hors connexion depuis Collection, sans ANR grâce au correctif. Aucune correction nécessaire.

### 21 décembre 2026 — HentaiZone, Android 0.2.7

- Contrôles faits par mesures automatiques, sans affichage des images. Le catalogue pagine (pages de 10, 132 titres distincts relevés, chargement lent) et les couvertures sont chargées. La recherche « Kabosu » renvoie le titre attendu. Après passage de Cloudflare : 1 chapitre, 20 pages sur 20, CBZ de 20 pages plus la couverture, relu hors connexion depuis Collection sans ANR.
- Défaut côté Android : le POST `…/ajax/chapters/` reçoit `Cf-Mitigated: challenge`, alors que la fiche s'était chargée. La fiche affiche alors « Échec du chargement de la liste des chapitres ». L'auto-résolution échoue en silence, et la snackbar « Résoudre » est en `LENGTH_SHORT` (environ 2 s, difficile à saisir) : son action n'a rien ouvert de visible. En revanche, « Ouvrir dans le navigateur » depuis le menu de la fiche passe le défi automatiquement, puis la liste des chapitres se charge. Hypothèse à vérifier : le résolveur rouvre en GET l'URL de la requête POST refusée. Pistes : résoudre sur l'URL publique de la fiche ou la racine du domaine, et rendre la snackbar Cloudflare indéfinie.
- Le site annonce un nouveau site « beta.hentaizone.xyz ». Migration à surveiller, sans substitution automatique de domaine.
- Remarque générale : les « Explicit concurrent copying GC » répétés de l'APK d'audit viennent de LeakCanary (base `leaks.db`), présent uniquement en debug. Ce n'est pas un défaut de production.

### 21 décembre 2026 — HniScantrad, Android 0.2.7

- PizzaReader, 6 séries identiques à `/api/comics`, couvertures chargées, recherche « Major » concluante. Buyuden : 134 chapitres, le chapitre 134 lu sur 15 pages, téléchargé via « Enregistrer le manga », puis relu hors connexion. Aucune correction : le site publie des listes complètes, donc la numérotation par rang correspond au numéro publié. Le tome est fourni par l'API (`volume`) mais n'est pas repris par le parseur (volume 0), point mineur.
- Constat Android : en mode sélection de chapitres, la barre n'offre pas toujours l'icône de téléchargement (« Marquer comme actuel » et « Tout sélectionner » seulement) ; le téléchargement passe alors par « Télécharger », puis « Enregistrer le manga ».

### 21 décembre 2026 — JapScans.fr (JAPSCANSFR), Android 0.2.7 — bloquée

- Le catalogue de l'application passe Cloudflare, mais l'URL du parseur `https://www.japscan.foo/manga/?order=update&page=1` renvoie HTTP 404 (« Cette page n'existe pas ou plus »). Le bouton « Résoudre » rouvre cette même URL. La page d'accueil fonctionne, comme l'a signalé le mainteneur. Le site n'utilise plus le thème MangaReader : il est passé à la structure JapScan classique (`/mangas/`, `/updates/`, séries sous `/manga/`, `/manhwa/`, `/manhua/`, `/bd/` et `/comic/`).
- Lecteur, inspecté dans le WebView de l'application d'audit : les pages sont des images ordinaires servies par `c4.japscan.foo`, mais leurs adresses sont générées par des scripts obfusqués aux noms aléatoires (`/ujs/…`, `/b1f4adb0/<hash>.js`), puis dessinées dans des `<canvas>`. C'est une mesure anti-extraction volontaire. Obtenir ces adresses exigerait d'exécuter ou décoder ces scripts, ou d'intercepter le rendu dans un WebView, ce qui contournerait cette protection. Non fait. Le chapitre observé (One Piece 1202) porte par ailleurs les crédits d'une édition française officielle.
- Décision technique : ne pas réécrire le catalogue seul, car les titres seraient illisibles. Source à garder hors du catalogue actif.

### 21 décembre 2026 — LelManga, en cours (session interrompue)

- 15 h 32 UTC, audit27 : le catalogue « Mis à jour » s'affiche avec titres et couvertures, et les genres sont proposés. Restent à faire : pagination, recherche, fiche, chapitres et dates (parseur en `Locale.ENGLISH`, à vérifier), lecture complète, téléchargement et hors connexion. Ensuite, poursuivre dans l'ordre affiché : LelScanFr, LireScan, Manga Ball (French)… et Scan Manga en dernier.
- Suite LelManga, 21 décembre 2026 : pagination validée sur audit27 (168 titres distincts sans doublon). Deux défauts corrigés localement. (1) La recherche affichait « Contenu non trouvé ou supprimé » sous les résultats, parce que la page 2 (`/page/2/?s=…`) répond 404. Une surcharge de `getListPage`, propre à LelManga, traite ce 404 au-delà de la page 1 comme une fin de liste. (2) Les chapitres n'avaient aucune date : le site publie « décembre 20, 2026 » alors que le parseur lisait en `Locale.ENGLISH`. `sourceLocale` passe en `Locale.FRENCH`, ce qui ne modifie pas la locale « fr » du registre, contrôlée par `FrenchSourcesInventoryTest`. `LelMangaListTest` : 2 tests. `FrenchSourcesTest` (32) et `FrenchSourcesInventoryTest` (3) restent au vert. Vérification sur l'appareil prévue avec l'APK groupée.

### Méthode accélérée pour les sources restantes (demande du mainteneur)

- `FrenchDeepAuditTest` (opt-in `YOMEA_LIVE_DEEP_AUDIT=1`, liste réductible via `YOMEA_DEEP_IDS`) parcourt chaque source depuis le PC avec le vrai parseur et l'agent WebView du TECNO : catalogue sur deux pages, recherche, fiche, chapitres et dates, pages du dernier chapitre, en-têtes des première et dernière images. Une ligne par source dans `build/reports/yomea-deep-audit/summary.txt`. Le téléphone ne sert plus qu'aux sources en échec ou derrière Cloudflare, et à un contrôle final avec une APK regroupant tous les correctifs.

### 21 décembre 2026 — Résultats de la passe accélérée (FrenchDeepAuditTest)

- Validées depuis le PC, de bout en bout jusqu'aux images en HTTP 200 : Toomics, Pepper&Carrot, Webtoons, Poseidon Scans, LelManga, LelScanFr, Manga Ball, Manga Scantrad, ScanVf, SushiScan.Net, XComic. Le contrôle sur téléphone reste à faire avec l'APK groupée.
- Corrigées puis revalidées en ligne. LireScan : lecteur passé à `ts_reader.run`. MangAnimEDen : pages `img.reader-page` avec `data-src`. Mangas Kaï : images déplacées de `/i/` vers le proxy `/p/` du même hôte. Rimu Comics : le HTML ne montre plus que la page de crédits ; lecture des données Next.js du dossier du chapitre, crédits écartés, chapitres payants « Débloquer » non contournés. SushiScan.Net : dates françaises (« d MMMM yyyy »), 59 chapitres datés sur 59. Les tests hors ligne existants restent au vert : FrenchSourcesTest (32), LireScan (2 + 3), MangAnimEDen (6), LelManga (2).
- Bloquées, sans contournement. MangaFire : l'API exige une signature `vrf` anti-robot, que le parseur hérité recalculait par rétro-ingénierie ; elle a changé et l'API répond 404. MangaKawaii : catalogue et fiches fonctionnent, mais les pages de chapitre répondent 403 (Cloudflare, sans défi `cf-mitigated`) à tout client non-navigateur, y compris OkHttp dans Yomea après passage du navigateur intégré et avec ses cookies, alors que le navigateur intégré affiche le chapitre. Les images sont des liens CDN signés présents dans le HTML : seul le filtre anti-robots ciblé sur la lecture bloque. SushiScan.fr : certificat TLS expiré, vérification des certificats non désactivée.
- Côté site, à réessayer : NineManga (délai dépassé). PantheonScan est retirée du registre.
- À contrôler sur téléphone : MangaMoins, OniSaga, MangaHub, ScanHentai.Menu et ToonFr (défi Cloudflare `cf-mitigated`) ; MANGA Plus (images servies par l'API officielle avec clé) ; ScantradUnion (images 403 depuis le PC) ; Wikisource (source de texte).
- Défauts mineurs relevés : dates absentes sur Toomics et LelScanFr ; dates seulement relatives sur Mangas Kaï ; titres de chapitre nuls sur Toomics ; recherche ScanVf refusée avec le tri « Mis à jour » dans le test, à vérifier dans l'application.
- SushiScan.fr, 17 h 20 UTC, avec la fonction de consentement ajoutée par le mainteneur (certificat expiré le 21 novembre 2026, consentement en mémoire pendant 30 minutes, requêtes anonymes). Le mainteneur a accepté lui-même. Le catalogue se charge (9 titres), mais la fiche reçoit HTTP 504 Gateway Time-out du site. Yomea affiche alors « Le réseau n'est pas disponible », ce qui est trompeur. L'intercepteur révoque ensuite le consentement à la première `IOException`, d'où un nouvel avertissement deux minutes plus tard. La règle de révocation n'a pas été assouplie. Décision mainteneur : faut-il qu'une 5xx ou un délai dépassé révoquent ? Source à réessayer quand le site sera stable.

### 21 décembre 2026 — MangaMoins réécrite, et E1 Cloudflare (0.2.8)

- La page d'accueil de MangaMoins est désormais rendue en JavaScript. Le site sert une API JSON appelée par ses propres pages : `/api/v1/mangas?page=N[&q=]` (dernières sorties, une entrée par chapitre), `/api/v1/manga?manga={slug}&chapterLimit=N` (fiche et liste complète, 1 202 chapitres pour One Piece) et `/api/v1/scan?slug={chapitre}` (`pageNumbers` et `pagesBaseUrl`, pages `NN.webp`). Le parseur est réécrit sur cette API. Identifiants conservés : œuvre `generateUid(préfixe)` (« OP », « LCDL »…), chapitre `generateUid("https://mangamoins.com/?scan={slug}")`. Un favori enregistré avec l'ancienne URL préfixe est résolu via les dernières sorties. La recherche par auteur disparaît, car l'API ne la propose pas. Test `mangaMoinsApiKeepsHistoricalIds` (remplace l'ancien test de liste locale) : FrenchSourcesTest 32/32. Le site insère des publicités dans son propre lecteur, ce qui n'est pas une barrière d'accès à l'API.
- Sur TECNO, après le défi Cloudflare passé par le mainteneur : catalogue, Someone Hertz 61 chapitres, lecteur 55 pages.
- E1 (branche Android `chatgpt/android-0.2.8`, commit fdf9267) : un défi Cloudflare sur un POST est résolu sur le Referer du même hôte ou sur la racine du site, et la snackbar « Résoudre » reste affichée. La copie d'audit embarque E1 pour les essais.

### 21 décembre 2026, 19 h — État et reprise

- Validées sur téléphone (audit27) : AnimeSama (mainteneur), Astral Manga, Aniverse, FmTeam, FuryoSociety, HentaiOrigines, Hentai-Scantrad, HentaiZone, HniScantrad, LelManga, Lire Manga, LelScanFr, Manga Ball, MANGA Plus, Mangas Kaï, Manga Scantrad, MangaMoins, Pepper&Carrot, Poseidon Scans, MangAnimEDen, Rimu Comics, ScanVf, SushiScan.Net, Webtoons, XComic.
- Bloquées par une protection volontaire du site, sans contournement : EpsilonSoft, JapScans.fr, MangaFire, MangaKawaii (lecture). Problème côté site : SushiScan.fr (certificat expiré et 504), NineManga (délai dépassé). Retirée du registre : PantheonScan.
- Toomics (en cours) : depuis le PC, 168 titres. Sur le téléphone, le catalogue n'affiche qu'une tuile vide. Le diagnostic intégré indique `HTTPS TLS_OK HTTP=302 CF_CHALLENGE=0`, `CATALOGUE OK COUNT=9`, `PAGINATION EMPTY_OR_END`. Le téléphone reçoit une autre page (redirection 302, probablement contrôle d'âge, version locale ou cookies). Suite : suivre la redirection dans le WebView d'audit (DevTools) et adapter le parseur ou demander au mainteneur de passer le contrôle du site dans le navigateur intégré.
- Restent à traiter sur téléphone : OniSaga (« Rien n'a été trouvé »), MangaHub, ScanHentai.Menu et ToonFr (catalogue non chargé en 60 s, défi Cloudflare probable : utiliser « Résoudre » avec E1), ScantradUnion (images 403, référent ?), Wikisource (lecteur texte à vérifier à l'écran), puis Scan Manga en dernier.
- Outils de reprise (scratchpad de session, non persistants) : smoke.py et smoke_all.sh pour les contrôles téléphone, FrenchDeepAuditTest pour la passe PC (dans le dépôt, opt-in `YOMEA_LIVE_DEEP_AUDIT=1`).

### 21 décembre 2026, 19 h 30 — Toomics et ScantradUnion

- ScantradUnion : catalogue (182), recherche, fiches et chapitres OK. Lecture refusée par le site. La page 1 de chaque chapitre est une bannière « LISEZ CE CHAPITRE — scantrad-union.com », et les vraies pages (`/wp-manga/...`) répondent 403 « Acces refuse » (serveur o2switch) à tout client extérieur à son lecteur, avec ou sans référent ni cookies. Les anciens chapitres sont aussi refusés. Restriction volontaire du fournisseur, non contournée. Un essai d'intercepteur sans référent a été annulé, puisqu'il ne débloquait que la bannière.
- Toomics (en cours). Cause racine : HotComicsParser impose `UserAgents.CHROME_DESKTOP`. Sur téléphone, Cloudflare impose alors un défi que le WebView ne peut pas passer, à cause de l'incohérence bureau/Android, et Yomea ne le détecte pas (302 puis page de défi, point E1-bis 0.2.8). Correctif local dans TooMicsFr : `getRequestHeaders()` reprend l'agent du moteur. Le navigateur intégré passe alors Cloudflare seul.
- Mais avec un agent mobile, Toomics sert sa version mobile rendue en JavaScript. Le catalogue `/fr/webtoon/ranking/genre` ne contient que 9 emplacements `li > div.visual` vides (`javascript:;`), et la fiche `/fr/webtoon/episode/toon/{idx}` n'a plus de `li.normal_ep` (12 liens `/webtoon/detail/`). Données disponibles en JSON : `/fr/webtoon/get_ranking_genre` (en-tête X-Requested-With) renvoie `data[][]` avec `toon_idx`, `display_title`, `img_path`, `genre`… À faire : liste à partir de ce JSON, avec l'URL historique `/webtoon/episode/toon/{toon_idx}` pour garder les identifiants (le test FrenchSourcesTest vérifie `/webtoon/episode/toon/5162`). Puis analyser la fiche et les épisodes gratuits en mobile (repérer gratuit ou payant ; ne jamais contourner les épisodes payants) et les pages du lecteur. Inspection possible par DevTools du WebView d'audit (forward `webview_devtools_remote_<pid>`).

### 21 décembre 2026, 21 h 45 à 23 h — Travail de nuit sur l'émulateur (le mainteneur dort, TECNO non utilisé)

- Émulateur Android 14 `Yomea_API34` (D:\YomeaBuild\avd, accélération WHPX) en français, APK audit27 installée, accueil passé. Sur installation neuve, les sources adultes ne sont pas activées : MangaHub, ScanHentai.Menu et ToonFr ont été activées sur l'émulateur seulement.
- Toomics : parseur passé en version mobile (agent du moteur, catalogue JSON `get_ranking_genre`, fiche mobile avec épisodes librement lisibles seulement), validé sur émulateur (5 épisodes, 61 pages affichées). FrenchSourcesTest 33/33. Détail dans docs/chantiers-sources/TOOMICSFR.md.
- ToonFr : validée sur émulateur sans correction (Cloudflare passé seul, 39 chapitres, 68 pages).
- MangaHub : catalogue et fiches OK ; chaque chapitre est protégé par un Turnstile propre au site. Bloquée, voir chantier.
- ScanHentai.Menu (x-manga.org) : site refait en Next.js avec API JSON ; parseur réécrit, tests 3/3 ; validation émulateur en cours.
- OniSaga : Cloudflare passé automatiquement une fois, puis 0 résultat ; le navigateur intégré exige ensuite la case humaine. À reprendre avec le mainteneur (chantiers-sources/README.md).
- Règles respectées : aucune case Cloudflare ni Turnstile cochée, aucune confirmation d'âge validée, aucun épisode payant contourné, images adultes non affichées (contrôles par données structurées).
