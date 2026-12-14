package sn.isep.marche.modele;

/** RG-13 : EN_ATTENTE → PAYEE → EN_PREPARATION → EXPEDIEE → LIVREE (toute autre transition est refusée). */
public enum StatutSousCommande {
    EN_ATTENTE, PAYEE, EN_PREPARATION, EXPEDIEE, LIVREE, ANNULEE;

    public boolean peutPasserA(StatutSousCommande cible) {
        if (cible == ANNULEE) return this != EXPEDIEE && this != LIVREE && this != ANNULEE;
        return switch (this) {
            case EN_ATTENTE -> cible == PAYEE;
            case PAYEE -> cible == EN_PREPARATION;
            case EN_PREPARATION -> cible == EXPEDIEE;
            case EXPEDIEE -> cible == LIVREE;
            default -> false;
        };
    }
}
