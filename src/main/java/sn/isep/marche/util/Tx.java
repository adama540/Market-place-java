package sn.isep.marche.util;

import sn.isep.marche.modele.MetierException;

import java.sql.Connection;
import java.sql.SQLException;

/** Transaction JDBC explicite : setAutoCommit(false), commit, rollback. */
public final class Tx {
    @FunctionalInterface
    public interface Travail<T> { T executer(Connection c) throws SQLException; }

    private Tx() {}

    public static <T> T executer(ConnectionPool pool, Travail<T> travail) {
        try (Connection c = pool.emprunter()) {
            c.setAutoCommit(false);
            try {
                T resultat = travail.executer(c);
                c.commit();
                return resultat;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new MetierException("Erreur d'accès aux données : " + e.getMessage(), e);
        }
    }

    /** Transaction qui modifie le catalogue : après le commit, les caches du catalogue sont invalidés. */
    public static <T> T modifierCatalogue(ConnectionPool pool, Travail<T> travail) {
        T resultat = executer(pool, travail);
        CacheCatalogue.invaliderTout();
        return resultat;
    }

    /** Lecture simple, sans transaction. */
    public static <T> T lire(ConnectionPool pool, Travail<T> travail) {
        try (Connection c = pool.emprunter()) {
            return travail.executer(c);
        } catch (SQLException e) {
            throw new MetierException("Erreur d'accès aux données : " + e.getMessage(), e);
        }
    }
}
