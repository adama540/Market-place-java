package sn.isep.marche;

import org.junit.jupiter.api.*;
import sn.isep.marche.dao.*;
import sn.isep.marche.modele.*;
import sn.isep.marche.service.*;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Tx;

import java.math.BigDecimal;
import java.sql.*;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** EF-01..EF-08, RG-01, RG-02, RG-15 (nécessite MySQL + schema.sql ; sinon les tests sont ignorés). */
class ComptesEtCatalogueTest {
    record Acteur(Session session, long userId, long boutiqueId) {}

    static ConnectionPool pool;
    static String token;
    static final UtilisateurDao udao = new UtilisateurDaoJdbc();
    static final BoutiqueDao bdao = new BoutiqueDaoJdbc();
    static final CategorieDao cdao = new CategorieDaoJdbc();
    static final ProduitDao pdao = new ProduitDaoJdbc();
    static final OffreDao odao = new OffreDaoJdbc();
    static Session adminSession;
    static long categorieId, produitId;

    @BeforeAll
    static void init() throws Exception {
        try {
            pool = ConnectionPool.get();
        } catch (Exception e) {
            Assumptions.assumeTrue(false, "MySQL indisponible : tests ignorés");
        }
        token = "T" + System.nanoTime();
        String mailAdmin = token + "_admin@x.sn";
        long adminId = new AuthService(pool, udao, new Session()).inscrire("Admin " + token, mailAdmin, "motdepasse1", null);
        exec("UPDATE utilisateur SET role = 'ADMIN' WHERE id = ?", adminId);
        adminSession = new Session();
        new AuthService(pool, udao, adminSession).connecter(mailAdmin, "motdepasse1");

        CatalogueService adminCat = new CatalogueService(pool, adminSession, cdao, pdao);
        categorieId = adminCat.creerCategorie(token + "_cat", null, null);
        produitId = adminCat.creerProduit(token + "_produit", "Un produit de test", "MarqueX", categorieId,
                Map.of("couleur", "rouge"));
    }

    @AfterAll
    static void nettoyer() throws Exception {
        if (pool == null) return;
        String like = token + "%";
        exec("DELETE ms FROM mouvement_stock ms JOIN offre o ON o.id = ms.offre_id JOIN boutique b ON b.id = o.boutique_id WHERE b.nom LIKE ?", like);
        exec("DELETE o FROM offre o JOIN boutique b ON b.id = o.boutique_id WHERE b.nom LIKE ?", like);
        exec("DELETE FROM produit WHERE nom LIKE ?", like);
        exec("DELETE FROM categorie WHERE nom LIKE ?", like);
        exec("DELETE FROM boutique WHERE nom LIKE ?", like);
        exec("DELETE FROM utilisateur WHERE email LIKE ?", like);
    }

    // ---------- EF-01 / RG-15 ----------
    @Test
    void EF01_inscriptionEtConnexion_RG15_motDePasseHache() {
        Session s = new Session();
        AuthService auth = new AuthService(pool, udao, s);
        String mail = token + "_client1@x.sn";
        auth.inscrire("Awa Diop", mail, "motdepasse1", "+221 77 123 45 67");

        ValidationException doublon = assertThrows(ValidationException.class,
                () -> auth.inscrire("Autre", mail, "motdepasse1", null));
        assertEquals("email", doublon.getChamp());

        Utilisateur u = Tx.lire(pool, c -> udao.trouverParEmail(c, mail)).orElseThrow();
        assertNotEquals("motdepasse1", u.getMotDePasseHash());
        assertNotNull(u.getSel());

        assertEquals(Role.CLIENT, auth.connecter(mail, "motdepasse1").getRole());
        assertThrows(MetierException.class, () -> auth.connecter(mail, "mauvais-mot-de-passe"));
        assertThrows(ValidationException.class, () -> auth.inscrire("Bob", "pas-un-email", "motdepasse1", null));
        assertThrows(ValidationException.class, () -> auth.inscrire("Bob", token + "_b@x.sn", "court", null));
    }

    @Test
    void rolesVerifiesDansLaCoucheService() {
        Session visiteur = new Session();
        assertThrows(AccesRefuseException.class,
                () -> new BoutiqueService(pool, visiteur, bdao, udao).demanderOuverture("Boutique X", "", "Wave"));

        Acteur client = creerClient("client2");
        assertThrows(AccesRefuseException.class,
                () -> new BoutiqueService(pool, client.session(), bdao, udao).valider(client.boutiqueId()));
        assertThrows(AccesRefuseException.class,
                () -> offres(client.session()).publier(produitId, new BigDecimal("1000"), EtatOffre.NEUF, 1, 1));
    }

