package sn.isep.marche.service;

import sn.isep.marche.dao.BoutiqueDao;
import sn.isep.marche.dao.UtilisateurDao;
import sn.isep.marche.modele.*;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Tx;

import java.math.BigDecimal;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;

/** EF-02, EF-03 ; RG-01 (suspension => offres désactivées) ; paramétrage du taux propre au vendeur (RG-08). */
public class BoutiqueService {
    private final ConnectionPool pool;
    private final Session session;
    private final BoutiqueDao boutiqueDao;
    private final UtilisateurDao utilisateurDao;

    public BoutiqueService(ConnectionPool pool, Session session, BoutiqueDao boutiqueDao, UtilisateurDao utilisateurDao) {
        this.pool = pool;
        this.session = session;
        this.boutiqueDao = boutiqueDao;
        this.utilisateurDao = utilisateurDao;
    }

    /** EF-02 : demande d'ouverture ; la boutique est créée au statut EN_ATTENTE. */
    public long demanderOuverture(String nom, String description, String reversement) {
        Utilisateur u = session.exiger(Role.CLIENT, Role.VENDEUR);
        if (nom == null || nom.trim().length() < 3) throw new ValidationException("nom", "Le nom de la boutique doit contenir au moins 3 caractères");
        if (reversement == null || reversement.isBlank()) throw new ValidationException("reversement", "Les coordonnées de reversement sont obligatoires");

        Boutique b = new Boutique();
        b.setProprietaireId(u.getId());
        b.setNom(nom.trim());
        b.setDescription(description);
        b.setReversement(reversement.trim());

        return Tx.modifierCatalogue(pool, c -> {
            if (boutiqueDao.trouverParProprietaire(c, u.getId()).isPresent())
                throw new MetierException("Vous possédez déjà une boutique");
            try {
                return boutiqueDao.inserer(c, b);
            } catch (SQLIntegrityConstraintViolationException e) {
                throw new ValidationException("nom", "Ce nom de boutique est déjà pris");
            }
        });
    }

    /** EF-03 : validation ; le propriétaire devient VENDEUR (il doit se reconnecter). */
    public void valider(long boutiqueId) {
        session.exiger(Role.ADMIN);
        Tx.modifierCatalogue(pool, c -> {
            Boutique b = charger(c, boutiqueId);
            b.valider();
            boutiqueDao.changerStatut(c, b.getId(), b.getStatut());
            utilisateurDao.changerRole(c, b.getProprietaireId(), Role.VENDEUR);
            return null;
        });
    }

    /** RG-01 : suspend la boutique ET désactive toutes ses offres. Renvoie le nombre d'offres désactivées. */
    public int suspendre(long boutiqueId) {
        session.exiger(Role.ADMIN);
        return Tx.modifierCatalogue(pool, c -> {
            Boutique b = charger(c, boutiqueId);
            b.suspendre();
            boutiqueDao.changerStatut(c, b.getId(), b.getStatut());
            return boutiqueDao.desactiverOffres(c, b.getId());
        });
    }

    /** Réactive la boutique ; ses offres restent désactivées, le vendeur les réactive une à une. */
    public void reactiver(long boutiqueId) {
        session.exiger(Role.ADMIN);
        Tx.modifierCatalogue(pool, c -> {
            Boutique b = charger(c, boutiqueId);
            b.reactiver();
            boutiqueDao.changerStatut(c, b.getId(), b.getStatut());
            return null;
        });
    }

    /** Taux de commission propre au vendeur (null = retirer le taux propre). */
    public void parametrerCommission(long boutiqueId, BigDecimal taux) {
        session.exiger(Role.ADMIN);
        verifierTaux(taux);
        Tx.modifierCatalogue(pool, c -> {
            charger(c, boutiqueId);
            boutiqueDao.changerTaux(c, boutiqueId, taux);
            return null;
        });
    }

    /** Boutique de l'utilisateur connecté (vide s'il n'en a pas demandé). */
    public java.util.Optional<Boutique> maBoutique() {
        Utilisateur u = session.exiger(Role.CLIENT, Role.VENDEUR);
        return Tx.lire(pool, c -> boutiqueDao.trouverParProprietaire(c, u.getId()));
    }

    public List<Boutique> boutiquesParStatut(StatutBoutique statut) {
        session.exiger(Role.ADMIN);
        return Tx.lire(pool, c -> boutiqueDao.listerParStatut(c, statut));
    }

    static void verifierTaux(BigDecimal taux) {
        if (taux != null && (taux.signum() < 0 || taux.compareTo(BigDecimal.ONE) > 0))
            throw new ValidationException("taux", "Le taux doit être compris entre 0 et 1 (ex. 0.10 pour 10 %)");
    }

    private Boutique charger(java.sql.Connection c, long id) throws java.sql.SQLException {
        return boutiqueDao.trouverParId(c, id).orElseThrow(() -> new MetierException("Boutique introuvable : " + id));
    }
}
