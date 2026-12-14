package sn.isep.marche.service;

import sn.isep.marche.dao.OffreDao;
import sn.isep.marche.modele.MetierException;
import sn.isep.marche.modele.Offre;
import sn.isep.marche.modele.StockInsuffisantException;
import sn.isep.marche.modele.TypeMouvement;
import sn.isep.marche.util.ConnectionPool;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Logger;

/**
 * Gestion des stocks par vendeur : EF-13, EF-14, EF-15 ; règles RG-03, RG-04, RG-07.
 * Chaque opération est une transaction JDBC explicite (setAutoCommit(false), commit, rollback).
 * Anti-survente : un UPDATE conditionnel atomique (stock_physique - stock_reserve >= q) ;
 * MySQL pose un verrou de ligne, deux clients ne peuvent donc pas obtenir la dernière unité.
 */
public class StockService {
    private static final Logger LOG = Logger.getLogger(StockService.class.getName());

    private final ConnectionPool pool;
    private final OffreDao dao;

    public StockService(ConnectionPool pool, OffreDao dao) {
        this.pool = pool;
        this.dao = dao;
    }

    /** Réserve du stock à la création de la commande (EF-14). */
    public void reserver(long offreId, int quantite) {
        exiger(quantite > 0, "La quantité doit être strictement positive");
        transaction(c -> {
            if (!dao.reserverStock(c, offreId, quantite)) {
                Offre o = dao.trouverParId(c, offreId)
                        .orElseThrow(() -> new MetierException("Offre introuvable : " + offreId));
                if (!o.isActive()) throw new MetierException("Cette offre n'est plus disponible");
                throw new StockInsuffisantException(offreId, quantite, o.stockDisponible());
            }
            dao.ajouterMouvement(c, offreId, TypeMouvement.RESERVATION, quantite);
        });
    }

    /** Libère le stock réservé (annulation, expiration à 15 min - RG-06). */
    public void liberer(long offreId, int quantite) {
        exiger(quantite > 0, "La quantité doit être strictement positive");
        transaction(c -> {
            if (!dao.libererStock(c, offreId, quantite))
                throw new MetierException("Libération impossible : stock réservé insuffisant");
            dao.ajouterMouvement(c, offreId, TypeMouvement.LIBERATION, quantite);
        });
    }

    /** Décrément définitif au paiement (EF-14). */
    public void confirmerSortie(long offreId, int quantite) {
        exiger(quantite > 0, "La quantité doit être strictement positive");
        transaction(c -> {
            if (!dao.confirmerSortie(c, offreId, quantite))
                throw new MetierException("Sortie impossible : stock réservé insuffisant");
            dao.ajouterMouvement(c, offreId, TypeMouvement.SORTIE, quantite);
        });
        verifierAlerte(offreId);
    }

    /** Ajustement manuel par le vendeur (entrée ou correction) - jamais sous le stock réservé (RG-03). */
    public void ajuster(long offreId, int delta) {
        exiger(delta != 0, "L'ajustement ne peut pas être nul");
        transaction(c -> {
            if (!dao.ajusterPhysique(c, offreId, delta))
                throw new MetierException("Ajustement refusé : le stock physique ne peut pas passer sous le stock réservé");
            dao.ajouterMouvement(c, offreId, delta > 0 ? TypeMouvement.ENTREE : TypeMouvement.AJUSTEMENT, Math.abs(delta));
        });
        verifierAlerte(offreId);
    }

    public Offre consulter(long offreId) {
        try (Connection c = pool.emprunter()) {
            return dao.trouverParId(c, offreId).orElseThrow(() -> new MetierException("Offre introuvable : " + offreId));
        } catch (SQLException e) {
            throw new MetierException("Erreur d'accès aux données", e);
        }
    }

    /** EF-15 : trace lorsque le stock passe sous le seuil d'alerte. */
    private void verifierAlerte(long offreId) {
        Offre o = consulter(offreId);
        if (o.sousSeuilAlerte())
            LOG.warning("ALERTE STOCK offre " + offreId + " : disponible " + o.stockDisponible()
                    + " <= seuil " + o.getSeuilAlerte());
    }

    // ---- transaction JDBC explicite ----
    @FunctionalInterface
    private interface Travail { void executer(Connection c) throws SQLException; }

    private void transaction(Travail travail) {
        try (Connection c = pool.emprunter()) {
            c.setAutoCommit(false);
            try {
                travail.executer(c);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new MetierException("Erreur d'accès aux données : " + e.getMessage(), e);
        }
    }

    private static void exiger(boolean condition, String message) {
        if (!condition) throw new MetierException(message);
    }
}
