package sn.isep.marche.service;

import sn.isep.marche.dao.BoutiqueDao;
import sn.isep.marche.dao.CommandeDao;
import sn.isep.marche.dao.ExpeditionDao;
import sn.isep.marche.modele.*;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Tx;

import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.Optional;

/** Module G : EF-25 (expédition), EF-26 (suivi par événements), EF-27 (consultation par le client). */
public class LivraisonService {
    private final ConnectionPool pool;
    private final Session session;
    private final ExpeditionDao expeditionDao;
    private final CommandeDao commandeDao;
    private final BoutiqueDao boutiqueDao;
    private final CommandeService commandes;
    private final Transporteur transporteur;

    public LivraisonService(ConnectionPool pool, Session session, ExpeditionDao expeditionDao, CommandeDao commandeDao,
                            BoutiqueDao boutiqueDao, CommandeService commandes, Transporteur transporteur) {
        this.pool = pool;
        this.session = session;
        this.expeditionDao = expeditionDao;
        this.commandeDao = commandeDao;
        this.boutiqueDao = boutiqueDao;
        this.commandes = commandes;
        this.transporteur = transporteur;
    }

    /** EF-25 : le vendeur expédie sa sous-commande (EN_PREPARATION → EXPEDIEE, RG-13). */
    public long creerExpedition(long sousCommandeId, String nomTransporteur, String numeroSuivi) {
        Utilisateur u = session.exiger(Role.VENDEUR);
        if (nomTransporteur == null || nomTransporteur.isBlank()) throw new ValidationException("transporteur", "Le transporteur est obligatoire");
        if (numeroSuivi == null || numeroSuivi.isBlank()) throw new ValidationException("numeroSuivi", "Le numéro de suivi est obligatoire");

        return Tx.executer(pool, c -> {
            Boutique b = boutiqueDao.trouverParProprietaire(c, u.getId())
                    .orElseThrow(() -> new MetierException("Vous n'avez pas de boutique"));
            SousCommande sc = commandeDao.trouverSousCommande(c, sousCommandeId)
                    .orElseThrow(() -> new MetierException("Sous-commande introuvable : " + sousCommandeId));
            if (sc.getBoutiqueId() != b.getId())                                     // RG-15
                throw new AccesRefuseException("Cette sous-commande n'appartient pas à votre boutique");
            if (sc.getStatut() != StatutSousCommande.EN_PREPARATION)
                throw new MetierException("La sous-commande doit être en préparation pour être expédiée (statut actuel : " + sc.getStatut() + ")");
            if (expeditionDao.trouverParSousCommande(c, sousCommandeId).isPresent())
                throw new MetierException("Une expédition existe déjà pour cette sous-commande");

            Expedition e = new Expedition();
            e.setSousCommandeId(sousCommandeId);
            e.setTransporteur(nomTransporteur.trim());
            e.setNumeroSuivi(numeroSuivi.trim());
            long id;
            try {
                id = expeditionDao.inserer(c, e);
            } catch (SQLIntegrityConstraintViolationException ex) {
                throw new ValidationException("numeroSuivi", "Ce numéro de suivi existe déjà");
            }
            expeditionDao.ajouterEvenement(c, id, StatutSuivi.PREPAREE);
            expeditionDao.ajouterEvenement(c, id, StatutSuivi.EXPEDIEE);
            commandes.transitionner(c, sousCommandeId, StatutSousCommande.EXPEDIEE);
            return id;
        });
    }

    /**
     * EF-26 : interroge le transporteur et enregistre l'événement suivant. Appelée périodiquement par l'application
     * (acteur « Transporteur »). À la livraison, la sous-commande passe à LIVREE et le statut de la commande
     * est recalculé (RG-12, RG-13).
     */
    public Optional<StatutSuivi> actualiserSuivi(String numeroSuivi) {
        return Tx.executer(pool, c -> {
            Expedition avant = expeditionDao.trouverParNumero(c, numeroSuivi)
                    .orElseThrow(() -> new MetierException("Numéro de suivi inconnu : " + numeroSuivi));
            SousCommande sc = commandeDao.trouverSousCommande(c, avant.getSousCommandeId()).orElseThrow();
            commandes.verrouiller(c, sc.getCommandeId());                             // sérialise les mises à jour concurrentes
            Expedition e = expeditionDao.trouverParNumero(c, numeroSuivi).orElseThrow();   // relecture sous verrou

            StatutSuivi dernier = e.dernierStatut().orElse(StatutSuivi.PREPAREE);
            Optional<StatutSuivi> suivant = transporteur.evenementSuivant(numeroSuivi, dernier);
            if (suivant.isEmpty()) return Optional.<StatutSuivi>empty();
            expeditionDao.ajouterEvenement(c, e.getId(), suivant.get());
            if (suivant.get() == StatutSuivi.LIVREE)
                commandes.transitionner(c, sc.getId(), StatutSousCommande.LIVREE);
            return suivant;
        });
    }

    /** Met à jour tous les colis en cours ; renvoie le nombre d'événements enregistrés. */
    public int actualiserTousLesColis() {
        List<String> numeros = Tx.lire(pool, c -> expeditionDao.numerosEnCours(c, 500));
        int nb = 0;
        for (String numero : numeros) if (actualiserSuivi(numero).isPresent()) nb++;
        return nb;
    }

    /** EF-27 : le client consulte l'historique de suivi du colis d'une de ses sous-commandes. */
    public Optional<Expedition> suivi(long sousCommandeId) {
        Utilisateur u = session.exiger(Role.CLIENT);
        return Tx.lire(pool, c -> {
            SousCommande sc = commandeDao.trouverSousCommande(c, sousCommandeId)
                    .orElseThrow(() -> new MetierException("Sous-commande introuvable : " + sousCommandeId));
            Commande cmd = commandeDao.trouverParId(c, sc.getCommandeId()).orElseThrow();
            if (cmd.getClientId() != u.getId()) throw new AccesRefuseException("Cette commande ne vous appartient pas");
            return expeditionDao.trouverParSousCommande(c, sousCommandeId);
        });
    }
}
