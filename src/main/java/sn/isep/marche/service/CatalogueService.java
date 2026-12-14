package sn.isep.marche.service;

import sn.isep.marche.dao.CategorieDao;
import sn.isep.marche.dao.ProduitDao;
import sn.isep.marche.modele.*;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Tx;

import java.math.BigDecimal;
import java.util.*;

/** EF-05 (arbre de catégories), EF-06 (fiche produit), taux de commission par catégorie (RG-08). */
public class CatalogueService {
    private final ConnectionPool pool;
    private final Session session;
    private final CategorieDao categorieDao;
    private final ProduitDao produitDao;

    public CatalogueService(ConnectionPool pool, Session session, CategorieDao categorieDao, ProduitDao produitDao) {
        this.pool = pool;
        this.session = session;
        this.categorieDao = categorieDao;
        this.produitDao = produitDao;
    }

    public long creerCategorie(String nom, Long parentId, BigDecimal tauxCommission) {
        session.exiger(Role.ADMIN);
        if (nom == null || nom.isBlank()) throw new ValidationException("nom", "Le nom de la catégorie est obligatoire");
        BoutiqueService.verifierTaux(tauxCommission);
        Categorie cat = new Categorie();
        cat.setNom(nom.trim());
        cat.setParentId(parentId);
        cat.setTauxCommission(tauxCommission);
        return Tx.modifierCatalogue(pool, c -> {
            if (parentId != null && categorieDao.trouverParId(c, parentId).isEmpty())
                throw new ValidationException("parent", "Catégorie parente introuvable");
            return categorieDao.inserer(c, cat);
        });
    }

    public void parametrerCommission(long categorieId, BigDecimal taux) {
        session.exiger(Role.ADMIN);
        BoutiqueService.verifierTaux(taux);
        Tx.modifierCatalogue(pool, c -> {
            if (categorieDao.trouverParId(c, categorieId).isEmpty()) throw new MetierException("Catégorie introuvable");
            categorieDao.changerTaux(c, categorieId, taux);
            return null;
        });
    }

    /** Arbre complet : renvoie les catégories racines, chacune avec ses enfants (récursif). */
    public List<Categorie> arbre() {
        List<Categorie> toutes = Tx.lire(pool, categorieDao::listerToutes);
        Map<Long, Categorie> parId = new HashMap<>();
        for (Categorie c : toutes) parId.put(c.getId(), c);
        List<Categorie> racines = new ArrayList<>();
        for (Categorie c : toutes) {
            Categorie parent = c.getParentId() == null ? null : parId.get(c.getParentId());
            if (parent == null) racines.add(c); else parent.getEnfants().add(c);
        }
        return racines;
    }

    /** EF-06 : un vendeur ou l'administrateur crée une fiche produit. */
    public long creerProduit(String nom, String description, String marque, long categorieId, Map<String, String> attributs) {
        session.exiger(Role.VENDEUR, Role.ADMIN);
        if (nom == null || nom.isBlank()) throw new ValidationException("nom", "Le nom du produit est obligatoire");
        Produit p = new Produit();
        p.setNom(nom.trim());
        p.setDescription(description);
        p.setMarque(marque);
        p.setCategorieId(categorieId);
        if (attributs != null) p.getAttributs().putAll(attributs);
        return Tx.modifierCatalogue(pool, c -> {
            if (categorieDao.trouverParId(c, categorieId).isEmpty())
                throw new ValidationException("categorie", "Catégorie introuvable");
            return produitDao.inserer(c, p);
        });
    }

    /** Aide au vendeur : retrouver un produit existant par son nom avant de publier une offre (EF-07). */
    public List<Produit> rechercherProduits(String texte, int limite) {
        session.exiger(Role.VENDEUR, Role.ADMIN);
        String t = texte == null ? "" : texte.trim();
        return Tx.lire(pool, c -> produitDao.rechercherParNom(c, t, Math.min(Math.max(limite, 1), 50)));
    }

    public Optional<Produit> consulterProduit(long id) {
        return Tx.lire(pool, c -> produitDao.trouverParId(c, id));
    }
}
