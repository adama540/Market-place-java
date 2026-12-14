package sn.isep.marche.dao;

import sn.isep.marche.modele.Destinataire;
import sn.isep.marche.modele.LigneDoc;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Données nécessaires aux documents imprimés (libellés des produits et des boutiques, destinataire). */
public interface DocumentDao {
    List<LigneDoc> lignes(Connection c, long commandeId) throws SQLException;
    Optional<Destinataire> destinataire(Connection c, long commandeId) throws SQLException;
}
