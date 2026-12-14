package sn.isep.marche.dao;

import sn.isep.marche.modele.LignePanier;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public interface PanierDao {
    long obtenirOuCreer(Connection c, long clientId) throws SQLException;
    /** Une seule requête avec jointures (pas de N+1). */
    List<LignePanier> lignes(Connection c, long panierId) throws SQLException;
    int quantiteDansPanier(Connection c, long panierId, long offreId) throws SQLException;
    void definirQuantite(Connection c, long panierId, long offreId, int quantite) throws SQLException;
    void retirer(Connection c, long panierId, long offreId) throws SQLException;
    void vider(Connection c, long panierId) throws SQLException;
}
