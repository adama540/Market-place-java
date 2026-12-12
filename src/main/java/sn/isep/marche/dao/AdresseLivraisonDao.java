package sn.isep.marche.dao;

import sn.isep.marche.modele.AdresseLivraison;

import java.util.List;
import java.util.Optional;

public interface AdresseLivraisonDao {
    AdresseLivraison creer(AdresseLivraison adresse);
    Optional<AdresseLivraison> trouverParId(Long id);
    List<AdresseLivraison> listerParUtilisateurId(Long utilisateurId);
    Optional<AdresseLivraison> trouverParDefaut(Long utilisateurId);
    boolean mettreAJour(AdresseLivraison adresse);
    boolean supprimerParId(Long id);
}