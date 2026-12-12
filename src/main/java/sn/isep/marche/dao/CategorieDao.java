package sn.isep.marche.dao;

import sn.isep.marche.modele.Categorie;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface CategorieDao {
    long inserer(Connection c, Categorie cat) throws SQLException;
    Optional<Categorie> trouverParId(Connection c, long id) throws SQLException;
    List<Categorie> listerToutes(Connection c) throws SQLException;
    void changerTaux(Connection c, long id, BigDecimal taux) throws SQLException;
}
