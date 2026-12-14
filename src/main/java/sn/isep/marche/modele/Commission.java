package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** RG-08 et RG-09 : calcul des commissions, toujours en BigDecimal (montants DECIMAL(12,2)). */
public final class Commission {
    private Commission() {}

    /** RG-08 : taux du vendeur s'il existe, sinon taux de la catégorie, sinon taux par défaut. */
    public static BigDecimal tauxApplicable(BigDecimal tauxVendeur, BigDecimal tauxCategorie, BigDecimal tauxParDefaut) {
        if (tauxVendeur != null) return tauxVendeur;
        if (tauxCategorie != null) return tauxCategorie;
        return tauxParDefaut;
    }

    /** RG-09 : commission = prix unitaire × quantité × taux (arrondie à 2 décimales). */
    public static BigDecimal calculer(BigDecimal prixUnitaire, int quantite, BigDecimal taux) {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantite)).multiply(taux).setScale(2, RoundingMode.HALF_UP);
    }

    /** RG-09 : net vendeur = sous-total de la ligne - commission. */
    public static BigDecimal net(BigDecimal sousTotalLigne, BigDecimal commission) {
        return sousTotalLigne.subtract(commission);
    }
}
