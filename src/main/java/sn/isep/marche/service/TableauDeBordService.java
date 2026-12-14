package sn.isep.marche.service;

import sn.isep.marche.dao.BoutiqueDao;
import sn.isep.marche.dao.StatistiqueDao;
import sn.isep.marche.modele.*;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Tx;

import java.time.LocalDate;

/** EF-31 : tableaux de bord vendeur et administrateur. */
public class TableauDeBordService {
    private final ConnectionPool pool;
    private final Session session;
    private final StatistiqueDao stats;
    private final BoutiqueDao boutiqueDao;

    public TableauDeBordService(ConnectionPool pool, Session session, StatistiqueDao stats, BoutiqueDao boutiqueDao) {
        this.pool = pool;
        this.session = session;
        this.stats = stats;
        this.boutiqueDao = boutiqueDao;
    }

    public TableauDeBordVendeur vendeur() {
        Utilisateur u = session.exiger(Role.VENDEUR);
        LocalDate aujourdhui = LocalDate.now();
        return Tx.lire(pool, c -> {
            Boutique b = boutiqueDao.trouverParProprietaire(c, u.getId())
                    .orElseThrow(() -> new MetierException("Vous n'avez pas de boutique"));
            int aTraiter = stats.compterSousCommandes(c, b.getId(), StatutSousCommande.PAYEE)
                    + stats.compterSousCommandes(c, b.getId(), StatutSousCommande.EN_PREPARATION);
            return new TableauDeBordVendeur(aTraiter, stats.offresSousSeuil(c, b.getId()),
                    stats.chiffreAffaires(c, b.getId(), aujourdhui.withDayOfMonth(1), aujourdhui));
        });
    }

    public TableauDeBordAdmin admin() {
        session.exiger(Role.ADMIN);
        LocalDate aujourdhui = LocalDate.now();
        return Tx.lire(pool, c -> new TableauDeBordAdmin(
                boutiqueDao.listerParStatut(c, StatutBoutique.EN_ATTENTE).size(),
                stats.commissionsPercues(c, aujourdhui.withDayOfMonth(1), aujourdhui)));
    }
}
