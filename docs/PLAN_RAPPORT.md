# Plan du rapport (15 à 25 pages) et correspondance classes ↔ exigences

## Plan imposé
1. Introduction : contexte, problématique, objectifs.
2. Analyse : `usecases.puml`, description détaillée de « Passer une commande » et « Payer la commande » (acteur, préconditions, scénario nominal, scénarios alternatifs : stock insuffisant, paiement refusé, commande expirée, notification en double).
3. Conception : `classes.puml`, modèle relationnel (`sql/schema.sql`), architecture en couches. Choix objet → relationnel : énumérations → ENUM, associations plusieurs-à-plusieurs produit/vendeur → table `offre`, auto-association `categorie.parent_id`, compositions (Commande ◆— SousCommande ◆— LigneCommande ; Produit ◆— AttributProduit ; Offre ◆— MouvementStock ; Panier ◆— LignePanier ; Expedition ◆— EvenementSuivi : cycle de vie lié au parent, ON DELETE CASCADE).
4. Réalisation : transactions (`util/Tx`), concurrence (UPDATE conditionnel atomique, `SELECT … FOR UPDATE`, READ COMMITTED), pool (`util/ConnectionPool`), cache (`util/CacheTtl`, `CacheCatalogue`), captures d'écran commentées, documents imprimés (`ui/Imprimeur`), extraits de code.
5. Tests : stratégie, tableau RG → test, résultats `mvn test`.
6. Performance : protocole, tableaux avant/après (`docs/perf-*.csv`), plans EXPLAIN (`docs/explain.txt`), pagination OFFSET vs keyset.
7. Bilan : difficultés, répartition, améliorations.

## Classes ↔ exigences
| Classe / service | EF | RG |
|---|---|---|
| `AuthService`, `PasswordHasher`, `Session` | EF-01, EF-29 | RG-15 |
| `AdresseService` | EF-04 | |
| `BoutiqueService`, `Boutique` | EF-02, EF-03 | RG-01, RG-08 |
| `CatalogueService`, `Categorie`, `Produit` | EF-05, EF-06 | RG-08 |
| `OffreService`, `Offre` | EF-07, EF-08 | RG-01, RG-02, RG-15 |
| `StockService`, `OffreDaoJdbc` | EF-13, EF-14, EF-15 | RG-03, RG-07 |
| `RechercheService`, `RechercheDaoJdbc` | EF-09 à EF-12, EF-30 | |
| `PanierService` | EF-16 | RG-04 |
| `CommandeService`, `Commande`, `SousCommande`, `LigneCommande` | EF-17, EF-18, EF-19, EF-24 | RG-05, RG-06, RG-07, RG-11, RG-12, RG-13 |
| `Commission` | EF-22 | RG-08, RG-09 |
| `PaiementService`, `PasserellePaiement`, `PasserelleSimulee` | EF-20, EF-21, EF-24 | RG-10 |
| `ReleveService` | EF-23 | RG-15 |
| `LivraisonService`, `Transporteur`, `TransporteurSimule` | EF-25, EF-26, EF-27 | RG-12, RG-13 |
| `AvisService` | EF-28 | RG-14 |
| `TableauDeBordService` | EF-31 | |
| `DocumentService`, `ui/Imprimeur`, `ui/ApercuImpression` | EF-32, EF-33 | |

## Règle de gestion → test
RG-01 `ComptesEtCatalogueTest` · RG-02 `ComptesEtCatalogueTest` · RG-03 `ReglesMetierTest`, `StockServiceTest` · RG-04 `CommandeServiceTest`, `StockServiceTest` ·
RG-05 `CommandeServiceTest` · RG-06 `CommandeServiceTest` · RG-07 `StockServiceTest`, `CommandeServiceTest` (multi-thread) · RG-08 `ReglesMetierTest`, `CommandeServiceTest` ·
RG-09 `ReglesMetierTest`, `CommandeServiceTest` · RG-10 `CommandeServiceTest` · RG-11 `CommandeServiceTest`, `ReglesMetierTest` · RG-12 `ReglesMetierTest`, `LivraisonEtReleveTest` ·
RG-13 `ReglesMetierTest`, `CommandeServiceTest` · RG-14 `LivraisonEtReleveTest` · RG-15 `ComptesEtCatalogueTest`, `LivraisonEtReleveTest`.
