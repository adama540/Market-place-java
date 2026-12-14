package sn.isep.marche.dao;

import sn.isep.marche.modele.LigneReleve;
import sn.isep.marche.modele.OffreAlerte;
import sn.isep.marche.modele.StatutSousCommande;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Requêtes de relevé et de tableaux de bord. Période : `du` inclus, `au` inclus (jour entier). */
public interface StatistiqueDao {
    /** Lignes vendues (sous-commandes payées ou plus avancées, non annulées) d'une boutique sur la période. */
    List<LigneReleve> lignesReleve(Connection c, long boutiqueId, LocalDate du, LocalDate au) throws SQLException;
    BigDecimal chiffreAffaires(Connection c, long boutiqueId, LocalDate du, LocalDate au) throws SQLException;
    BigDecimal commissionsPercues(Connection c, LocalDate du, LocalDate au) throws SQLException;
    int compterSousCommandes(Connection c, long boutiqueId, StatutSousCommande statut) throws SQLException;
    List<OffreAlerte> offresSousSeuil(Connection c, long boutiqueId) throws SQLException;
}
