package sn.isep.marche.service;

import sn.isep.marche.dao.*;
import sn.isep.marche.modele.*;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Tx;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.*;
import java.util.logging.Logger;

/**
 * Commandes multi-vendeurs : EF-17 (découpage en sous-commandes), EF-18, EF-19, EF-24 ;
 * RG-05 (prix figé), RG-06 (expiration), RG-07 (pas de survente), RG-08/09 (commissions),
 * RG-11 (annulation), RG-12/13 (statuts).
 */
public class CommandeService {
    private static final Logger LOG = Logger.getLogger(CommandeService.class.getName());
    private static final int TAILLE_MAX_PAGE = 50;

    private final ConnectionPool pool;
    private final Session session;
    private final CommandeDao commandeDao;
    private final PanierDao panierDao;
    private final OffreDao offreDao;
    private final BoutiqueDao boutiqueDao;
    private final CategorieDao categorieDao;
    private final AdresseDao adresseDao;
    private final PaiementDao paiementDao;
    private final PasserellePaiement passerelle;
    private final BigDecimal tauxParDefaut;
    private final int expirationMinutes;

    public CommandeService(ConnectionPool pool, Session session, CommandeDao commandeDao, PanierDao panierDao,
                           OffreDao offreDao, BoutiqueDao boutiqueDao, CategorieDao categorieDao, AdresseDao adresseDao,
                           PaiementDao paiementDao, PasserellePaiement passerelle,
                           BigDecimal tauxParDefaut, int expirationMinutes) {
        this.pool = pool;
        this.session = session;
        this.commandeDao = commandeDao;
        this.panierDao = panierDao;
        this.offreDao = offreDao;
        this.boutiqueDao = boutiqueDao;
        this.categorieDao = categorieDao;
        this.adresseDao = adresseDao;
        this.paiementDao = paiementDao;
        this.passerelle = passerelle;
        this.tauxParDefaut = tauxParDefaut;
        this.expirationMinutes = expirationMinutes;
    }

    // ------------------------------------------------------------------ EF-17
    /**
     * Valide le panier : réserve le stock (atomique, RG-07), fige les prix (RG-05), calcule les commissions
     * (RG-08, RG-09), crée la commande découpée en une sous-commande par vendeur, vide le panier.
     * Tout se passe dans UNE transaction : en cas d'échec, aucune réservation ne subsiste.
     */
    public long validerPanier(long adresseId) {
        Utilisateur u = session.exiger(Role.CLIENT);
        return Tx.executer(pool, c -> {
            Adresse adresse = adresseDao.trouverParId(c, adresseId)
                    .orElseThrow(() -> new ValidationException("adresse", "Adresse de livraison introuvable"));
            if (adresse.getUtilisateurId() != u.getId()) throw new AccesRefuseException("Cette adresse ne vous appartient pas");

            long panierId = panierDao.obtenirOuCreer(c, u.getId());
            List<LignePanier> lignes = panierDao.lignes(c, panierId);
            if (lignes.isEmpty()) throw new MetierException("Votre panier est vide");

            // 1) réservation du stock, toujours dans l'ordre des offres (évite les verrous croisés entre clients)
            List<LignePanier> triees = new ArrayList<>(lignes);
            triees.sort(Comparator.comparingLong(LignePanier::getOffreId));
            for (LignePanier l : triees) {
                if (!offreDao.reserverStock(c, l.getOffreId(), l.getQuantite())) {
                    Offre o = offreDao.trouverParId(c, l.getOffreId())
                            .orElseThrow(() -> new MetierException("Offre introuvable : " + l.getOffreId()));
                    if (!o.isActive()) throw new MetierException("L'offre « " + l.getProduitNom() + " » n'est plus disponible");
                    throw new StockInsuffisantException(l.getOffreId(), l.getQuantite(), o.stockDisponible());
                }
                offreDao.ajouterMouvement(c, l.getOffreId(), TypeMouvement.RESERVATION, l.getQuantite());
            }

            // 2) découpage par vendeur, prix figés et commissions
            Commande cmd = new Commande();
            cmd.setClientId(u.getId());
            cmd.setAdresseId(adresseId);
            Map<Long, BigDecimal> tauxBoutiques = new HashMap<>();
            Map<Long, Optional<BigDecimal>> tauxCategories = new HashMap<>();
            Map<Long, SousCommande> parBoutique = new LinkedHashMap<>();
            for (LignePanier l : lignes) {
                SousCommande sc = parBoutique.get(l.getBoutiqueId());
                if (sc == null) {
                    sc = new SousCommande();
                    sc.setBoutiqueId(l.getBoutiqueId());
                    parBoutique.put(l.getBoutiqueId(), sc);
                }
                BigDecimal taux = Commission.tauxApplicable(
                        tauxBoutique(c, l.getBoutiqueId(), tauxBoutiques),
                        tauxCategorie(c, l.getCategorieId(), tauxCategories),
                        tauxParDefaut);
                LigneCommande lc = new LigneCommande();
                lc.setOffreId(l.getOffreId());
                lc.setQuantite(l.getQuantite());
                lc.setPrixUnitaire(l.getPrixUnitaire());                       // RG-05
                lc.setTauxCommission(taux);
                lc.setCommission(Commission.calculer(l.getPrixUnitaire(), l.getQuantite(), taux));
                sc.getLignes().add(lc);
            }
            for (SousCommande sc : parBoutique.values()) sc.setSousTotal(sc.calculerSousTotal());
            cmd.getSousCommandes().addAll(parBoutique.values());
            cmd.setTotal(cmd.calculerTotal());

            commandeDao.inserer(c, cmd);
            panierDao.vider(c, panierId);
            return cmd.getId();
        });
    }

