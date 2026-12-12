package sn.isep.marche.dao;

import sn.isep.marche.modele.Role;
import sn.isep.marche.modele.Utilisateur;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

public interface UtilisateurDao {
    long inserer(Connection c, Utilisateur u) throws SQLException;
    Optional<Utilisateur> trouverParEmail(Connection c, String email) throws SQLException;
    Optional<Utilisateur> trouverParId(Connection c, long id) throws SQLException;
    void changerRole(Connection c, long id, Role role) throws SQLException;
}
