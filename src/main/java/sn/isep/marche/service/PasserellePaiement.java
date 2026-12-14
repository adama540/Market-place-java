package sn.isep.marche.service;

import java.math.BigDecimal;

/**
 * Passerelle de paiement (EF-20, EF-21), isolée derrière une interface : implémentation simulée pour les tests
 * et la démo ; une implémentation HTTP (java.net.http.HttpClient, mode test Stripe/PayDunya...) peut s'y substituer.
 */
public interface PasserellePaiement {
    /** Initie et encaisse un paiement (mode test). */
    TransactionPaiement initier(String reference, BigDecimal montant);
    /** EF-21 : consulte le statut réel de la transaction auprès de la passerelle. */
    TransactionPaiement verifier(String idTransaction);
    void rembourser(String idTransaction, BigDecimal montant);
}
