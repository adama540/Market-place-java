package sn.isep.marche.dao;

import sn.isep.marche.modele.Avis;
import sn.isep.marche.modele.StatutSousCommande;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface AvisDao {
    /** Ce qu'il faut savoir d'une ligne de commande pour autoriser un avis (RG-14). */
    record ContexteLigne(long ligneId, long offreId, long clientId, StatutSousCommande statutSousCommande) {}

    long inserer(Connection c, Avis a) throws SQLException;
    Optional<ContexteLigne> trouverContexteLigne(Connection c, long ligneCommandeId) throws SQLException;
    List<Avis> listerParOffre(Connection c, long offreId, int limite, int decalage) throws SQLException;
    /** Note moyenne de l'offre (vide s'il n'y a aucun avis). */
    Optional<Double> noteMoyenne(Connection c, long offreId) throws SQLException;
}
