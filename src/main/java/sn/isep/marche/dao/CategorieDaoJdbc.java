package sn.isep.marche.dao;

import sn.isep.marche.modele.Categorie;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CategorieDaoJdbc implements CategorieDao {
    private static final String COLS = "id, nom, parent_id, taux_commission";

    @Override
    public long inserer(Connection c, Categorie cat) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO categorie (nom, parent_id, taux_commission) VALUES (?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, cat.getNom());
            if (cat.getParentId() == null) ps.setNull(2, Types.BIGINT); else ps.setLong(2, cat.getParentId());
            ps.setBigDecimal(3, cat.getTauxCommission());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); return rs.getLong(1); }
        }
    }

    @Override
    public Optional<Categorie> trouverParId(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM categorie WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(mapper(rs)) : Optional.empty(); }
        }
    }

    @Override
    public List<Categorie> listerToutes(Connection c) throws SQLException {
        List<Categorie> liste = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM categorie ORDER BY nom");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) liste.add(mapper(rs));
        }
        return liste;
    }

    @Override
    public void changerTaux(Connection c, long id, BigDecimal taux) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE categorie SET taux_commission = ? WHERE id = ?")) {
            ps.setBigDecimal(1, taux);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    private static Categorie mapper(ResultSet rs) throws SQLException {
        Categorie cat = new Categorie();
        cat.setId(rs.getLong("id"));
        cat.setNom(rs.getString("nom"));
        long parent = rs.getLong("parent_id");
        cat.setParentId(rs.wasNull() ? null : parent);
        cat.setTauxCommission(rs.getBigDecimal("taux_commission"));
        return cat;
    }
}
