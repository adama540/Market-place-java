package sn.isep.marche.perf;

import sn.isep.marche.util.ConnectionPool;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.List;

/**
 * Affiche et enregistre (docs/explain.txt) les plans EXPLAIN des requêtes principales, pour justifier les index
 * dans le rapport. À lancer avant puis après sql/perf_avec_index.sql.
 */
public final class ExplainRapport {
    private ExplainRapport() {}

    private static final String[][] REQUETES = {
            {"Recherche plein texte (FULLTEXT)", "SELECT o.id, p.nom, o.prix FROM offre o JOIN produit p ON p.id = o.produit_id JOIN boutique b ON b.id = o.boutique_id "
                    + "WHERE o.active = TRUE AND b.statut = 'VALIDEE' AND MATCH(p.nom, p.description) AGAINST ('+robe* +rouge*' IN BOOLEAN MODE) ORDER BY o.id DESC LIMIT 20"},
            {"Recherche texte sans FULLTEXT (LIKE)", "SELECT o.id, p.nom, o.prix FROM offre o JOIN produit p ON p.id = o.produit_id JOIN boutique b ON b.id = o.boutique_id "
                    + "WHERE o.active = TRUE AND b.statut = 'VALIDEE' AND (p.nom LIKE '%robe%' OR p.description LIKE '%robe%') ORDER BY o.id DESC LIMIT 20"},
            {"Filtre prix + tri prix", "SELECT o.id, o.prix FROM offre o WHERE o.active = TRUE AND o.prix BETWEEN 10000 AND 30000 ORDER BY o.prix, o.id LIMIT 20"},
            {"Facette attribut (couleur)", "SELECT ap.valeur, COUNT(DISTINCT o.id) FROM offre o JOIN produit p ON p.id = o.produit_id "
                    + "JOIN attribut_produit ap ON ap.produit_id = p.id WHERE o.active = TRUE AND ap.nom = 'couleur' GROUP BY ap.valeur"},
            {"Pagination OFFSET profonde", "SELECT o.id, o.prix FROM offre o WHERE o.active = TRUE ORDER BY o.prix, o.id LIMIT 20 OFFSET 30000"},
            {"Pagination par curseur (keyset)", "SELECT o.id, o.prix FROM offre o WHERE o.active = TRUE AND (o.prix, o.id) > (50000, 25000) ORDER BY o.prix, o.id LIMIT 20"},
            {"Historique des commandes d'un client", "SELECT id, statut, total FROM commande WHERE client_id = 1 ORDER BY date_creation DESC LIMIT 20"},
            {"Sous-commandes à traiter d'un vendeur", "SELECT id, statut FROM sous_commande WHERE boutique_id = 1 AND statut = 'PAYEE'"},
            {"Commandes à expirer (RG-06)", "SELECT id FROM commande WHERE statut = 'EN_ATTENTE' AND date_creation < NOW() - INTERVAL 15 MINUTE"},
    };

    public static void main(String[] args) throws SQLException, IOException {
        StringBuilder sortie = new StringBuilder();
        try (Connection c = ConnectionPool.get().emprunter(); Statement st = c.createStatement()) {
            for (String[] r : REQUETES) {
                sortie.append("=== ").append(r[0]).append(" ===\n").append(r[1]).append('\n');
                try (ResultSet rs = st.executeQuery("EXPLAIN " + r[1])) {
                    ResultSetMetaData md = rs.getMetaData();
                    while (rs.next()) {
                        StringBuilder ligne = new StringBuilder("  ");
                        for (int i = 1; i <= md.getColumnCount(); i++) {
                            String col = md.getColumnLabel(i);
                            if (List.of("table", "type", "possible_keys", "key", "rows", "filtered", "Extra").contains(col))
                                ligne.append(col).append('=').append(rs.getString(i)).append("  ");
                        }
                        sortie.append(ligne).append('\n');
                    }
                } catch (SQLException e) {
                    sortie.append("  (plan indisponible : ").append(e.getMessage()).append(")\n");
                }
                sortie.append('\n');
            }
        }
        System.out.print(sortie);
        Files.createDirectories(Path.of("docs"));
        Files.writeString(Path.of("docs", "explain.txt"), sortie.toString());
    }

}
