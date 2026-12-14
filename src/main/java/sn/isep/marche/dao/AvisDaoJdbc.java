package sn.isep.marche.dao;

import sn.isep.marche.modele.Avis;
import sn.isep.marche.modele.StatutSousCommande;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AvisDaoJdbc implements AvisDao {

    @Override
    public long inserer(Connection c, Avis a) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO avis (ligne_commande_id, offre_id, client_id, note, commentaire) VALUES (?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, a.getLigneCommandeId());
            ps.setLong(2, a.getOffreId());
            ps.setLong(3, a.getClientId());
            ps.setInt(4, a.getNote());
            ps.setString(5, a.getCommentaire());
            ps.executeUpdate();
            long id;
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); id = rs.getLong(1); }
            try (PreparedStatement maj = c.prepareStatement(
                    "UPDATE offre SET note_moyenne = (SELECT AVG(note) FROM avis WHERE offre_id = ?) WHERE id = ?")) {
                maj.setLong(1, a.getOffreId());
                maj.setLong(2, a.getOffreId());
                maj.executeUpdate();
            }
            return id;
        }
    }

    @Override
    public Optional<ContexteLigne> trouverContexteLigne(Connection c, long ligneCommandeId) throws SQLException {
        String sql = "SELECT lc.id, lc.offre_id, cmd.client_id, sc.statut FROM ligne_commande lc "
                + "JOIN sous_commande sc ON sc.id = lc.sous_commande_id JOIN commande cmd ON cmd.id = sc.commande_id WHERE lc.id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, ligneCommandeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next()
                        ? Optional.of(new ContexteLigne(rs.getLong("id"), rs.getLong("offre_id"), rs.getLong("client_id"),
                                StatutSousCommande.valueOf(rs.getString("statut"))))
                        : Optional.empty();
            }
        }
    }

    @Override
    public List<Avis> listerParOffre(Connection c, long offreId, int limite, int decalage) throws SQLException {
        List<Avis> liste = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT id, ligne_commande_id, offre_id, client_id, note, commentaire, date_avis "
                + "FROM avis WHERE offre_id = ? ORDER BY id DESC LIMIT ? OFFSET ?")) {
            ps.setLong(1, offreId);
            ps.setInt(2, limite);
            ps.setInt(3, decalage);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Avis a = new Avis();
                    a.setId(rs.getLong("id"));
                    a.setLigneCommandeId(rs.getLong("ligne_commande_id"));
                    a.setOffreId(rs.getLong("offre_id"));
                    a.setClientId(rs.getLong("client_id"));
                    a.setNote(rs.getInt("note"));
                    a.setCommentaire(rs.getString("commentaire"));
                    a.setDate(rs.getTimestamp("date_avis").toLocalDateTime());
                    liste.add(a);
                }
            }
        }
        return liste;
    }

    @Override
    public Optional<Double> noteMoyenne(Connection c, long offreId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT AVG(note) FROM avis WHERE offre_id = ?")) {
            ps.setLong(1, offreId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                double m = rs.getDouble(1);
                return rs.wasNull() ? Optional.empty() : Optional.of(m);
            }
        }
    }
}
