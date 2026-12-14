package sn.isep.marche.dao;

import sn.isep.marche.modele.Produit;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface ProduitDao {
    long inserer(Connection c, Produit p) throws SQLException;
    Optional<Produit> trouverParId(Connection c, long id) throws SQLException;
    /** Recherche simple par nom (sans attributs), pour choisir un produit à mettre en vente. */
    List<Produit> rechercherParNom(Connection c, String texte, int limite) throws SQLException;
}
