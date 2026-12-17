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

## Contrôle des changements de domaine

Le rapport french-domains.csv liste les domaines effectivement configurés dans le registre et leurs variantes déjà déclarées. Aucun balayage réseau de tous les domaines ni changement automatique. Une variante configurée n'est pas une preuve de migration. Distinguer même hôte, variante officielle www/mobile, redirection temporaire, redirection permanente à vérifier, accès refusé (403/451), limitation (429), indisponibilité (5xx), absence (404/410), problème DNS/TLS. Un nouveau domaine ne devient une destination approuvée qu'après confirmation indépendante du fournisseur, contrôle de droits et vérification HTTPS. Conserver l'identifiant de source et comparer les anciens liens et identifiants d'œuvres/chapitres dans des fixtures synthétiques.

Constat documentaire du 17 décembre 2026 : WEBTOON (https://www.webtoons.com/fr/ et https://m.webtoons.com/fr/), MANGA Plus (https://mangaplus.shueisha.co.jp/web_pages/1150/) et Pepper&Carrot (https://www.peppercarrot.com/fr/) restent présents sur les domaines officiels connus. Ceci n'est pas une validation du parseur. LINEWEBTOONS_FR reste marqué broken ; ne pas le réactiver ni remplacer par un autre service sur la seule base d'une page d'accueil. Aucun nouveau domaine fournisseur n'a été approuvé par cette étape.

Test réel limité au webcomic sous CC BY 4.0 Pepper&Carrot : workflow Sources live (open license), sans cookies, sans redirections automatiques, arrêt si l'hôte HTTPS diffère. Les autres tests live restent non exécutés tant que l'accès et les droits ne sont pas établis.

### Première migration confirmée : Pepper&Carrot
Le rapport XML de l'exécution 50115177169 montre un échec à l'assertion du titre du premier épisode (ligne 88), après vérification du nombre d'épisodes. L'ancienne page /fr/webcomics/index.html redirige vers /fr/webcomics/peppercarrot.html sur le même domaine officiel. La requête de catalogue et publicUrl utilisent désormais la nouvelle adresse, tandis que la clé historique et le champ url sont conservés. Le sélecteur recherche les liens d'épisode titrés, même hors figcaption. Les redirections automatiques restent désactivées pour le test live. Une nouvelle vérification réelle est nécessaire ; aucun résultat de lecture n'est présumé.

## Lot 2 : livres libres en français

Pepper&Carrot : CI 50116547412 et test live 50116547640 réussis à la révision 95b31882ee20f4f9c5e04a308c78be62a300700c. Nouveau parseur WIKISOURCE_FR, type BOOK, catalogue initial limité et local de quatre textes classiques (Perrault, La Fontaine, Maupassant). Recherche locale titre/auteur, une unité de lecture par texte ; pas de requête lors des recherches globales. API officielle https://www.mediawiki.org/wiki/API:Parsing_wikitext, attribution à l'édition, révision et conditions de réutilisation, HTML nettoyé, sans images externes. Domaines approuvés explicitement, pas de redirections suivies. Les tests réseau ne doivent porter que sur les quatre textes sélectionnés. Ce n'est pas une intégration de l'ensemble de Wikisource. Compilation et test live de ce lot à confirmer avant distribution. Ne pas modifier les domaines des autres fournisseurs sans preuve de migration et autorisation.

## Signalements utilisateur du 17 décembre 2026

| ID | Signalement | Analyse statique | État |
|---|---|---|---|
| HENTAISCANTRADVF | Modification du site | Hérite de MadaraParser, format HENTAI, aucune adaptation spécifique autre que la date | Modification non confirmée, droits et accès à vérifier |
| SUSHISCANFR | Ne fonctionne pas | Hérite de MangaReaderParser, catalogue /catalogue, identifiant distinct de SUSHISCAN | Panne signalée, cause non reproduite, droits et accès à vérifier |

Les deux identifiants restent inchangés. Aucun nouveau domaine, contournement, téléchargement de contenu ou réactivation n'a été effectué. La presse spécialisée rapporte des difficultés d'accès et des réclamations d'ayants droit sur ces services ; les sources publiques ne suffisent pas à établir une migration autorisée ni la cause de l'erreur sur l'appareil. Ne pas confondre les deux identifiants SushiScan. Le rapport french-domains.csv distingue désormais les signalements utilisateur des vérifications réseau et de l'état statique. Pour un diagnostic complémentaire, recueillir le message d'erreur exact et l'étape (catalogue, recherche, fiche, lecture) sans contenu explicite ni données personnelles. Priorité à la maintenance des fournisseurs autorisés.
