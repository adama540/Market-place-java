package sn.isep.marche.service;

import sn.isep.marche.dao.CategorieDao;
import sn.isep.marche.dao.RechercheDao;
import sn.isep.marche.modele.*;
import sn.isep.marche.util.CacheCatalogue;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Tx;

import java.math.BigDecimal;
import java.util.*;

/**
 * Module C : recherche plein texte (EF-09), filtres combinables (EF-10), facettes avec comptages (EF-11),
 * tri et pagination obligatoire (EF-12). Accessible au visiteur (aucune session requise).
 * Les comptages de facettes, l'arbre des catégories et les fiches sont mis en cache (CacheCatalogue).
 */
public class RechercheService {
    public static final int TAILLE_MAX = 50;

    private final ConnectionPool pool;
    private final RechercheDao rechercheDao;
    private final CategorieDao categorieDao;

    public RechercheService(ConnectionPool pool, RechercheDao rechercheDao, CategorieDao categorieDao) {
        this.pool = pool;
        this.rechercheDao = rechercheDao;
        this.categorieDao = categorieDao;
    }

    public ResultatRecherche rechercher(CritereRecherche k) {
        valider(k);
        List<Long> categorieIds = k.getCategorieId() == null ? null : descendants(k.getCategorieId());
        RechercheDao.Page page = Tx.lire(pool, c -> rechercheDao.rechercher(c, k, categorieIds));
        RechercheDao.Facettes facettes = CacheCatalogue.FACETTES.get("f:" + k.cleFacettes(),
                () -> Tx.lire(pool, c -> rechercheDao.facettes(c, k, categorieIds)));
        return new ResultatRecherche(page.resultats(), page.total(), facettes.facettes(), facettes.prixMin(),
                facettes.prixMax(), k.getPage(), k.getTaille(), page.curseurSuivant());
    }

    public FicheOffre ficheOffre(long offreId) {
        FicheOffre fiche = CacheCatalogue.FICHES.get("o:" + offreId,
                () -> Tx.lire(pool, c -> rechercheDao.ficheOffre(c, offreId)).orElse(null));
        if (fiche == null) throw new MetierException("Offre introuvable : " + offreId);
        return fiche;
    }

    /** La catégorie et tous ses descendants (EF-05 : arbre de catégories). */
    private List<Long> descendants(long categorieId) {
        List<Categorie> toutes = CacheCatalogue.ARBRE.get("plat", () -> Tx.lire(pool, categorieDao::listerToutes));
        Map<Long, List<Long>> enfants = new HashMap<>();
        for (Categorie c : toutes)
            if (c.getParentId() != null) enfants.computeIfAbsent(c.getParentId(), x -> new ArrayList<>()).add(c.getId());
        List<Long> resultat = new ArrayList<>();
        Deque<Long> pile = new ArrayDeque<>(List.of(categorieId));
        while (!pile.isEmpty()) {
            long id = pile.pop();
            resultat.add(id);
            for (long e : enfants.getOrDefault(id, List.of())) pile.push(e);
        }
        return resultat;
    }

    private static void valider(CritereRecherche k) {
        if (k.getTexte() != null && k.getTexte().length() > 100)
            throw new ValidationException("texte", "La recherche ne peut pas dépasser 100 caractères");
        BigDecimal min = k.getPrixMin(), max = k.getPrixMax();
        if ((min != null && min.signum() < 0) || (max != null && max.signum() < 0))
            throw new ValidationException("prix", "Les prix ne peuvent pas être négatifs");
        if (min != null && max != null && min.compareTo(max) > 0)
            throw new ValidationException("prix", "Le prix minimum dépasse le prix maximum");
        if (k.getNoteMin() != null && (k.getNoteMin() < 1 || k.getNoteMin() > 5))
            throw new ValidationException("note", "La note minimale doit être comprise entre 1 et 5");
        if (k.getCurseur() != null && k.getTri() == Tri.PERTINENCE)
            throw new ValidationException("tri", "La pagination par curseur n'est pas disponible pour le tri par pertinence");
        k.page(Math.max(k.getPage(), 0));
        k.taille(Math.min(Math.max(k.getTaille(), 1), TAILLE_MAX));   // EF-12 : taille maximale 50
    }
}
