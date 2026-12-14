package sn.isep.marche;

import sn.isep.marche.dao.*;
import sn.isep.marche.modele.Role;
import sn.isep.marche.service.*;
import sn.isep.marche.util.ConnectionPool;

import java.math.BigDecimal;
import java.sql.*;
import java.util.Map;

/** Environnement partagé des tests d'intégration (MySQL + schema.sql requis). Tout est préfixé par `token` puis nettoyé. */
final class TestEnv {
    record Acteur(Session session, long userId, long boutiqueId, String email) {}
    record Client(Session session, long userId, long adresseId, String email) {}

    static final UtilisateurDao udao = new UtilisateurDaoJdbc();
    static final BoutiqueDao bdao = new BoutiqueDaoJdbc();
    static final CategorieDao cdao = new CategorieDaoJdbc();
    static final ProduitDao pdao = new ProduitDaoJdbc();
    static final OffreDao odao = new OffreDaoJdbc();
    static final PanierDao panierDao = new PanierDaoJdbc();
    static final CommandeDao commandeDao = new CommandeDaoJdbc();
    static final PaiementDao paiementDao = new PaiementDaoJdbc();
    static final AdresseDao adresseDao = new AdresseDaoJdbc();
    static final ExpeditionDao expeditionDao = new ExpeditionDaoJdbc();
    static final AvisDao avisDao = new AvisDaoJdbc();
    static final StatistiqueDao statDao = new StatistiqueDaoJdbc();
    static final RechercheDao rechercheDao = new RechercheDaoJdbc();
    static final BigDecimal TAUX_DEFAUT = new BigDecimal("0.10");

    static ConnectionPool pool;
    static String token;
    static Session adminSession;
    static long categorieId;
    private static int compteur;

    private TestEnv() {}

    /** false si MySQL est injoignable (les tests sont alors ignorés). */
    static boolean init() {
        try {
            pool = ConnectionPool.get();
        } catch (Exception e) {
            return false;
        }
        try {
            token = "T" + System.nanoTime();
            String mail = token + "_admin@x.sn";
            long id = new AuthService(pool, udao, new Session()).inscrire("Admin " + token, mail, "motdepasse1", null);
            exec("UPDATE utilisateur SET role = 'ADMIN' WHERE id = ?", id);
            adminSession = new Session();
            new AuthService(pool, udao, adminSession).connecter(mail, "motdepasse1");
            categorieId = new CatalogueService(pool, adminSession, cdao, pdao).creerCategorie(token + "_cat", null, null);
            return true;
        } catch (Exception e) {
            throw new IllegalStateException("Initialisation des tests impossible (schema.sql exécuté ?) : " + e, e);
        }
    }

    static synchronized long creerProduit(String nom) {
        return new CatalogueService(pool, adminSession, cdao, pdao)
                .creerProduit(token + "_" + nom + "_" + (++compteur), "desc", "Marque", categorieId, Map.of());
    }

    static Acteur creerVendeurValide(String tag) {
        Session s = new Session();
        AuthService a = new AuthService(pool, udao, s);
        String mail = token + "_" + tag + "@x.sn";
        long uid = a.inscrire("Vendeur " + tag, mail, "motdepasse1", "+221 77 000 00 00");
        a.connecter(mail, "motdepasse1");
        long bid = new BoutiqueService(pool, s, bdao, udao).demanderOuverture(token + "_boutique_" + tag, "desc", "Wave 77 000 00 00");
        new BoutiqueService(pool, adminSession, bdao, udao).valider(bid);
        a.connecter(mail, "motdepasse1");   // recharge le rôle VENDEUR
        return new Acteur(s, uid, bid, mail);
    }

    static Client creerClient(String tag) {
        Session s = new Session();
        AuthService a = new AuthService(pool, udao, s);
        String mail = token + "_" + tag + "@x.sn";
        long uid = a.inscrire("Client " + tag, mail, "motdepasse1", "+221 78 000 00 00");
        a.connecter(mail, "motdepasse1");
        long adresse = new AdresseService(pool, s, adresseDao).ajouter("Rue 10, Plateau", "Dakar", "+221 78 000 00 00", true);
        return new Client(s, uid, adresse, mail);
    }

