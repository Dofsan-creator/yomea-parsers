# Audit français — bilan au 17 décembre 2026

Révision inspectée : 31f5de265adc9f64bcaf516869eb784858fb4f46.
CI : https://github.com/Dofsan-creator/yomea-parsers/actions/runs/50122314181 (succès).
Artefact 17149221212, SHA-256 e9d021cce8680ccc6a68190ce5254052cf4d88e4c7e5d8d04492ea10a451c0c1.

## Inventaire et constat

110 sources de locale primaire fr : 97 MANGA, 11 HENTAI, 1 COMICS, 1 BOOK. 110 configurations inspectées, 110 identités cohérentes, 80 fonctions de recherche déclarées. 20 tests FR hors ligne réussis, 3 tests live ignorés dans cette exécution. Aucun échec de test, doublon de clé de configuration ou divergence du domaine par défaut relevé. 49 identifiants distincts avec constat : 46 drapeaux isBroken, deux signalements utilisateur et une anomalie de syntaxe du domaine (les trois derniers distincts des 46). Ces drapeaux ne prouvent pas des pannes réseau actuelles. Les 61 autres entrées n'ont pas de constat dans ce contrôle statique ; cela ne les valide pas.

TOOMICSFR : ConfigKey.Domain contient une base avec chemin /fr, pas uniquement un hôte. Le code HotComicsParser concatène cette base avec un chemin de requête. Anomalie de format confirmée, effet sur la navigation et résolution des liens non reproduit. Le service officiel français existe encore : https://toomics.com/fr. Aucune migration confirmée. Aucun changement du parseur. Les conditions d'utilisation doivent être respectées : https://toomics.com/fr/help/access_terms.

HENTAISCANTRADVF et SUSHISCANFR : signalements du propriétaire, non reproduits. Aucune migration approuvée ni test de lecture effectué.

Limite du rapport : french-preflight.csv exporte Object pour les 110 valeurs engine. Ne pas utiliser cette colonne pour regrouper les causes. La structure du registre, l'identité et les autres contrôles sont distincts de ce champ. Revoir l'instrumentation avant un classement par moteur.

## Preuves de lecture antérieures

Exécution 50118499600, révision 676dac20586111b56fe1ebf81e62df762fc61ef6 : Pepper&Carrot (deux épisodes) et Wikisource (quatre textes sélectionnés) ont réussi. Le rapport JUnit contient deux tests, aucun échec ni test ignoré. Comparaison GitHub jusqu'à 31f5de2 : seuls des tests, rapports, documentation et CI ont changé, aucun parseur de production. Il s'agit de résultats antérieurs pertinents, pas de nouveaux tests live à la révision 31f5de2. Les 108 autres entrées ne disposent pas de validation de lecture dans cette campagne.

## Conditions d'accès aux autres fournisseurs

WEBTOON et MANGA Plus : conditions officielles consultées le 17 décembre 2026 : https://www.webtoons.com/policies/terms et https://mangaplus.shueisha.co.jp/terms_web/eng/. L'accès officiel ne suffit pas à établir une autorisation d'intégration ou de reproduction par un client tiers. La lecture automatisée dans Yomea reste non vérifiée. Pas de contournement des restrictions ni de recherche de miroirs non autorisés. Les autres fournisseurs restent à examiner selon les preuves disponibles, avec priorité à ceux pour lesquels une autorisation ou une licence ouverte est établie.

## Décision d'étape

Audit statique achevé ; audit fonctionnel incomplet. Ne pas assimiler l'absence de signalement à une source opérationnelle. Aucune réparation de parseur, modification d'APK, suppression d'identifiant, modification des autres langues ou publication de bundle dans cette étape. Avant de clôturer l'audit fonctionnel, préciser pour chaque source la preuve disponible ou la raison exacte de non-test. Le fichier détaillé french-diagnostic.csv est dans l'artefact CI. Les essais sur téléphone restent distincts.
