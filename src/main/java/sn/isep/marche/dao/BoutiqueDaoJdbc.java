package sn.isep.marche.dao;

import sn.isep.marche.modele.Boutique;
import sn.isep.marche.modele.StatutBoutique;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class BoutiqueDaoJdbc implements BoutiqueDao {
    private static final String COLS = "id, proprietaire_id, nom, description, reversement, statut, taux_commission";

    @Override
    public long inserer(Connection c, Boutique b) throws SQLException {
        String sql = "INSERT INTO boutique (proprietaire_id, nom, description, reversement, statut, taux_commission) VALUES (?,?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, b.getProprietaireId());
            ps.setString(2, b.getNom());
            ps.setString(3, b.getDescription());
            ps.setString(4, b.getReversement());
            ps.setString(5, b.getStatut().name());
            ps.setBigDecimal(6, b.getTauxCommission());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); return rs.getLong(1); }
        }
    }

    @Override
    public Optional<Boutique> trouverParId(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM boutique WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(mapper(rs)) : Optional.empty(); }
        }
    }

    @Override
    public Optional<Boutique> trouverParProprietaire(Connection c, long utilisateurId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM boutique WHERE proprietaire_id = ? ORDER BY id LIMIT 1")) {
            ps.setLong(1, utilisateurId);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(mapper(rs)) : Optional.empty(); }
        }
    }

    @Override
    public List<Boutique> listerParStatut(Connection c, StatutBoutique statut) throws SQLException {
        List<Boutique> liste = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM boutique WHERE statut = ? ORDER BY id")) {
            ps.setString(1, statut.name());
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) liste.add(mapper(rs)); }
        }
        return liste;
    }

    @Override
    public void changerStatut(Connection c, long id, StatutBoutique statut) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE boutique SET statut = ? WHERE id = ?")) {
            ps.setString(1, statut.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    @Override
    public void changerTaux(Connection c, long id, BigDecimal taux) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE boutique SET taux_commission = ? WHERE id = ?")) {
            ps.setBigDecimal(1, taux);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    @Override
    public int desactiverOffres(Connection c, long boutiqueId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE offre SET active = FALSE, version = version + 1 WHERE boutique_id = ? AND active = TRUE")) {
            ps.setLong(1, boutiqueId);
            return ps.executeUpdate();
        }
    }

    private static Boutique mapper(ResultSet rs) throws SQLException {
        Boutique b = new Boutique();
        b.setId(rs.getLong("id"));
        b.setProprietaireId(rs.getLong("proprietaire_id"));
        b.setNom(rs.getString("nom"));
        b.setDescription(rs.getString("description"));
        b.setReversement(rs.getString("reversement"));
        b.setStatut(StatutBoutique.valueOf(rs.getString("statut")));
        b.setTauxCommission(rs.getBigDecimal("taux_commission"));
        return b;
    }
}
