package sn.isep.marche.dao;

import sn.isep.marche.modele.EvenementSuivi;
import sn.isep.marche.modele.Expedition;
import sn.isep.marche.modele.StatutSuivi;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ExpeditionDaoJdbc implements ExpeditionDao {
    private static final String SEL = "SELECT id, sous_commande_id, transporteur, numero_suivi FROM expedition";

    @Override
    public long inserer(Connection c, Expedition e) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO expedition (sous_commande_id, transporteur, numero_suivi) VALUES (?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, e.getSousCommandeId());
            ps.setString(2, e.getTransporteur());
            ps.setString(3, e.getNumeroSuivi());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); e.setId(rs.getLong(1)); return e.getId(); }
        }
    }

    @Override
    public void ajouterEvenement(Connection c, long expeditionId, StatutSuivi statut) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO evenement_suivi (expedition_id, statut) VALUES (?,?)")) {
            ps.setLong(1, expeditionId);
            ps.setString(2, statut.name());
            ps.executeUpdate();
        }
    }

    @Override
    public Optional<Expedition> trouverParSousCommande(Connection c, long sousCommandeId) throws SQLException {
        return charger(c, SEL + " WHERE sous_commande_id = ?", sousCommandeId, null);
    }

    @Override
    public Optional<Expedition> trouverParNumero(Connection c, String numeroSuivi) throws SQLException {
        return charger(c, SEL + " WHERE numero_suivi = ?", null, numeroSuivi);
    }

    private Optional<Expedition> charger(Connection c, String sql, Long id, String texte) throws SQLException {
        Expedition e = null;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            if (id != null) ps.setLong(1, id); else ps.setString(1, texte);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    e = new Expedition();
                    e.setId(rs.getLong("id"));
                    e.setSousCommandeId(rs.getLong("sous_commande_id"));
                    e.setTransporteur(rs.getString("transporteur"));
                    e.setNumeroSuivi(rs.getString("numero_suivi"));
                }
            }
        }
        if (e == null) return Optional.empty();
        try (PreparedStatement ps = c.prepareStatement("SELECT statut, date_evt FROM evenement_suivi WHERE expedition_id = ? ORDER BY id")) {
            ps.setLong(1, e.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next())
                    e.getEvenements().add(new EvenementSuivi(StatutSuivi.valueOf(rs.getString("statut")),
                            rs.getTimestamp("date_evt").toLocalDateTime()));
            }
        }
        return Optional.of(e);
    }

    @Override
    public List<String> numerosEnCours(Connection c, int limite) throws SQLException {
        String sql = "SELECT e.numero_suivi FROM expedition e WHERE (SELECT ev.statut FROM evenement_suivi ev "
                + "WHERE ev.expedition_id = e.id ORDER BY ev.id DESC LIMIT 1) IN ('EXPEDIEE','EN_TRANSIT') ORDER BY e.id LIMIT ?";
        List<String> numeros = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, limite);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) numeros.add(rs.getString(1)); }
        }
        return numeros;
    }
}
