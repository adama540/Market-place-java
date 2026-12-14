package sn.isep.marche.service;

import sn.isep.marche.dao.AvisDao;
import sn.isep.marche.modele.*;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Tx;

import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.Optional;

/** EF-28 ; RG-14 : avis seulement sur une offre reçue (sous-commande LIVREE), une fois par ligne de commande. */
public class AvisService {
    private final ConnectionPool pool;
    private final Session session;
    private final AvisDao avisDao;

    public AvisService(ConnectionPool pool, Session session, AvisDao avisDao) {
        this.pool = pool;
        this.session = session;
        this.avisDao = avisDao;
    }

    public long laisserAvis(long ligneCommandeId, int note, String commentaire) {
        Utilisateur u = session.exiger(Role.CLIENT);
        if (note < 1 || note > 5) throw new ValidationException("note", "La note doit être comprise entre 1 et 5");
        return Tx.modifierCatalogue(pool, c -> {
            AvisDao.ContexteLigne ctx = avisDao.trouverContexteLigne(c, ligneCommandeId)
                    .orElseThrow(() -> new MetierException("Ligne de commande introuvable"));
            if (ctx.clientId() != u.getId()) throw new AccesRefuseException("Cet article ne figure pas dans vos commandes");
            if (ctx.statutSousCommande() != StatutSousCommande.LIVREE)                    // RG-14
                throw new MetierException("Vous ne pouvez donner votre avis qu'après avoir reçu l'article");
            Avis a = new Avis();
            a.setLigneCommandeId(ligneCommandeId);
            a.setOffreId(ctx.offreId());
            a.setClientId(u.getId());
            a.setNote(note);
            a.setCommentaire(commentaire == null || commentaire.isBlank() ? null : commentaire.trim());
            try {
                return avisDao.inserer(c, a);
            } catch (SQLIntegrityConstraintViolationException e) {                        // RG-14 : une seule fois
                throw new MetierException("Vous avez déjà donné votre avis sur cet article");
            }
        });
    }

    public List<Avis> avisDeLOffre(long offreId, int page, int taille) {
        int limite = Math.min(Math.max(taille, 1), 50);
        return Tx.lire(pool, c -> avisDao.listerParOffre(c, offreId, limite, Math.max(page, 0) * limite));
    }

    public Optional<Double> noteMoyenne(long offreId) {
        return Tx.lire(pool, c -> avisDao.noteMoyenne(c, offreId));
    }
}
