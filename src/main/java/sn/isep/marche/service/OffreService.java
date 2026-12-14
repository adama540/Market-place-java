package sn.isep.marche.service;

import sn.isep.marche.dao.BoutiqueDao;
import sn.isep.marche.dao.OffreDao;
import sn.isep.marche.dao.ProduitDao;
import sn.isep.marche.modele.*;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Tx;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;

/**
 * EF-07, EF-08 ; RG-01 (boutique validée), RG-02 (une offre par produit et par état),
 * RG-15 (un vendeur n'accède qu'à ses propres offres).
 */
public class OffreService {
    private final ConnectionPool pool;
    private final Session session;
    private final OffreDao offreDao;
    private final BoutiqueDao boutiqueDao;
    private final ProduitDao produitDao;
    private final StockService stockService;

    public OffreService(ConnectionPool pool, Session session, OffreDao offreDao, BoutiqueDao boutiqueDao,
                        ProduitDao produitDao, StockService stockService) {
        this.pool = pool;
        this.session = session;
        this.offreDao = offreDao;
        this.boutiqueDao = boutiqueDao;
        this.produitDao = produitDao;
        this.stockService = stockService;
    }

    public long publier(long produitId, BigDecimal prix, EtatOffre etat, int stockInitial, int seuilAlerte) {
        Utilisateur u = session.exiger(Role.VENDEUR);
        if (prix == null || prix.signum() <= 0) throw new ValidationException("prix", "Le prix doit être strictement positif");
        if (etat == null) throw new ValidationException("etat", "L'état de l'offre est obligatoire");
        if (stockInitial < 0) throw new ValidationException("stock", "Le stock ne peut pas être négatif");
        if (seuilAlerte < 0) throw new ValidationException("seuil", "Le seuil d'alerte ne peut pas être négatif");

        return Tx.modifierCatalogue(pool, c -> {
            Boutique b = boutiqueDuVendeur(c, u);
            if (b.getStatut() != StatutBoutique.VALIDEE)                       // RG-01
                throw new MetierException("Seule une boutique validée peut publier des offres");
            if (produitDao.trouverParId(c, produitId).isEmpty())
                throw new ValidationException("produit", "Produit introuvable");
            Offre o = new Offre();
            o.setProduitId(produitId);
            o.setBoutiqueId(b.getId());
            o.setPrix(prix.setScale(2, java.math.RoundingMode.HALF_UP));
            o.setEtat(etat);
            o.setStockPhysique(stockInitial);
            o.setSeuilAlerte(seuilAlerte);
            long id;
            try {
                id = offreDao.inserer(c, o);
            } catch (SQLIntegrityConstraintViolationException e) {             // RG-02
                throw new MetierException("Vous avez déjà publié une offre « " + etat + " » pour ce produit");
            }
            if (stockInitial > 0) offreDao.ajouterMouvement(c, id, TypeMouvement.ENTREE, stockInitial);
            return id;
        });
    }

    /** EF-08 : active ou désactive une offre ; l'activation exige une boutique validée (RG-01). */
    public void changerActivation(long offreId, boolean active) {
        Utilisateur u = session.exiger(Role.VENDEUR);
        Tx.modifierCatalogue(pool, c -> {
            Boutique b = boutiqueDuVendeur(c, u);
            offreDuVendeur(c, offreId, b);
            if (active && b.getStatut() != StatutBoutique.VALIDEE)
                throw new MetierException("Une boutique suspendue ne peut pas activer d'offres");
            offreDao.changerActive(c, offreId, active);
            return null;
        });
    }

    /** EF-13 : le vendeur ajuste le stock de SES offres (RG-15). */
    public void ajusterStock(long offreId, int delta) {
        Utilisateur u = session.exiger(Role.VENDEUR);
        Tx.lire(pool, c -> {
            offreDuVendeur(c, offreId, boutiqueDuVendeur(c, u));
            return null;
        });
        stockService.ajuster(offreId, delta);
    }

    /** EF-08 / EF-13 : liste paginée des offres du vendeur connecté (RG-15). */
    public List<LigneOffre> mesOffres(int page, int taille) {
        Utilisateur u = session.exiger(Role.VENDEUR);
        int limite = Math.min(Math.max(taille, 1), 50);
        return Tx.lire(pool, c -> offreDao.listerParBoutique(c, boutiqueDuVendeur(c, u).getId(), limite, Math.max(page, 0) * limite));
    }

    private Boutique boutiqueDuVendeur(Connection c, Utilisateur u) throws SQLException {
        return boutiqueDao.trouverParProprietaire(c, u.getId())
                .orElseThrow(() -> new MetierException("Vous n'avez pas de boutique"));
    }

    private Offre offreDuVendeur(Connection c, long offreId, Boutique b) throws SQLException {
        Offre o = offreDao.trouverParId(c, offreId).orElseThrow(() -> new MetierException("Offre introuvable : " + offreId));
        if (o.getBoutiqueId() != b.getId())                                    // RG-15
            throw new AccesRefuseException("Cette offre n'appartient pas à votre boutique");
        return o;
    }
}
