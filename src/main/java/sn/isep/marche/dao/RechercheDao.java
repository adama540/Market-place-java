package sn.isep.marche.dao;

import sn.isep.marche.modele.*;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface RechercheDao {
    record Page(List<ResultatOffre> resultats, long total, Curseur curseurSuivant) {}
    record Facettes(List<Facette> facettes, BigDecimal prixMin, BigDecimal prixMax) {}

    /** categorieIds : la catégorie demandée et tous ses descendants (null = pas de filtre). */
    Page rechercher(Connection c, CritereRecherche k, List<Long> categorieIds) throws SQLException;
    /** Facettes « disjonctives » : chaque facette ignore son propre filtre, pour pouvoir cocher plusieurs valeurs. */
    Facettes facettes(Connection c, CritereRecherche k, List<Long> categorieIds) throws SQLException;
    Optional<FicheOffre> ficheOffre(Connection c, long offreId) throws SQLException;
}
