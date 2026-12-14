package sn.isep.marche.dao;

import sn.isep.marche.modele.Expedition;
import sn.isep.marche.modele.StatutSuivi;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface ExpeditionDao {
    long inserer(Connection c, Expedition e) throws SQLException;
    void ajouterEvenement(Connection c, long expeditionId, StatutSuivi statut) throws SQLException;
    Optional<Expedition> trouverParSousCommande(Connection c, long sousCommandeId) throws SQLException;
    Optional<Expedition> trouverParNumero(Connection c, String numeroSuivi) throws SQLException;
    /** Numéros de suivi des colis dont le dernier événement est EXPEDIEE ou EN_TRANSIT. */
    List<String> numerosEnCours(Connection c, int limite) throws SQLException;
}
