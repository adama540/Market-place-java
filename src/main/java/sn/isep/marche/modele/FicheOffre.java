package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.util.Map;

public record FicheOffre(long offreId, long produitId, String nom, String description, String marque,
                         long boutiqueId, String boutique, BigDecimal prix, EtatOffre etat, int stockDisponible,
                         Double noteMoyenne, int nbAvis, boolean active, Map<String, String> attributs) {}