    /** RG-08 : taux propre au vendeur (null si aucun). */
    private BigDecimal tauxBoutique(Connection c, long boutiqueId, Map<Long, BigDecimal> cache) throws SQLException {
        if (!cache.containsKey(boutiqueId))
            cache.put(boutiqueId, boutiqueDao.trouverParId(c, boutiqueId).map(Boutique::getTauxCommission).orElse(null));
        return cache.get(boutiqueId);
    }

    /** RG-08 : taux de la catégorie, ou à défaut de la première catégorie ancêtre qui en définit un. */
    private BigDecimal tauxCategorie(Connection c, long categorieId, Map<Long, Optional<BigDecimal>> cache) throws SQLException {
        Optional<BigDecimal> enCache = cache.get(categorieId);
        if (enCache != null) return enCache.orElse(null);
        BigDecimal taux = null;
        Long courant = categorieId;
        for (int profondeur = 0; courant != null && profondeur < 20; profondeur++) {
            Optional<Categorie> cat = categorieDao.trouverParId(c, courant);
            if (cat.isEmpty()) break;
            if (cat.get().getTauxCommission() != null) { taux = cat.get().getTauxCommission(); break; }
            courant = cat.get().getParentId();
        }
        cache.put(categorieId, Optional.ofNullable(taux));
        return taux;
    }

    // ------------------------------------------------------------------ EF-19, EF-24 (RG-11)
    /** Annule une commande tant qu'aucune sous-commande n'est expédiée ; rembourse intégralement si elle était payée. */
    public void annuler(long commandeId) {
        Utilisateur u = session.exiger(Role.CLIENT);
        Tx.executer(pool, c -> {
            Commande cmd = verrouiller(c, commandeId);
            if (cmd.getClientId() != u.getId()) throw new AccesRefuseException("Cette commande ne vous appartient pas");
            if (!cmd.peutEtreAnnulee())
                throw new MetierException("Cette commande ne peut plus être annulée (déjà expédiée, livrée ou terminée)");

            boolean payee = cmd.getStatut() != StatutCommande.EN_ATTENTE;
            for (LigneCommande l : lignesTriees(cmd)) {
                if (payee) {   // le stock avait été décrémenté au paiement : on le remet en rayon
                    offreDao.ajusterPhysique(c, l.getOffreId(), l.getQuantite());
                    offreDao.ajouterMouvement(c, l.getOffreId(), TypeMouvement.ENTREE, l.getQuantite());
                } else {       // simple réservation : on la libère
                    offreDao.libererStock(c, l.getOffreId(), l.getQuantite());
                    offreDao.ajouterMouvement(c, l.getOffreId(), TypeMouvement.LIBERATION, l.getQuantite());
                }
            }
            if (payee) {
                Paiement p = paiementDao.trouverReussiParCommande(c, cmd.getId())
                        .orElseThrow(() -> new MetierException("Paiement introuvable pour une commande payée"));
                passerelle.rembourser(p.getIdTransaction(), p.getMontant());      // si la passerelle échoue : rollback
                paiementDao.changerStatut(c, p.getId(), StatutPaiement.REMBOURSE);
            }
            annulerSousCommandes(c, cmd, StatutCommande.ANNULEE);
            return null;
        });
    }

