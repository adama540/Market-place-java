package sn.isep.marche.ui;

import sn.isep.marche.dao.*;
import sn.isep.marche.service.*;
import sn.isep.marche.util.Config;
import sn.isep.marche.util.ConnectionPool;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Assemble les DAO et les services autour d'UNE session (utilisateur connecté) et lance les tâches de fond. */
public final class Contexte {
    private static final Logger LOG = Logger.getLogger(Contexte.class.getName());

    public final ConnectionPool pool;
    public final Session session = new Session();
    public final PasserelleSimulee passerelle = new PasserelleSimulee();
    public final TransporteurSimule transporteur = new TransporteurSimule();

    public final AuthService auth;
    public final BoutiqueService boutiques;
    public final CatalogueService catalogue;
    public final OffreService offres;
    public final RechercheService recherche;
    public final AdresseService adresses;
    public final PanierService panier;
    public final CommandeService commandes;
    public final PaiementService paiements;
    public final LivraisonService livraison;
    public final AvisService avis;
    public final ReleveService releves;
    public final TableauDeBordService tableauxDeBord;
    public final DocumentService documents;

    private final ScheduledExecutorService planificateur = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "taches-de-fond");
        t.setDaemon(true);
        return t;
    });

    public Contexte() throws SQLException {
        pool = ConnectionPool.get();
        UtilisateurDao udao = new UtilisateurDaoJdbc();
        BoutiqueDao bdao = new BoutiqueDaoJdbc();
        CategorieDao cdao = new CategorieDaoJdbc();
        ProduitDao pdao = new ProduitDaoJdbc();
        OffreDao odao = new OffreDaoJdbc();
        PanierDao panierDao = new PanierDaoJdbc();
        CommandeDao commandeDao = new CommandeDaoJdbc();
        PaiementDao paiementDao = new PaiementDaoJdbc();
        AdresseDao adresseDao = new AdresseDaoJdbc();
        ExpeditionDao expeditionDao = new ExpeditionDaoJdbc();
        AvisDao avisDao = new AvisDaoJdbc();
        StatistiqueDao statDao = new StatistiqueDaoJdbc();
        RechercheDao rechercheDao = new RechercheDaoJdbc();
        DocumentDao documentDao = new DocumentDaoJdbc();

        BigDecimal tauxDefaut = new BigDecimal(Config.get("commission.defaut").trim());
        int expiration = Config.getInt("commande.expiration.minutes");

        auth = new AuthService(pool, udao, session);
        boutiques = new BoutiqueService(pool, session, bdao, udao);
        catalogue = new CatalogueService(pool, session, cdao, pdao);
        StockService stocks = new StockService(pool, odao);
        offres = new OffreService(pool, session, odao, bdao, pdao, stocks);
        recherche = new RechercheService(pool, rechercheDao, cdao);
        adresses = new AdresseService(pool, session, adresseDao);
        panier = new PanierService(pool, session, panierDao, odao);
        commandes = new CommandeService(pool, session, commandeDao, panierDao, odao, bdao, cdao, adresseDao,
                paiementDao, passerelle, tauxDefaut, expiration);
        paiements = new PaiementService(pool, session, commandeDao, paiementDao, passerelle, commandes);
        livraison = new LivraisonService(pool, session, expeditionDao, commandeDao, bdao, commandes, transporteur);
        avis = new AvisService(pool, session, avisDao);
        releves = new ReleveService(pool, session, statDao, bdao);
        tableauxDeBord = new TableauDeBordService(pool, session, statDao, bdao);
        documents = new DocumentService(pool, session, commandeDao, documentDao, bdao, expeditionDao);
    }

    /** RG-06 : expiration des commandes impayées (chaque minute) ; EF-26 : avancement du suivi des colis (toutes les 20 s). */
    public void demarrerTachesDeFond() {
        planificateur.scheduleWithFixedDelay(() -> securise(() -> commandes.expirerCommandesImpayees()), 30, 60, TimeUnit.SECONDS);
        planificateur.scheduleWithFixedDelay(() -> securise(() -> livraison.actualiserTousLesColis()), 15, 20, TimeUnit.SECONDS);
    }

    private static void securise(Runnable r) {
        try { r.run(); } catch (RuntimeException e) { LOG.log(Level.WARNING, "Tâche de fond en échec", e); }
    }

    public void arreter() {
        planificateur.shutdownNow();
        pool.fermer();
    }
}
