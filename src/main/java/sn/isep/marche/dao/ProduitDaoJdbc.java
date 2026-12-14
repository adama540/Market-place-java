package sn.isep.marche.dao;

import sn.isep.marche.modele.Produit;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class ProduitDaoJdbc implements ProduitDao {

    @Override
    public long inserer(Connection c, Produit p) throws SQLException {
        long id;
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO produit (nom, description, marque, categorie_id) VALUES (?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, p.getNom());
            ps.setString(2, p.getDescription());
            ps.setString(3, p.getMarque());
            ps.setLong(4, p.getCategorieId());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); id = rs.getLong(1); }
        }
        if (!p.getAttributs().isEmpty()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (?,?,?)")) {
                for (Map.Entry<String, String> a : p.getAttributs().entrySet()) {
                    ps.setLong(1, id);
                    ps.setString(2, a.getKey());
                    ps.setString(3, a.getValue());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }
        return id;
    }

    @Override
    public List<Produit> rechercherParNom(Connection c, String texte, int limite) throws SQLException {
        List<Produit> liste = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, nom, marque, categorie_id FROM produit WHERE nom LIKE ? ORDER BY nom LIMIT ?")) {
            ps.setString(1, "%" + texte + "%");
            ps.setInt(2, limite);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Produit p = new Produit();
                    p.setId(rs.getLong(1));
                    p.setNom(rs.getString(2));
                    p.setMarque(rs.getString(3));
                    p.setCategorieId(rs.getLong(4));
                    liste.add(p);
                }
            }
        }
        return liste;
    }

    @Override
    public Optional<Produit> trouverParId(Connection c, long id) throws SQLException {
        Produit p = null;
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, nom, description, marque, categorie_id FROM produit WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    p = new Produit();
                    p.setId(rs.getLong("id"));
                    p.setNom(rs.getString("nom"));
                    p.setDescription(rs.getString("description"));
                    p.setMarque(rs.getString("marque"));
                    p.setCategorieId(rs.getLong("categorie_id"));
                }
            }
        }
        if (p == null) return Optional.empty();
        try (PreparedStatement ps = c.prepareStatement("SELECT nom, valeur FROM attribut_produit WHERE produit_id = ? ORDER BY id")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) p.getAttributs().put(rs.getString("nom"), rs.getString("valeur"));
            }
        }
        return Optional.of(p);
    }
}
