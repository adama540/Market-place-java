package sn.isep.marche.dao;

import sn.isep.marche.modele.Commande;
import sn.isep.marche.modele.SousCommande;
import sn.isep.marche.modele.StatutCommande;
import sn.isep.marche.modele.StatutSousCommande;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface CommandeDao {
    /** Insère la commande, ses sous-commandes et leurs lignes ; renseigne les identifiants générés. */
    long inserer(Connection c, Commande commande) throws SQLException;
    /** Commande complète (sous-commandes et lignes) en 3 requêtes. */
    Optional<Commande> trouverParId(Connection c, long id) throws SQLException;
    /** Idem avec SELECT ... FOR UPDATE sur la commande (sérialise paiement, annulation, expiration). */
    Optional<Commande> trouverParIdPourMiseAJour(Connection c, long id) throws SQLException;
    Optional<SousCommande> trouverSousCommande(Connection c, long id) throws SQLException;
    List<Commande> listerParClient(Connection c, long clientId, int limite, int decalage) throws SQLException;
    List<SousCommande> listerSousCommandesBoutique(Connection c, long boutiqueId, int limite, int decalage) throws SQLException;
    void changerStatut(Connection c, long commandeId, StatutCommande statut) throws SQLException;
    void changerStatutSousCommande(Connection c, long sousCommandeId, StatutSousCommande statut) throws SQLException;
    /** RG-06 : commandes EN_ATTENTE créées il y a plus de `minutes` minutes (horloge MySQL). */
    List<Long> trouverIdsExpires(Connection c, int minutes, int limite) throws SQLException;
}
