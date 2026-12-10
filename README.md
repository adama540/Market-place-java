# Place de marché multi-vendeurs
Prérequis : JDK 17+, Maven 3.9+, MySQL 8.
1. `mysql -u root -p < sql/schema.sql` puis `sql/data.sql`
2. Adapter `src/main/resources/config.properties`
3. `mvn clean compile` · `mvn test` · `mvn package` · `mvn exec:java`
Répartition du travail : à compléter.
