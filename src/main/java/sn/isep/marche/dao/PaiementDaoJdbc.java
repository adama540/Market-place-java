package sn.isep.marche.dao;

import sn.isep.marche.modele.Paiement;
import sn.isep.marche.modele.StatutPaiement;

import java.sql.*;
import java.util.Optional;

public class PaiementDaoJdbc implements PaiementDao {
    private static final String COLS = "id, commande_id, id_transaction, montant, statut";

    @Override
    public long inserer(Connection c, Paiement p) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO paiement (commande_id, id_transaction, montant, statut) VALUES (?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, p.getCommandeId());
            ps.setString(2, p.getIdTransaction());
            ps.setBigDecimal(3, p.getMontant());
            ps.setString(4, p.getStatut().name());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); return rs.getLong(1); }
        }
    }

    @Override
    public Optional<Paiement> trouverParTransaction(Connection c, String idTransaction) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM paiement WHERE id_transaction = ?")) {
            ps.setString(1, idTransaction);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(mapper(rs)) : Optional.empty(); }
        }
    }

    @Override
    public Optional<Paiement> trouverReussiParCommande(Connection c, long commandeId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM paiement WHERE commande_id = ? AND statut = 'REUSSI' LIMIT 1")) {
            ps.setLong(1, commandeId);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(mapper(rs)) : Optional.empty(); }
        }
    }

    @Override
    public void changerStatut(Connection c, long paiementId, StatutPaiement statut) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE paiement SET statut = ? WHERE id = ?")) {
            ps.setString(1, statut.name());
            ps.setLong(2, paiementId);
            ps.executeUpdate();
        }
    }

    private static Paiement mapper(ResultSet rs) throws SQLException {
        Paiement p = new Paiement();
        p.setId(rs.getLong("id"));
        p.setCommandeId(rs.getLong("commande_id"));
        p.setIdTransaction(rs.getString("id_transaction"));
        p.setMontant(rs.getBigDecimal("montant"));
        p.setStatut(StatutPaiement.valueOf(rs.getString("statut")));
        return p;
    }
}
