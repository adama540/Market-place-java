package sn.isep.marche.dao;

import sn.isep.marche.modele.LigneReleve;
import sn.isep.marche.modele.OffreAlerte;
import sn.isep.marche.modele.StatutSousCommande;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class StatistiqueDaoJdbc implements StatistiqueDao {
    private static final String STATUTS_VENDUS = "('PAYEE','EN_PREPARATION','EXPEDIEE','LIVREE')";

    @Override
    public List<LigneReleve> lignesReleve(Connection c, long boutiqueId, LocalDate du, LocalDate au) throws SQLException {
        String sql = "SELECT cmd.date_creation, cmd.id AS commande_id, p.nom, lc.quantite, "
                + "lc.prix_unitaire * lc.quantite AS brut, lc.commission "
                + "FROM ligne_commande lc JOIN sous_commande sc ON sc.id = lc.sous_commande_id "
                + "JOIN commande cmd ON cmd.id = sc.commande_id JOIN offre o ON o.id = lc.offre_id JOIN produit p ON p.id = o.produit_id "
                + "WHERE sc.boutique_id = ? AND sc.statut IN " + STATUTS_VENDUS
                + " AND cmd.date_creation >= ? AND cmd.date_creation < ? ORDER BY cmd.date_creation, lc.id LIMIT 5000";
        List<LigneReleve> lignes = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            periode(ps, 2, du, au);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next())
                    lignes.add(new LigneReleve(rs.getTimestamp("date_creation").toLocalDateTime(), rs.getLong("commande_id"),
                            rs.getString("nom"), rs.getInt("quantite"), rs.getBigDecimal("brut"), rs.getBigDecimal("commission")));
            }
        }
        return lignes;
    }

    @Override
    public BigDecimal chiffreAffaires(Connection c, long boutiqueId, LocalDate du, LocalDate au) throws SQLException {
        String sql = "SELECT COALESCE(SUM(lc.prix_unitaire * lc.quantite), 0) FROM ligne_commande lc "
                + "JOIN sous_commande sc ON sc.id = lc.sous_commande_id JOIN commande cmd ON cmd.id = sc.commande_id "
                + "WHERE sc.boutique_id = ? AND sc.statut IN " + STATUTS_VENDUS
                + " AND cmd.date_creation >= ? AND cmd.date_creation < ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            periode(ps, 2, du, au);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getBigDecimal(1); }
        }
    }

    @Override
    public BigDecimal commissionsPercues(Connection c, LocalDate du, LocalDate au) throws SQLException {
        String sql = "SELECT COALESCE(SUM(lc.commission), 0) FROM ligne_commande lc "
                + "JOIN sous_commande sc ON sc.id = lc.sous_commande_id JOIN commande cmd ON cmd.id = sc.commande_id "
                + "WHERE sc.statut IN " + STATUTS_VENDUS + " AND cmd.date_creation >= ? AND cmd.date_creation < ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            periode(ps, 1, du, au);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getBigDecimal(1); }
        }
    }

    @Override
    public int compterSousCommandes(Connection c, long boutiqueId, StatutSousCommande statut) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM sous_commande WHERE boutique_id = ? AND statut = ?")) {
            ps.setLong(1, boutiqueId);
            ps.setString(2, statut.name());
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        }
    }

    @Override
    public List<OffreAlerte> offresSousSeuil(Connection c, long boutiqueId) throws SQLException {
        String sql = "SELECT o.id, p.nom, o.stock_physique - o.stock_reserve AS dispo, o.seuil_alerte FROM offre o "
                + "JOIN produit p ON p.id = o.produit_id WHERE o.boutique_id = ? AND o.active = TRUE "
                + "AND o.stock_physique - o.stock_reserve <= o.seuil_alerte ORDER BY dispo, o.id LIMIT 100";
        List<OffreAlerte> liste = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) liste.add(new OffreAlerte(rs.getLong(1), rs.getString(2), rs.getInt(3), rs.getInt(4)));
            }
        }
        return liste;
    }

    /** `du` inclus, `au` inclus : on compare à la veille du lendemain. */
    private static void periode(PreparedStatement ps, int index, LocalDate du, LocalDate au) throws SQLException {
        ps.setTimestamp(index, Timestamp.valueOf(du.atStartOfDay()));
        ps.setTimestamp(index + 1, Timestamp.valueOf(au.plusDays(1).atStartOfDay()));
    }
}