    // ------------------------------------------------------------------ RG-06
    /** Expire les commandes non payées depuis plus de 15 minutes et libère leur stock réservé. */
    public int expirerCommandesImpayees() {
        List<Long> ids = Tx.lire(pool, c -> commandeDao.trouverIdsExpires(c, expirationMinutes, 200));
        int nb = 0;
        for (long id : ids) {
            boolean expiree = Tx.executer(pool, c -> {
                Commande cmd = verrouiller(c, id);
                if (!estExpiree(cmd)) return false;      // payée ou annulée entre-temps
                expirer(c, cmd);
                return true;
            });
            if (expiree) nb++;
        }
        return nb;
    }

    public boolean estExpiree(Commande cmd) {
        return cmd.getStatut() == StatutCommande.EN_ATTENTE && cmd.getAgeSecondes() >= expirationMinutes * 60L;
    }

    /** Libère le stock réservé et passe la commande à EXPIREE (à appeler dans une transaction, commande verrouillée). */
    public void expirer(Connection c, Commande cmd) throws SQLException {
        for (LigneCommande l : lignesTriees(cmd)) {
            offreDao.libererStock(c, l.getOffreId(), l.getQuantite());
            offreDao.ajouterMouvement(c, l.getOffreId(), TypeMouvement.LIBERATION, l.getQuantite());
        }
        annulerSousCommandes(c, cmd, StatutCommande.EXPIREE);
    }

    // ------------------------------------------------------------------ paiement (utilisé par PaiementService)
    /** EF-14 : sortie définitive du stock réservé, sous-commandes et commande passent à PAYEE. */
    public void marquerPayee(Connection c, Commande cmd) throws SQLException {
        for (LigneCommande l : lignesTriees(cmd)) {
            if (!offreDao.confirmerSortie(c, l.getOffreId(), l.getQuantite()))
                throw new MetierException("Incohérence de stock sur l'offre " + l.getOffreId());
            offreDao.ajouterMouvement(c, l.getOffreId(), TypeMouvement.SORTIE, l.getQuantite());
            offreDao.trouverParId(c, l.getOffreId()).filter(Offre::sousSeuilAlerte).ifPresent(o ->   // EF-15
                    LOG.warning("ALERTE STOCK offre " + o.getId() + " : disponible " + o.stockDisponible()
                            + " <= seuil " + o.getSeuilAlerte()));
        }
        for (SousCommande sc : cmd.getSousCommandes()) {
            sc.changerStatut(StatutSousCommande.PAYEE);
            commandeDao.changerStatutSousCommande(c, sc.getId(), sc.getStatut());
        }
        cmd.recalculerStatut();
        commandeDao.changerStatut(c, cmd.getId(), cmd.getStatut());
    }

    // ------------------------------------------------------------------ EF-18
    public List<Commande> mesCommandes(int page, int taille) {
        Utilisateur u = session.exiger(Role.CLIENT);
        int limite = limiter(taille);
        return Tx.lire(pool, c -> commandeDao.listerParClient(c, u.getId(), limite, Math.max(page, 0) * limite));
    }

