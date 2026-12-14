package sn.isep.marche.perf;

import sn.isep.marche.util.ConnectionPool;

import java.math.BigDecimal;
import java.sql.*;

/** Compare LIMIT/OFFSET et pagination par curseur (keyset) sur la liste des offres triée par prix. */
public final class ComparaisonPagination {
    private ComparaisonPagination() {}

    public static void main(String[] args) throws SQLException {
        int pages = Options.entier(args, "page", 1500);        // page profonde : décalage = page x 20
        int repetitions = Options.entier(args, "repetitions", 200);
        try (Connection c = ConnectionPool.get().emprunter()) {
            long decalage = pages * 20L;
            BigDecimal prix = null;
            long id = 0;
            try (PreparedStatement ps = c.prepareStatement("SELECT prix, id FROM offre WHERE active = TRUE ORDER BY prix, id LIMIT 1 OFFSET ?")) {
                ps.setLong(1, decalage - 1);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new IllegalStateException("Pas assez d'offres pour la page " + pages);
                    prix = rs.getBigDecimal(1);
                    id = rs.getLong(2);
                }
            }
            double offset = mesurer(c, "SELECT id, prix FROM offre WHERE active = TRUE ORDER BY prix, id LIMIT 20 OFFSET ?", repetitions, decalage);
            double keyset = mesurer(c, "SELECT id, prix FROM offre WHERE active = TRUE AND (prix, id) > (?, ?) ORDER BY prix, id LIMIT 20", repetitions, prix, id);
            System.out.printf("Page %d (décalage %d) : LIMIT/OFFSET = %.2f ms ; curseur (keyset) = %.2f ms ; gain x%.1f%n",
                    pages, decalage, offset, keyset, offset / Math.max(keyset, 0.001));
        }
    }

    private static double mesurer(Connection c, String sql, int n, Object... params) throws SQLException {
        long total = 0;
        for (int i = 0; i < n; i++) {
            long debut = System.nanoTime();
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int p = 0; p < params.length; p++) ps.setObject(p + 1, params[p]);
                try (ResultSet rs = ps.executeQuery()) { while (rs.next()) { /* lecture complète de la page */ } }
            }
            total += System.nanoTime() - debut;
        }
        return total / (double) n / 1e6;
    }
}
