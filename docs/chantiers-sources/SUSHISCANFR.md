# SushiScan.fr (SUSHISCANFR) — sushiscan.fr

## Faits
- Certificat expiré le 21 novembre 2026. Fonction de consentement temporaire (30 min, requêtes anonymes) ajoutée par le mainteneur ; acceptée.
- Catalogue OK (9 titres) ; fiche : HTTP 504 du site ; consentement révoqué par l'app à la première IOException.

## Cause
Site mal maintenu (certificat, serveur surchargé).

## Options
Ne pas désactiver la vérification TLS. Arbitrer la révocation sur 5xx et délai dépassé (0.2.8). Réessayer quand le site est stable.
