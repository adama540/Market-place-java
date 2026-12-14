# Place de marché multi-vendeurs — Java desktop (Swing) / MySQL

Projet en binôme — ISEP Amadou Trawaré, Diamniadio. Java 17, JDBC, MySQL 8, Maven, Swing, JUnit 5.

## Prérequis
JDK 17+, Maven 3.9+, MySQL 8 (XAMPP convient).

## Installation
1. Créer la base et son jeu de démonstration :
   ```
   mysql -u root -p < sql/schema.sql
   mysql -u root -p < sql/data.sql
   ```
2. Adapter `src/main/resources/config.properties` (`db.url`, `db.user`, `db.password`). Un fichier `config.properties`
   placé à côté du JAR (ou du dossier de lancement) a priorité : utile au déploiement.
3. Commandes Maven :
   ```
   mvn clean compile
   mvn test            # les tests d'intégration sont ignorés si MySQL est injoignable
   mvn package         # JAR exécutable (maven-shade-plugin) : java -jar target/place-de-marche-1.0.jar
   mvn exec:java       # lance l'application Swing
   ```

## Comptes de test (data.sql)
| Rôle | E-mail | Mot de passe |
|---|---|---|
| Administrateur | admin@marche.sn | Admin1234! |
| Vendeur (Boutique Teranga) | vendeur1@marche.sn | Vendeur1234! |
| Vendeur (Atelier Sahel) | vendeur2@marche.sn | Vendeur1234! |
| Client | client@marche.sn | Client1234! |
| Client | client2@marche.sn | Client1234! |

## Architecture (packages)
`modele` (POJO, énumérations, règles pures) → `dao` (interfaces + JDBC, PreparedStatement) → `service` (règles de
gestion, transactions JDBC explicites, contrôle des rôles) → `ui` (Swing, impression). `util` : configuration, pool de
connexions, cache, hachage PBKDF2, formats. `perf` : peuplement, injecteur de charge, EXPLAIN (outils de mesure).

## Mesures de performance (module 7)
```
# 1. peupler (50 vendeurs, 20 000 produits, 50 000 offres, 10 000 commandes)
mvn exec:java -Dexec.mainClass=sn.isep.marche.perf.Peuplement
# 2. campagne AVANT optimisation
mysql -u root -p < sql/perf_sans_index.sql
mvn exec:java -Dexec.mainClass=sn.isep.marche.perf.InjecteurCharge \
  -Dexec.args="--label=avant --duree=300 --threads=100" -Dpool.actif=false -Dcache.actif=false -Drecherche.fulltext=false
# 3. campagne APRÈS optimisation
mysql -u root -p < sql/perf_avec_index.sql
mvn exec:java -Dexec.mainClass=sn.isep.marche.perf.InjecteurCharge \
  -Dexec.args="--label=apres --duree=300 --threads=100" -Dpool.taille=50
# 4. plans EXPLAIN et pagination
mvn exec:java -Dexec.mainClass=sn.isep.marche.perf.ExplainRapport
mvn exec:java -Dexec.mainClass=sn.isep.marche.perf.ComparaisonPagination
```
Résultats dans `docs/perf-avant.csv`, `docs/perf-apres.csv`, `docs/explain.txt`. Relancez `Peuplement` sur une base
neuve entre deux campagnes pour des conditions comparables (les commandes de la charge consomment du stock).


