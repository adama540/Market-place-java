package sn.isep.marche.dao;

import sn.isep.marche.modele.Produit;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

public interface ProduitDao {
    long inserer(Connection c, Produit p) throws SQLException;
    Optional<Produit> trouverParId(Connection c, long id) throws SQLException;
}
