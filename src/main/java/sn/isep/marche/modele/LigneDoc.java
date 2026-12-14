package sn.isep.marche.modele;

import java.math.BigDecimal;

/** Ligne de commande avec les libellés du produit et de la boutique (documents imprimés, écrans de suivi). */
public record LigneDoc(long ligneId, long sousCommandeId, long boutiqueId, String boutique, String produit,
                       int quantite, BigDecimal prixUnitaire) {
    public BigDecimal total() { return prixUnitaire.multiply(BigDecimal.valueOf(quantite)); }
}
