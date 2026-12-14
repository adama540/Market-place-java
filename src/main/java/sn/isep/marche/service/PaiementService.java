package sn.isep.marche.service;

import sn.isep.marche.dao.CommandeDao;
import sn.isep.marche.dao.PaiementDao;
import sn.isep.marche.modele.*;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Tx;

import java.util.Optional;

/** EF-20, EF-21 (vérification auprès de la passerelle), RG-10 (confirmation idempotente). */
public class PaiementService {
    private final ConnectionPool pool;
    private final Session session;
    private final CommandeDao commandeDao;
    private final PaiementDao paiementDao;
    private final PasserellePaiement passerelle;
    private final CommandeService commandes;

    public PaiementService(ConnectionPool pool, Session session, CommandeDao commandeDao, PaiementDao paiementDao,
                           PasserellePaiement passerelle, CommandeService commandes) {
        this.pool = pool;
        this.session = session;
        this.commandeDao = commandeDao;
        this.paiementDao = paiementDao;
        this.passerelle = passerelle;
        this.commandes = commandes;
    }

    /** Le client paie sa commande (EF-20) : appel de la passerelle HORS transaction, puis confirmation. */
    public ResultatPaiement payer(long commandeId) {
        Utilisateur u = session.exiger(Role.CLIENT);
        Commande cmd = Tx.lire(pool, c -> commandeDao.trouverParId(c, commandeId))
                .orElseThrow(() -> new MetierException("Commande introuvable : " + commandeId));
        if (cmd.getClientId() != u.getId()) throw new AccesRefuseException("Cette commande ne vous appartient pas");
        if (cmd.getStatut() != StatutCommande.EN_ATTENTE)
            throw new MetierException("Cette commande ne peut plus être payée (statut : " + cmd.getStatut() + ")");

        TransactionPaiement t = passerelle.initier("CMD-" + commandeId, cmd.getTotal());
        return confirmerPaiement(commandeId, t.id());
    }

    /**
     * Confirmation d'un paiement (point d'entrée aussi utilisable comme « notification » de la passerelle).
     * RG-10 : idempotente. Un même identifiant de transaction reçu deux fois ne produit qu'un seul effet ;
     * la commande est verrouillée (FOR UPDATE) et id_transaction est UNIQUE en base.
     */
    public ResultatPaiement confirmerPaiement(long commandeId, String idTransaction) {
        return Tx.executer(pool, c -> {
            Commande cmd = commandes.verrouiller(c, commandeId);

            Optional<Paiement> deja = paiementDao.trouverParTransaction(c, idTransaction);
            if (deja.isPresent()) {                                                     // RG-10 : aucun nouvel effet
                if (deja.get().getCommandeId() != commandeId)
                    throw new MetierException("Cette transaction appartient à une autre commande");
                return switch (deja.get().getStatut()) {
                    case ECHOUE -> ResultatPaiement.ECHOUE;
                    case REMBOURSE -> ResultatPaiement.REMBOURSE;
                    default -> ResultatPaiement.REUSSI;
                };
            }

            TransactionPaiement t = passerelle.verifier(idTransaction);                // EF-21
            if (t == null) throw new MetierException("Transaction inconnue de la passerelle");

            Paiement p = new Paiement();
            p.setCommandeId(commandeId);
            p.setIdTransaction(idTransaction);
            p.setMontant(t.montant());

            if (t.statut() == StatutPaiement.ECHOUE) {
                p.setStatut(StatutPaiement.ECHOUE);
                paiementDao.inserer(c, p);
                return ResultatPaiement.ECHOUE;
            }
            if (t.statut() != StatutPaiement.REUSSI) throw new MetierException("Paiement non confirmé par la passerelle");
            if (t.montant().compareTo(cmd.getTotal()) != 0)
                throw new MetierException("Le montant encaissé ne correspond pas au total de la commande");

            if (cmd.getStatut() != StatutCommande.EN_ATTENTE || commandes.estExpiree(cmd)) {
                // argent encaissé mais commande plus payable (expirée, annulée) : remboursement automatique
                if (cmd.getStatut() == StatutCommande.EN_ATTENTE) commandes.expirer(c, cmd);   // RG-06
                passerelle.rembourser(idTransaction, t.montant());
                p.setStatut(StatutPaiement.REMBOURSE);
                paiementDao.inserer(c, p);
                return ResultatPaiement.REMBOURSE;
            }

            p.setStatut(StatutPaiement.REUSSI);
            paiementDao.inserer(c, p);
            commandes.marquerPayee(c, cmd);                                             // EF-14, EF-21
            return ResultatPaiement.REUSSI;
        });
    }
}
