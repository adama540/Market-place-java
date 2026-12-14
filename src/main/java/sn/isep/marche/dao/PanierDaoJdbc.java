package sn.isep.marche.dao;

import sn.isep.marche.modele.LignePanier;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class PanierDaoJdbc implements PanierDao {

    @Override
    public long obtenirOuCreer(Connection c, long clientId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT IGNORE INTO panier (client_id) VALUES (?)")) {
            ps.setLong(1, clientId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = c.prepareStatement("SELECT id FROM panier WHERE client_id = ?")) {
            ps.setLong(1, clientId);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getLong(1); }
        }
    }

    @Override
    public List<LignePanier> lignes(Connection c, long panierId) throws SQLException {
        String sql = "SELECT lp.offre_id, lp.quantite, o.prix, o.boutique_id, b.nom AS boutique_nom, p.nom AS produit_nom, "
                + "p.categorie_id, o.stock_physique - o.stock_reserve AS dispo, o.active "
                + "FROM ligne_panier lp JOIN offre o ON o.id = lp.offre_id JOIN boutique b ON b.id = o.boutique_id "
                + "JOIN produit p ON p.id = o.produit_id WHERE lp.panier_id = ? ORDER BY lp.offre_id";
        List<LignePanier> liste = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, panierId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    liste.add(new LignePanier(rs.getLong("offre_id"), rs.getInt("quantite"), rs.getBigDecimal("prix"),
                            rs.getLong("boutique_id"), rs.getString("boutique_nom"), rs.getString("produit_nom"),
                            rs.getLong("categorie_id"), rs.getInt("dispo"), rs.getBoolean("active")));
                }
            }
        }
        return liste;
    }

    @Override
    public int quantiteDansPanier(Connection c, long panierId, long offreId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT quantite FROM ligne_panier WHERE panier_id = ? AND offre_id = ?")) {
            ps.setLong(1, panierId);
            ps.setLong(2, offreId);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getInt(1) : 0; }
        }
    }

    @Override
    public void definirQuantite(Connection c, long panierId, long offreId, int quantite) throws SQLException {
        String sql = "INSERT INTO ligne_panier (panier_id, offre_id, quantite) VALUES (?,?,?) ON DUPLICATE KEY UPDATE quantite = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, panierId);
            ps.setLong(2, offreId);
            ps.setInt(3, quantite);
            ps.setInt(4, quantite);
            ps.executeUpdate();
        }
    }

    @Override
    public void retirer(Connection c, long panierId, long offreId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM ligne_panier WHERE panier_id = ? AND offre_id = ?")) {
            ps.setLong(1, panierId);
            ps.setLong(2, offreId);
            ps.executeUpdate();
        }
    }

    @Override
    public void vider(Connection c, long panierId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM ligne_panier WHERE panier_id = ?")) {
            ps.setLong(1, panierId);
            ps.executeUpdate();
        }
    }
}