    public Commande detail(long commandeId) {
        Utilisateur u = session.exiger(Role.CLIENT, Role.ADMIN);
        Commande cmd = Tx.lire(pool, c -> commandeDao.trouverParId(c, commandeId))
                .orElseThrow(() -> new MetierException("Commande introuvable : " + commandeId));
        if (u.getRole() == Role.CLIENT && cmd.getClientId() != u.getId())
            throw new AccesRefuseException("Cette commande ne vous appartient pas");
        return cmd;
    }

    /** Sous-commandes de la boutique du vendeur connecté (RG-15). */
    public List<SousCommande> mesSousCommandes(int page, int taille) {
        Utilisateur u = session.exiger(Role.VENDEUR);
        int limite = limiter(taille);
        return Tx.lire(pool, c -> commandeDao.listerSousCommandesBoutique(c,
                boutiqueDuVendeur(c, u).getId(), limite, Math.max(page, 0) * limite));
    }

    /** RG-13 : le vendeur démarre la préparation (PAYEE → EN_PREPARATION). */
    public void preparer(long sousCommandeId) {
        Utilisateur u = session.exiger(Role.VENDEUR);
        Tx.executer(pool, c -> {
            Boutique b = boutiqueDuVendeur(c, u);
            SousCommande sc = commandeDao.trouverSousCommande(c, sousCommandeId)
                    .orElseThrow(() -> new MetierException("Sous-commande introuvable : " + sousCommandeId));
            if (sc.getBoutiqueId() != b.getId()) throw new AccesRefuseException("Cette sous-commande n'appartient pas à votre boutique");
            transitionner(c, sousCommandeId, StatutSousCommande.EN_PREPARATION);
            return null;
        });
    }

    /**
     * RG-13 + RG-12 : applique une transition de sous-commande (refusée si interdite) puis recalcule le statut
     * de la commande. Réutilisée plus tard par la livraison (EXPEDIEE, LIVREE).
     */
    public void transitionner(Connection c, long sousCommandeId, StatutSousCommande cible) throws SQLException {
        SousCommande sc0 = commandeDao.trouverSousCommande(c, sousCommandeId)
                .orElseThrow(() -> new MetierException("Sous-commande introuvable : " + sousCommandeId));
        Commande cmd = verrouiller(c, sc0.getCommandeId());
        SousCommande sc = cmd.getSousCommandes().stream().filter(s -> s.getId() == sousCommandeId).findFirst().orElseThrow();
        sc.changerStatut(cible);
        commandeDao.changerStatutSousCommande(c, sc.getId(), sc.getStatut());
        cmd.recalculerStatut();
        commandeDao.changerStatut(c, cmd.getId(), cmd.getStatut());
    }

    // ------------------------------------------------------------------ utilitaires
    /** Charge la commande avec SELECT ... FOR UPDATE : paiement, annulation et expiration sont sérialisés. */
    public Commande verrouiller(Connection c, long id) throws SQLException {
        return commandeDao.trouverParIdPourMiseAJour(c, id)
                .orElseThrow(() -> new MetierException("Commande introuvable : " + id));
    }

    private void annulerSousCommandes(Connection c, Commande cmd, StatutCommande statutFinal) throws SQLException {
        for (SousCommande sc : cmd.getSousCommandes()) {
            sc.changerStatut(StatutSousCommande.ANNULEE);
            commandeDao.changerStatutSousCommande(c, sc.getId(), sc.getStatut());
        }
        cmd.setStatut(statutFinal);
        commandeDao.changerStatut(c, cmd.getId(), statutFinal);
    }

    private static List<LigneCommande> lignesTriees(Commande cmd) {
        List<LigneCommande> lignes = new ArrayList<>();
        for (SousCommande sc : cmd.getSousCommandes()) lignes.addAll(sc.getLignes());
        lignes.sort(Comparator.comparingLong(LigneCommande::getOffreId));   // même ordre partout : pas de deadlock
        return lignes;
    }

    private Boutique boutiqueDuVendeur(Connection c, Utilisateur u) throws SQLException {
        return boutiqueDao.trouverParProprietaire(c, u.getId())
                .orElseThrow(() -> new MetierException("Vous n'avez pas de boutique"));
    }

    private static int limiter(int taille) { return Math.min(Math.max(taille, 1), TAILLE_MAX_PAGE); }
}
