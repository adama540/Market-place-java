package sn.isep.marche.dao;

import sn.isep.marche.modele.*;

import java.sql.*;
import java.util.*;

public class CommandeDaoJdbc implements CommandeDao {
    private static final String SEL_COMMANDE = "SELECT id, client_id, adresse_id, statut, total, date_creation, "
            + "TIMESTAMPDIFF(SECOND, date_creation, NOW()) AS age FROM commande";
    private static final String SEL_SOUS = "SELECT id, commande_id, boutique_id, statut, sous_total FROM sous_commande";
    private static final String SEL_LIGNES = "SELECT lc.id, lc.sous_commande_id, lc.offre_id, lc.quantite, lc.prix_unitaire, "
            + "lc.taux_commission, lc.commission FROM ligne_commande lc ";

    @Override
    public long inserer(Connection c, Commande cmd) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO commande (client_id, adresse_id, statut, total) VALUES (?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, cmd.getClientId());
            ps.setLong(2, cmd.getAdresseId());
            ps.setString(3, cmd.getStatut().name());
            ps.setBigDecimal(4, cmd.getTotal());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); cmd.setId(rs.getLong(1)); }
        }
        for (SousCommande sc : cmd.getSousCommandes()) {
            sc.setCommandeId(cmd.getId());
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO sous_commande (commande_id, boutique_id, statut, sous_total) VALUES (?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, cmd.getId());
                ps.setLong(2, sc.getBoutiqueId());
                ps.setString(3, sc.getStatut().name());
                ps.setBigDecimal(4, sc.getSousTotal());
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); sc.setId(rs.getLong(1)); }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO ligne_commande (sous_commande_id, offre_id, quantite, prix_unitaire, taux_commission, commission) VALUES (?,?,?,?,?,?)")) {
                for (LigneCommande l : sc.getLignes()) {
                    ps.setLong(1, sc.getId());
                    ps.setLong(2, l.getOffreId());
                    ps.setInt(3, l.getQuantite());
                    ps.setBigDecimal(4, l.getPrixUnitaire());
                    ps.setBigDecimal(5, l.getTauxCommission());
                    ps.setBigDecimal(6, l.getCommission());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }
        return cmd.getId();
    }

    @Override
    public Optional<Commande> trouverParId(Connection c, long id) throws SQLException {
        return charger(c, id, false);
    }

    @Override
    public Optional<Commande> trouverParIdPourMiseAJour(Connection c, long id) throws SQLException {
        return charger(c, id, true);
    }

    private Optional<Commande> charger(Connection c, long id, boolean pourMiseAJour) throws SQLException {
        Commande cmd = null;
        try (PreparedStatement ps = c.prepareStatement(SEL_COMMANDE + " WHERE id = ?" + (pourMiseAJour ? " FOR UPDATE" : ""))) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) cmd = mapperCommande(rs); }
        }
        if (cmd == null) return Optional.empty();

        Map<Long, SousCommande> parId = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement(SEL_SOUS + " WHERE commande_id = ? ORDER BY id")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    SousCommande sc = mapperSous(rs);
                    parId.put(sc.getId(), sc);
                    cmd.getSousCommandes().add(sc);
                }
            }
        }
        try (PreparedStatement ps = c.prepareStatement(SEL_LIGNES
                + "JOIN sous_commande sc ON sc.id = lc.sous_commande_id WHERE sc.commande_id = ? ORDER BY lc.id")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) parId.get(rs.getLong("sous_commande_id")).getLignes().add(mapperLigne(rs));
            }
        }
        return Optional.of(cmd);
    }

    @Override
    public Optional<SousCommande> trouverSousCommande(Connection c, long id) throws SQLException {
        SousCommande sc = null;
        try (PreparedStatement ps = c.prepareStatement(SEL_SOUS + " WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) sc = mapperSous(rs); }
        }
        if (sc == null) return Optional.empty();
        try (PreparedStatement ps = c.prepareStatement(SEL_LIGNES + "WHERE lc.sous_commande_id = ? ORDER BY lc.id")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) sc.getLignes().add(mapperLigne(rs)); }
        }
        return Optional.of(sc);
    }

    @Override
    public List<Commande> listerParClient(Connection c, long clientId, int limite, int decalage) throws SQLException {
        List<Commande> liste = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(SEL_COMMANDE
                + " WHERE client_id = ? ORDER BY date_creation DESC, id DESC LIMIT ? OFFSET ?")) {
            ps.setLong(1, clientId);
            ps.setInt(2, limite);
            ps.setInt(3, decalage);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) liste.add(mapperCommande(rs)); }
        }
        return liste;
    }

    @Override
    public List<SousCommande> listerSousCommandesBoutique(Connection c, long boutiqueId, int limite, int decalage) throws SQLException {
        List<SousCommande> liste = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(SEL_SOUS + " WHERE boutique_id = ? ORDER BY id DESC LIMIT ? OFFSET ?")) {
            ps.setLong(1, boutiqueId);
            ps.setInt(2, limite);
            ps.setInt(3, decalage);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) liste.add(mapperSous(rs)); }
        }
        return liste;
    }

    @Override
    public void changerStatut(Connection c, long commandeId, StatutCommande statut) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE commande SET statut = ? WHERE id = ?")) {
            ps.setString(1, statut.name());
            ps.setLong(2, commandeId);
            ps.executeUpdate();
        }
    }

    @Override
    public void changerStatutSousCommande(Connection c, long sousCommandeId, StatutSousCommande statut) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE sous_commande SET statut = ? WHERE id = ?")) {
            ps.setString(1, statut.name());
            ps.setLong(2, sousCommandeId);
            ps.executeUpdate();
        }
    }

    @Override
    public List<Long> trouverIdsExpires(Connection c, int minutes, int limite) throws SQLException {
        List<Long> ids = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id FROM commande WHERE statut = 'EN_ATTENTE' AND date_creation < NOW() - INTERVAL ? MINUTE ORDER BY id LIMIT ?")) {
            ps.setInt(1, minutes);
            ps.setInt(2, limite);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) ids.add(rs.getLong(1)); }
        }
        return ids;
    }

    private static Commande mapperCommande(ResultSet rs) throws SQLException {
        Commande cmd = new Commande();
        cmd.setId(rs.getLong("id"));
        cmd.setClientId(rs.getLong("client_id"));
        cmd.setAdresseId(rs.getLong("adresse_id"));
        cmd.setStatut(StatutCommande.valueOf(rs.getString("statut")));
        cmd.setTotal(rs.getBigDecimal("total"));
        cmd.setDateCreation(rs.getTimestamp("date_creation").toLocalDateTime());
        cmd.setAgeSecondes(rs.getLong("age"));
        return cmd;
    }

    private static SousCommande mapperSous(ResultSet rs) throws SQLException {
        SousCommande sc = new SousCommande();
        sc.setId(rs.getLong("id"));
        sc.setCommandeId(rs.getLong("commande_id"));
        sc.setBoutiqueId(rs.getLong("boutique_id"));
        sc.setStatut(StatutSousCommande.valueOf(rs.getString("statut")));
        sc.setSousTotal(rs.getBigDecimal("sous_total"));
        return sc;
    }

    private static LigneCommande mapperLigne(ResultSet rs) throws SQLException {
        LigneCommande l = new LigneCommande();
        l.setId(rs.getLong("id"));
        l.setOffreId(rs.getLong("offre_id"));
        l.setQuantite(rs.getInt("quantite"));
        l.setPrixUnitaire(rs.getBigDecimal("prix_unitaire"));
        l.setTauxCommission(rs.getBigDecimal("taux_commission"));
        l.setCommission(rs.getBigDecimal("commission"));
        return l;
    }
}
