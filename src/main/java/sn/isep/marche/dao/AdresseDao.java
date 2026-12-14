package sn.isep.marche.dao;

import sn.isep.marche.modele.Adresse;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface AdresseDao {
    long inserer(Connection c, Adresse a) throws SQLException;   // si parDefaut, retire le défaut des autres adresses
    Optional<Adresse> trouverParId(Connection c, long id) throws SQLException;
    List<Adresse> listerParUtilisateur(Connection c, long utilisateurId) throws SQLException;
}
