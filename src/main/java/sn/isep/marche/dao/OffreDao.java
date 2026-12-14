package sn.isep.marche.dao;

import sn.isep.marche.modele.LigneOffre;
import sn.isep.marche.modele.Offre;
import sn.isep.marche.modele.TypeMouvement;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Les méthodes reçoivent la Connection : la transaction est pilotée par la couche service. */
public interface OffreDao {
    long inserer(Connection c, Offre o) throws SQLException;
    Optional<Offre> trouverParId(Connection c, long id) throws SQLException;

    /** Réservation atomique : renvoie false si offre inactive ou stock disponible insuffisant (RG-03, RG-07). */
    boolean reserverStock(Connection c, long offreId, int q) throws SQLException;
    boolean libererStock(Connection c, long offreId, int q) throws SQLException;
    /** Décrément définitif au paiement : physique -= q et réservé -= q. */
    boolean confirmerSortie(Connection c, long offreId, int q) throws SQLException;
    /** Ajustement du stock physique (delta positif ou négatif) sans passer sous le réservé. */
    boolean ajusterPhysique(Connection c, long offreId, int delta) throws SQLException;

    List<LigneOffre> listerParBoutique(Connection c, long boutiqueId, int limite, int decalage) throws SQLException;

    /** EF-08 : active ou désactive une offre. */
    boolean changerActive(Connection c, long offreId, boolean active) throws SQLException;

    void ajouterMouvement(Connection c, long offreId, TypeMouvement type, int quantite) throws SQLException;
}