    // ---------- EF-02 / EF-03 / RG-01 ----------
    @Test
    void RG01_suspensionDeLaBoutiqueDesactiveToutesSesOffres() {
        Acteur v = creerVendeurValide("v1");
        OffreService os = offres(v.session());
        long o1 = os.publier(produitId, new BigDecimal("12500"), EtatOffre.NEUF, 10, 2);
        long o2 = os.publier(produitId, new BigDecimal("8000"), EtatOffre.OCCASION, 3, 1);

        int nb = new BoutiqueService(pool, adminSession, bdao, udao).suspendre(v.boutiqueId());
        assertEquals(2, nb);
        StockService ss = new StockService(pool, odao);
        assertFalse(ss.consulter(o1).isActive());
        assertFalse(ss.consulter(o2).isActive());

        // boutique suspendue : plus de publication ni d'activation
        MetierException e = assertThrows(MetierException.class,
                () -> os.changerActivation(o1, true));
        assertTrue(e.getMessage().contains("suspendue"));

        new BoutiqueService(pool, adminSession, bdao, udao).reactiver(v.boutiqueId());
        os.changerActivation(o1, true);
        assertTrue(ss.consulter(o1).isActive());
    }

    @Test
    void RG01_boutiqueNonValideeNePeutPasPublier() {
        Acteur v = creerVendeurValide("v2");
        new BoutiqueService(pool, adminSession, bdao, udao).suspendre(v.boutiqueId());
        MetierException e = assertThrows(MetierException.class,
                () -> offres(v.session()).publier(produitId, new BigDecimal("500"), EtatOffre.NEUF, 1, 1));
        assertTrue(e.getMessage().contains("validée"));
    }

    // ---------- RG-02 ----------
    @Test
    void RG02_uneSeuleOffreParProduitEtParEtat() {
        Acteur v = creerVendeurValide("v3");
        OffreService os = offres(v.session());
        os.publier(produitId, new BigDecimal("10000"), EtatOffre.NEUF, 5, 1);
        assertThrows(MetierException.class,
                () -> os.publier(produitId, new BigDecimal("9000"), EtatOffre.NEUF, 5, 1));
        assertDoesNotThrow(() -> os.publier(produitId, new BigDecimal("6000"), EtatOffre.OCCASION, 1, 1));
    }

    // ---------- RG-15 ----------
    @Test
    void RG15_unVendeurNAccedeQuAAsesPropresOffres() {
        Acteur a = creerVendeurValide("v4");
        Acteur b = creerVendeurValide("v5");
        long offreA = offres(a.session()).publier(produitId, new BigDecimal("7000"), EtatOffre.NEUF, 4, 1);

        OffreService osB = offres(b.session());
        assertThrows(AccesRefuseException.class, () -> osB.changerActivation(offreA, false));
        assertThrows(AccesRefuseException.class, () -> osB.ajusterStock(offreA, 5));
        assertDoesNotThrow(() -> offres(a.session()).ajusterStock(offreA, 5));
    }

    // ---------- EF-05 / EF-06 ----------
    @Test
    void EF05_arbreDeCategories_EF06_ficheProduit() {
        CatalogueService cat = new CatalogueService(pool, adminSession, cdao, pdao);
        long enfant = cat.creerCategorie(token + "_enfant", categorieId, new BigDecimal("0.05"));
        Categorie racine = cat.arbre().stream().filter(c -> c.getId() == categorieId).findFirst().orElseThrow();
        assertTrue(racine.getEnfants().stream().anyMatch(c -> c.getId() == enfant));

        Produit p = cat.consulterProduit(produitId).orElseThrow();
        assertEquals("rouge", p.getAttributs().get("couleur"));
        assertThrows(ValidationException.class, () -> cat.creerCategorie(token + "_x", 999_999_999L, null));
    }

    // ---------- utilitaires ----------
    static OffreService offres(Session s) {
        return new OffreService(pool, s, odao, bdao, pdao, new StockService(pool, odao));
    }

    /** Client connecté qui a demandé l'ouverture d'une boutique (statut EN_ATTENTE, rôle encore CLIENT). */
    static Acteur creerClient(String tag) {
        Session s = new Session();
        AuthService a = new AuthService(pool, udao, s);
        String mail = token + "_" + tag + "@x.sn";
        long uid = a.inscrire("Client " + tag, mail, "motdepasse1", "+221 77 000 00 00");
        a.connecter(mail, "motdepasse1");
        long bid = new BoutiqueService(pool, s, bdao, udao).demanderOuverture(token + "_boutique_" + tag, "desc", "Wave 77 000 00 00");
        return new Acteur(s, uid, bid);
    }

    /** Vendeur dont la boutique a été validée par l'administrateur (reconnexion pour recharger le rôle). */
    static Acteur creerVendeurValide(String tag) {
        Acteur c = creerClient(tag);
        new BoutiqueService(pool, adminSession, bdao, udao).valider(c.boutiqueId());
        new AuthService(pool, udao, c.session()).connecter(token + "_" + tag + "@x.sn", "motdepasse1");
        return c;
    }

    static void exec(String sql, Object... args) throws SQLException {
        try (Connection c = pool.emprunter(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            ps.executeUpdate();
        }
    }
}
