package sn.isep.marche.service;

public enum ResultatPaiement {
    /** Paiement encaissé : la commande est PAYEE. */
    REUSSI,
    /** Paiement refusé : la commande reste EN_ATTENTE, le client peut réessayer avant l'expiration. */
    ECHOUE,
    /** Paiement encaissé trop tard (commande expirée) : remboursé automatiquement. */
    REMBOURSE
}
