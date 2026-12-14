package sn.isep.marche.dao;

import sn.isep.marche.modele.Destinataire;
import sn.isep.marche.modele.LigneDoc;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class DocumentDaoJdbc implements DocumentDao {

    @Override
    public List<LigneDoc> lignes(Connection c, long commandeId) throws SQLException {
        String sql = "SELECT lc.id, sc.id, b.id, b.nom, p.nom, lc.quantite, lc.prix_unitaire FROM ligne_commande lc "
                + "JOIN sous_commande sc ON sc.id = lc.sous_commande_id JOIN boutique b ON b.id = sc.boutique_id "
                + "JOIN offre o ON o.id = lc.offre_id JOIN produit p ON p.id = o.produit_id "
                + "WHERE sc.commande_id = ? ORDER BY sc.id, lc.id";
        List<LigneDoc> liste = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, commandeId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next())
                    liste.add(new LigneDoc(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getString(4), rs.getString(5),
                            rs.getInt(6), rs.getBigDecimal(7)));
            }
        }
        return liste;
    }

    @Override
    public Optional<Destinataire> destinataire(Connection c, long commandeId) throws SQLException {
        String sql = "SELECT u.nom, a.ligne, a.ville, COALESCE(a.telephone, u.telephone) FROM commande cmd "
                + "JOIN utilisateur u ON u.id = cmd.client_id JOIN adresse a ON a.id = cmd.adresse_id WHERE cmd.id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, commandeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(new Destinataire(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)))
                        : Optional.empty();
            }
        }
    }
}
