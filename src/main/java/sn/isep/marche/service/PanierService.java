package sn.isep.marche.service;

import sn.isep.marche.dao.OffreDao;
import sn.isep.marche.dao.PanierDao;
import sn.isep.marche.modele.*;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Tx;

import java.math.BigDecimal;
import java.util.List;

/** EF-16 : panier multi-vendeurs ; RG-04 : la quantité ne peut pas dépasser le stock disponible. */
public class PanierService {
    private final ConnectionPool pool;
    private final Session session;
    private final PanierDao panierDao;
    private final OffreDao offreDao;

    public PanierService(ConnectionPool pool, Session session, PanierDao panierDao, OffreDao offreDao) {
        this.pool = pool;
        this.session = session;
        this.panierDao = panierDao;
        this.offreDao = offreDao;
    }

    /** Ajoute `quantite` unités (cumulées avec celles déjà dans le panier). */
    public void ajouter(long offreId, int quantite) {
        Utilisateur u = session.exiger(Role.CLIENT);
        if (quantite <= 0) throw new ValidationException("quantite", "La quantité doit être strictement positive");
        Tx.executer(pool, c -> {
            long panierId = panierDao.obtenirOuCreer(c, u.getId());
            fixer(c, panierId, offreId, panierDao.quantiteDansPanier(c, panierId, offreId) + quantite);
            return null;
        });
    }

    /** Définit la quantité d'une ligne ; 0 retire la ligne. */
    public void modifierQuantite(long offreId, int quantite) {
        Utilisateur u = session.exiger(Role.CLIENT);
        if (quantite < 0) throw new ValidationException("quantite", "La quantité ne peut pas être négative");
        Tx.executer(pool, c -> {
            long panierId = panierDao.obtenirOuCreer(c, u.getId());
            if (quantite == 0) panierDao.retirer(c, panierId, offreId);
            else fixer(c, panierId, offreId, quantite);
            return null;
        });
    }

    public void retirer(long offreId) { modifierQuantite(offreId, 0); }

    public void vider() {
        Utilisateur u = session.exiger(Role.CLIENT);
        Tx.executer(pool, c -> { panierDao.vider(c, panierDao.obtenirOuCreer(c, u.getId())); return null; });
    }

    public List<LignePanier> consulter() {
        Utilisateur u = session.exiger(Role.CLIENT);
        return Tx.executer(pool, c -> panierDao.lignes(c, panierDao.obtenirOuCreer(c, u.getId())));
    }

    public static BigDecimal total(List<LignePanier> lignes) {
        BigDecimal t = BigDecimal.ZERO;
        for (LignePanier l : lignes) t = t.add(l.sousTotal());
        return t;
    }

    private void fixer(java.sql.Connection c, long panierId, long offreId, int quantite) throws java.sql.SQLException {
        Offre o = offreDao.trouverParId(c, offreId).orElseThrow(() -> new MetierException("Offre introuvable"));
        if (!o.isActive()) throw new MetierException("Cette offre n'est plus disponible");
        if (quantite > o.stockDisponible())                                   // RG-04
            throw new StockInsuffisantException(offreId, quantite, o.stockDisponible());
        panierDao.definirQuantite(c, panierId, offreId, quantite);
    }
}
