package sn.isep.marche.dao;

import sn.isep.marche.modele.Boutique;
import sn.isep.marche.modele.StatutBoutique;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface BoutiqueDao {
    long inserer(Connection c, Boutique b) throws SQLException;
    Optional<Boutique> trouverParId(Connection c, long id) throws SQLException;
    Optional<Boutique> trouverParProprietaire(Connection c, long utilisateurId) throws SQLException;
    List<Boutique> listerParStatut(Connection c, StatutBoutique statut) throws SQLException;
    void changerStatut(Connection c, long id, StatutBoutique statut) throws SQLException;
    void changerTaux(Connection c, long id, BigDecimal taux) throws SQLException;
    /** RG-01 : désactive toutes les offres de la boutique ; renvoie le nombre d'offres touchées. */
    int desactiverOffres(Connection c, long boutiqueId) throws SQLException;
}
