package sn.isep.marche.dao;

import sn.isep.marche.modele.Boutique;
import sn.isep.marche.modele.StatutBoutique;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class BoutiqueDaoJdbc implements BoutiqueDao {

    private static final String COLS =
            "id, proprietaire_id, nom, description, reversement, statut, taux_commission, date_creation";

    @Override
    public long inserer(Connection c, Boutique b) throws SQLException {
        String sql = """
                INSERT INTO boutique (proprietaire_id, nom, description, reversement, statut, taux_commission)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (b.getVendeurId() != null) {
                ps.setLong(1, b.getVendeurId());
            } else {
                ps.setNull(1, Types.BIGINT);
            }
            ps.setString(2, b.getNom());
            ps.setString(3, b.getDescription());
            ps.setString(4, b.getCoordonneesReversement());
            ps.setString(5, b.getStatut().name());
            if (b.getTauxCommission() != null) {
                ps.setBigDecimal(6, b.getTauxCommission());
            } else {
                ps.setNull(6, Types.DECIMAL);
            }

            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    long idGenere = rs.getLong(1);
                    b.setId(idGenere);
                    return idGenere;
                }
            }
        }
        throw new SQLException("Échec de récupération de l'identifiant généré pour la boutique.");
    }

    @Override
    public Optional<Boutique> trouverParId(Connection c, long id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM boutique WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<Boutique> trouverParProprietaire(Connection c, long utilisateurId) throws SQLException {
        String sql = "SELECT " + COLS + " FROM boutique WHERE proprietaire_id = ? ORDER BY id LIMIT 1";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, utilisateurId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Boutique> listerParStatut(Connection c, StatutBoutique statut) throws SQLException {
        String sql = "SELECT " + COLS + " FROM boutique WHERE statut = ? ORDER BY id";
        List<Boutique> liste = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    liste.add(mapper(rs));
                }
            }
        }
        return liste;
    }

    @Override
    public void changerStatut(Connection c, long id, StatutBoutique statut) throws SQLException {
        String sql = "UPDATE boutique SET statut = ? WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    @Override
    public void changerTaux(Connection c, long id, BigDecimal taux) throws SQLException {
        String sql = "UPDATE boutique SET taux_commission = ? WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            if (taux != null) {
                ps.setBigDecimal(1, taux);
            } else {
                ps.setNull(1, Types.DECIMAL);
            }
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    @Override
    public int desactiverOffres(Connection c, long boutiqueId) throws SQLException {
        String sql = """
                UPDATE offre
                SET active = FALSE, version = version + 1
                WHERE boutique_id = ? AND active = TRUE
                """;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            return ps.executeUpdate();
        }
    }

    private static Boutique mapper(ResultSet rs) throws SQLException {
        Boutique b = new Boutique();
        b.setId(rs.getLong("id"));

        long propId = rs.getLong("proprietaire_id");
        if (!rs.wasNull()) {
            b.setVendeurId(propId);
        }

        b.setNom(rs.getString("nom"));
        b.setDescription(rs.getString("description"));
        b.setCoordonneesReversement(rs.getString("reversement"));

        String statutStr = rs.getString("statut");
        if (statutStr != null) {
            b.setStatut(StatutBoutique.valueOf(statutStr));
        }

        b.setTauxCommission(rs.getBigDecimal("taux_commission"));

        Timestamp ts = rs.getTimestamp("date_creation");
        if (ts != null) {
            b.setDateCreation(ts.toLocalDateTime());
        }

        return b;
    }
}