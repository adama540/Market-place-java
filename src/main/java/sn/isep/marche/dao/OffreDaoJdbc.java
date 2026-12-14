package sn.isep.marche.dao;

import sn.isep.marche.modele.EtatOffre;
import sn.isep.marche.modele.LigneOffre;
import sn.isep.marche.modele.Offre;
import sn.isep.marche.modele.TypeMouvement;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OffreDaoJdbc implements OffreDao {

    private static final String SELECT = "SELECT id, produit_id, boutique_id, prix, etat, stock_physique, "
            + "stock_reserve, seuil_alerte, active, version FROM offre WHERE id = ?";

    @Override
    public long inserer(Connection c, Offre o) throws SQLException {
        String sql = "INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, stock_reserve, "
                + "seuil_alerte, active) VALUES (?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, o.getProduitId());
            ps.setLong(2, o.getBoutiqueId());
            ps.setBigDecimal(3, o.getPrix());
            ps.setString(4, o.getEtat().name());
            ps.setInt(5, o.getStockPhysique());
            ps.setInt(6, o.getStockReserve());
            ps.setInt(7, o.getSeuilAlerte());
            ps.setBoolean(8, o.isActive());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    @Override
    public Optional<Offre> trouverParId(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public boolean reserverStock(Connection c, long offreId, int q) throws SQLException {
        String sql = "UPDATE offre SET stock_reserve = stock_reserve + ?, version = version + 1 "
                + "WHERE id = ? AND active = TRUE AND stock_physique - stock_reserve >= ?";
        return maj(c, sql, q, offreId, q);
    }

    @Override
    public boolean libererStock(Connection c, long offreId, int q) throws SQLException {
        String sql = "UPDATE offre SET stock_reserve = stock_reserve - ?, version = version + 1 "
                + "WHERE id = ? AND stock_reserve >= ?";
        return maj(c, sql, q, offreId, q);
    }

    @Override
    public boolean confirmerSortie(Connection c, long offreId, int q) throws SQLException {
        String sql = "UPDATE offre SET stock_physique = stock_physique - ?, stock_reserve = stock_reserve - ?, "
                + "version = version + 1 WHERE id = ? AND stock_reserve >= ?";
        return maj(c, sql, q, q, offreId, q);
    }

    @Override
    public boolean ajusterPhysique(Connection c, long offreId, int delta) throws SQLException {
        String sql = "UPDATE offre SET stock_physique = stock_physique + ?, version = version + 1 "
                + "WHERE id = ? AND stock_physique + ? >= stock_reserve";
        return maj(c, sql, delta, offreId, delta);
    }

    @Override
    public List<LigneOffre> listerParBoutique(Connection c, long boutiqueId, int limite, int decalage) throws SQLException {
        String sql = "SELECT o.id, o.produit_id, p.nom, o.prix, o.etat, o.stock_physique, o.stock_reserve, o.seuil_alerte, o.active "
                + "FROM offre o JOIN produit p ON p.id = o.produit_id WHERE o.boutique_id = ? ORDER BY o.id DESC LIMIT ? OFFSET ?";
        List<LigneOffre> liste = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            ps.setInt(2, limite);
            ps.setInt(3, decalage);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next())
                    liste.add(new LigneOffre(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getBigDecimal(4),
                            EtatOffre.valueOf(rs.getString(5)), rs.getInt(6), rs.getInt(7), rs.getInt(8), rs.getBoolean(9)));
            }
        }
        return liste;
    }

    @Override
    public boolean changerActive(Connection c, long offreId, boolean active) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE offre SET active = ?, version = version + 1 WHERE id = ?")) {
            ps.setBoolean(1, active);
            ps.setLong(2, offreId);
            return ps.executeUpdate() == 1;
        }
    }

    @Override
    public void ajouterMouvement(Connection c, long offreId, TypeMouvement type, int quantite) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO mouvement_stock (offre_id, type, quantite) VALUES (?,?,?)")) {
            ps.setLong(1, offreId);
            ps.setString(2, type.name());
            ps.setInt(3, quantite);
            ps.executeUpdate();
        }
    }

    private static boolean maj(Connection c, String sql, Number... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setLong(i + 1, params[i].longValue());
            return ps.executeUpdate() == 1;
        }
    }

    private static Offre mapper(ResultSet rs) throws SQLException {
        Offre o = new Offre();
        o.setId(rs.getLong("id"));
        o.setProduitId(rs.getLong("produit_id"));
        o.setBoutiqueId(rs.getLong("boutique_id"));
        o.setPrix(rs.getBigDecimal("prix"));
        o.setEtat(EtatOffre.valueOf(rs.getString("etat")));
        o.setStockPhysique(rs.getInt("stock_physique"));
        o.setStockReserve(rs.getInt("stock_reserve"));
        o.setSeuilAlerte(rs.getInt("seuil_alerte"));
        o.setActive(rs.getBoolean("active"));
        o.setVersion(rs.getInt("version"));
        return o;
    }
}
