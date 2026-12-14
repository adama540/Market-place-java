package sn.isep.marche.service;

import sn.isep.marche.modele.MetierException;
import sn.isep.marche.modele.StatutPaiement;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Simulateur de passerelle : respecte la même interface que la vraie passerelle. */
public class PasserelleSimulee implements PasserellePaiement {
    private final Map<String, TransactionPaiement> transactions = new ConcurrentHashMap<>();
    private volatile boolean refuserLesPaiements;

    /** Pour simuler une carte refusée. */
    public void refuserLesPaiements(boolean refuser) { this.refuserLesPaiements = refuser; }

    @Override
    public TransactionPaiement initier(String reference, BigDecimal montant) {
        String id = "SIM-" + UUID.randomUUID();
        TransactionPaiement t = new TransactionPaiement(id,
                refuserLesPaiements ? StatutPaiement.ECHOUE : StatutPaiement.REUSSI, montant);
        transactions.put(id, t);
        return t;
    }

    @Override
    public TransactionPaiement verifier(String idTransaction) {
        return transactions.get(idTransaction);
    }

    @Override
    public void rembourser(String idTransaction, BigDecimal montant) {
        TransactionPaiement t = transactions.get(idTransaction);
        if (t == null || t.statut() != StatutPaiement.REUSSI)
            throw new MetierException("Remboursement impossible : transaction inconnue ou non encaissée");
        transactions.put(idTransaction, new TransactionPaiement(idTransaction, StatutPaiement.REMBOURSE, montant));
    }
}