    // ---- fabriques de services ----
    static StockService stock() { return new StockService(pool, odao); }
    static OffreService offres(Session s) { return new OffreService(pool, s, odao, bdao, pdao, stock()); }
    static PanierService panier(Session s) { return new PanierService(pool, s, panierDao, odao); }
    static CommandeService commandes(Session s, PasserellePaiement g) {
        return new CommandeService(pool, s, commandeDao, panierDao, odao, bdao, cdao, adresseDao, paiementDao, g, TAUX_DEFAUT, 15);
    }
    static PaiementService paiements(Session s, PasserellePaiement g) {
        return new PaiementService(pool, s, commandeDao, paiementDao, g, commandes(s, g));
    }

    static LivraisonService livraison(Session s, Transporteur t) {
        return new LivraisonService(pool, s, expeditionDao, commandeDao, bdao, commandes(s, new PasserelleSimulee()), t);
    }
    static AvisService avis(Session s) { return new AvisService(pool, s, avisDao); }
    static ReleveService releves(Session s) { return new ReleveService(pool, s, statDao, bdao); }
    static TableauDeBordService tableauxDeBord(Session s) { return new TableauDeBordService(pool, s, statDao, bdao); }

    static RechercheService recherche() { return new RechercheService(pool, rechercheDao, cdao); }

    // ---- JDBC de test ----
    static void exec(String sql, Object... args) throws SQLException {
        try (Connection c = pool.emprunter(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            ps.executeUpdate();
        }
    }

    static Object scalaire(String sql, Object... args) throws SQLException {
        try (Connection c = pool.emprunter(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getObject(1) : null; }
        }
    }

    static long compter(String sql, Object... args) throws SQLException {
        return ((Number) scalaire(sql, args)).longValue();
    }

    static void nettoyer() throws SQLException {
        if (pool == null || token == null) return;
        String like = token + "%";
        exec("DELETE a FROM avis a JOIN utilisateur u ON u.id = a.client_id WHERE u.email LIKE ?", like);
        exec("DELETE e FROM expedition e JOIN sous_commande sc ON sc.id = e.sous_commande_id JOIN commande c ON c.id = sc.commande_id "
                + "JOIN utilisateur u ON u.id = c.client_id WHERE u.email LIKE ?", like);   // les événements partent en cascade
        String viaClient = " JOIN commande c ON c.id = %s JOIN utilisateur u ON u.id = c.client_id WHERE u.email LIKE ?";
        exec("DELETE p FROM paiement p" + String.format(viaClient, "p.commande_id"), like);
        exec("DELETE lc FROM ligne_commande lc JOIN sous_commande sc ON sc.id = lc.sous_commande_id"
                + String.format(viaClient, "sc.commande_id"), like);
        exec("DELETE sc FROM sous_commande sc" + String.format(viaClient, "sc.commande_id"), like);
        exec("DELETE c FROM commande c JOIN utilisateur u ON u.id = c.client_id WHERE u.email LIKE ?", like);
        exec("DELETE lp FROM ligne_panier lp JOIN panier p ON p.id = lp.panier_id JOIN utilisateur u ON u.id = p.client_id WHERE u.email LIKE ?", like);
        exec("DELETE p FROM panier p JOIN utilisateur u ON u.id = p.client_id WHERE u.email LIKE ?", like);
        exec("DELETE ms FROM mouvement_stock ms JOIN offre o ON o.id = ms.offre_id JOIN boutique b ON b.id = o.boutique_id WHERE b.nom LIKE ?", like);
        exec("DELETE o FROM offre o JOIN boutique b ON b.id = o.boutique_id WHERE b.nom LIKE ?", like);
        exec("DELETE FROM produit WHERE nom LIKE ?", like);
        exec("DELETE FROM categorie WHERE nom LIKE ?", like);
        exec("DELETE FROM boutique WHERE nom LIKE ?", like);
        exec("DELETE FROM utilisateur WHERE email LIKE ?", like);
    }
}
