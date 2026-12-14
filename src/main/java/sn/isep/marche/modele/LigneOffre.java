package sn.isep.marche.modele;

import java.math.BigDecimal;

/** Ligne de la liste « Mes offres » du vendeur. */
public record LigneOffre(long offreId, long produitId, String produit, BigDecimal prix, EtatOffre etat,
                         int stockPhysique, int stockReserve, int seuilAlerte, boolean active) {
    public int stockDisponible() { return stockPhysique - stockReserve; }
}
