package sn.isep.marche.service;

import sn.isep.marche.dao.BoutiqueDao;
import sn.isep.marche.dao.StatistiqueDao;
import sn.isep.marche.modele.*;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Tx;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** EF-23 : relevé vendeur par période (CA brut, commissions, net à reverser). Un vendeur ne voit que ses ventes (RG-15). */
public class ReleveService {
    private final ConnectionPool pool;
    private final Session session;
    private final StatistiqueDao stats;
    private final BoutiqueDao boutiqueDao;

    public ReleveService(ConnectionPool pool, Session session, StatistiqueDao stats, BoutiqueDao boutiqueDao) {
        this.pool = pool;
        this.session = session;
        this.stats = stats;
        this.boutiqueDao = boutiqueDao;
    }

    public ReleveVendeur releve(LocalDate du, LocalDate au) {
        Utilisateur u = session.exiger(Role.VENDEUR);
        if (du == null || au == null) throw new ValidationException("periode", "La période est obligatoire");
        if (au.isBefore(du)) throw new ValidationException("periode", "La date de fin précède la date de début");
        return Tx.lire(pool, c -> {
            Boutique b = boutiqueDao.trouverParProprietaire(c, u.getId())
                    .orElseThrow(() -> new MetierException("Vous n'avez pas de boutique"));
            List<LigneReleve> lignes = stats.lignesReleve(c, b.getId(), du, au);
            BigDecimal brut = BigDecimal.ZERO, commissions = BigDecimal.ZERO;
            Set<Long> commandes = new HashSet<>();
            for (LigneReleve l : lignes) {
                brut = brut.add(l.brut());
                commissions = commissions.add(l.commission());
                commandes.add(l.commandeId());
            }
            return new ReleveVendeur(b.getNom(), du, au, commandes.size(), brut, commissions,
                    Commission.net(brut, commissions), lignes);
        });
    }
}
