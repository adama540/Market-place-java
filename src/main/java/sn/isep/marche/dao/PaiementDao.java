package sn.isep.marche.dao;

import sn.isep.marche.modele.Paiement;
import sn.isep.marche.modele.StatutPaiement;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

public interface PaiementDao {
    long inserer(Connection c, Paiement p) throws SQLException;
    Optional<Paiement> trouverParTransaction(Connection c, String idTransaction) throws SQLException;
    Optional<Paiement> trouverReussiParCommande(Connection c, long commandeId) throws SQLException;
    void changerStatut(Connection c, long paiementId, StatutPaiement statut) throws SQLException;
}
