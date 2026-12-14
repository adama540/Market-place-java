package sn.isep.marche.modele;

import java.math.BigDecimal;

public record ResultatOffre(long offreId, long produitId, String nom, String marque, String boutique,
                            BigDecimal prix, EtatOffre etat, int stockDisponible, Double noteMoyenne) {}
