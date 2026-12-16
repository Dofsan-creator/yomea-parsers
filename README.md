<img src="docs/yomea.png" width="96" alt="Logo de Yomea">

# Parseurs Yomea

Bibliothèque Kotlin pour [Yomea Android](https://github.com/Dofsan-creator/yomea-android). Elle fournit le catalogue, la recherche, les fiches, les chapitres et les adresses de lecture selon les fonctionnalités de chaque fournisseur.

## Vérification locale

Le JDK 17 suffit. Les tests ci-dessous contrôlent le registre historique français et des exemples synthétiques, sans sélectionner de titres au hasard.

```sh
./gradlew test --tests '*FrenchSourcesTest' --tests '*PepperCarrotFrTest' --tests '*LireScan*UtilsTest' --tests '*ParsersBundleTest' checkParsersBundle -PparsersVersion=1797365500
```

Lire les résultats XML de `build/test-results/test`. La présence d’un identifiant garantit uniquement sa disponibilité dans le registre. Les tests réseau facultatifs exigent une autorisation adaptée. Le test `YOMEA_LIVE_PEPPER=1` utilise les deux premiers épisodes français de [Pepper&Carrot, par David Revoy](https://www.peppercarrot.com/fr/), sous licence CC BY 4.0.

## Maintenir une source

Conserver les identifiants historiques et tester les anciens liens. Ne jamais contourner les restrictions du fournisseur. Vérifier les pages manquantes et isoler les preuves de téléchargement des tests de métadonnées. Les clés privées de signature restent hors du dépôt. Voir le [format des bundles](docs/BUNDLE.md).

Dérivé de [Kotatsu Redo Parsers](https://github.com/Kotatsu-Redo/kotatsu-parsers-redo). [Licence GPL-3.0](LICENSE) · [Document d’origine](README-UPSTREAM.md) · [Contributions](CONTRIBUTING.md).
