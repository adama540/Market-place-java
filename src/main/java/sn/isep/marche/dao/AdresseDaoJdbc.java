package sn.isep.marche.dao;

import sn.isep.marche.modele.Adresse;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AdresseDaoJdbc implements AdresseDao {
    private static final String COLS = "id, utilisateur_id, ligne, ville, telephone, par_defaut";

    @Override
    public long inserer(Connection c, Adresse a) throws SQLException {
        if (a.isParDefaut()) {
            try (PreparedStatement ps = c.prepareStatement("UPDATE adresse SET par_defaut = FALSE WHERE utilisateur_id = ?")) {
                ps.setLong(1, a.getUtilisateurId());
                ps.executeUpdate();
            }
        }
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO adresse (utilisateur_id, ligne, ville, telephone, par_defaut) VALUES (?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, a.getUtilisateurId());
            ps.setString(2, a.getLigne());
            ps.setString(3, a.getVille());
            ps.setString(4, a.getTelephone());
            ps.setBoolean(5, a.isParDefaut());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); return rs.getLong(1); }
        }
    }

    @Override
    public Optional<Adresse> trouverParId(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM adresse WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(mapper(rs)) : Optional.empty(); }
        }
    }

    @Override
    public List<Adresse> listerParUtilisateur(Connection c, long utilisateurId) throws SQLException {
        List<Adresse> liste = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM adresse WHERE utilisateur_id = ? ORDER BY par_defaut DESC, id")) {
            ps.setLong(1, utilisateurId);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) liste.add(mapper(rs)); }
        }
        return liste;
    }

    private static Adresse mapper(ResultSet rs) throws SQLException {
        Adresse a = new Adresse();
        a.setId(rs.getLong("id"));
        a.setUtilisateurId(rs.getLong("utilisateur_id"));
        a.setLigne(rs.getString("ligne"));
        a.setVille(rs.getString("ville"));
        a.setTelephone(rs.getString("telephone"));
        a.setParDefaut(rs.getBoolean("par_defaut"));
        return a;
    }
}
