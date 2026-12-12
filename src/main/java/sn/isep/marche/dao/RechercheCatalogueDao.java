package sn.isep.marche.dao;

import sn.isep.marche.modele.EtatOffre;
import sn.isep.marche.modele.Offre;

import java.math.BigDecimal;
import java.util.List;

public interface RechercheCatalogueDao {
    List<Offre> rechercherOffres(
            String motCle,
            Long categorieId,
            Long boutiqueId,
            EtatOffre etat,
            BigDecimal prixMin,
            BigDecimal prixMax,
            boolean uniquementEnStock
    );
}