package sn.isep.marche.ui;

import sn.isep.marche.modele.*;

import java.math.BigDecimal;

/** Libellés français des statuts et conversion des taux (0,10 ↔ « 10 % »). */
public final class Libelles {
    private Libelles() {}

    public static String commande(StatutCommande s) {
        return switch (s) {
            case EN_ATTENTE -> "En attente de paiement";
            case PAYEE -> "Payée";
            case EN_PREPARATION -> "En préparation";
            case EXPEDIEE -> "Expédiée";
            case LIVREE -> "Livrée";
            case ANNULEE -> "Annulée";
            case EXPIREE -> "Expirée";
        };
    }

    public static String sousCommande(StatutSousCommande s) {
        return switch (s) {
            case EN_ATTENTE -> "En attente de paiement";
            case PAYEE -> "Payée — à préparer";
            case EN_PREPARATION -> "En préparation";
            case EXPEDIEE -> "Expédiée";
            case LIVREE -> "Livrée";
            case ANNULEE -> "Annulée";
        };
    }

    public static String boutique(StatutBoutique s) {
        return switch (s) { case EN_ATTENTE -> "En attente de validation"; case VALIDEE -> "Validée"; case SUSPENDUE -> "Suspendue"; };
    }

    public static String suivi(StatutSuivi s) {
        return switch (s) {
            case PREPAREE -> "Colis préparé";
            case EXPEDIEE -> "Colis expédié";
            case EN_TRANSIT -> "En transit";
            case LIVREE -> "Livré";
            case ECHEC -> "Échec de livraison";
        };
    }

    public static String etat(EtatOffre e) { return e == EtatOffre.NEUF ? "Neuf" : "Occasion"; }

    /** 0.10 → « 10 % » ; null → « par défaut ». */
    public static String taux(BigDecimal fraction) {
        if (fraction == null) return "par défaut";
        return fraction.multiply(BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString() + " %";
    }

    /** « 10 » ou « 7,5 » (en %) → 0.10 ou 0.075 ; vide → null ; invalide → ValidationException. */
    public static BigDecimal enFraction(String texte, String champ) {
        if (texte == null || texte.isBlank()) return null;
        try {
            BigDecimal pct = new BigDecimal(texte.trim().replace(',', '.').replace("%", "").trim());
            return pct.divide(BigDecimal.valueOf(100));
        } catch (NumberFormatException e) {
            throw new ValidationException(champ, "Taux invalide : saisissez un pourcentage, par exemple 10");
        }
    }
}
