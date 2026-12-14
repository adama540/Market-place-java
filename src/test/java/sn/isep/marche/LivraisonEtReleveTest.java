package sn.isep.marche;

import org.junit.jupiter.api.*;
import sn.isep.marche.TestEnv.Acteur;
import sn.isep.marche.TestEnv.Client;
import sn.isep.marche.modele.*;
import sn.isep.marche.service.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** EF-23, EF-25..EF-28, EF-31 ; RG-12, RG-13, RG-14, RG-15 (MySQL + schema.sql requis). */
class LivraisonEtReleveTest {
    static Acteur vendeurA, vendeurB;
    static Client client;

    PasserelleSimulee gateway;
    TransporteurSimule transporteur;
    PanierService panier;
    CommandeService commandes;
    PaiementService paiements;
    long offreA, offreB;

    @BeforeAll
    static void init() {
        Assumptions.assumeTrue(TestEnv.init(), "MySQL indisponible : tests ignorés");
        vendeurA = TestEnv.creerVendeurValide("livA");
        vendeurB = TestEnv.creerVendeurValide("livB");
        client = TestEnv.creerClient("livCli");
    }

    @AfterAll
    static void nettoyer() throws Exception { TestEnv.nettoyer(); }

    @BeforeEach
    void preparer() {
        gateway = new PasserelleSimulee();
        transporteur = new TransporteurSimule();
        panier = TestEnv.panier(client.session());
        commandes = TestEnv.commandes(client.session(), gateway);
        paiements = TestEnv.paiements(client.session(), gateway);
        panier.vider();
        offreA = TestEnv.offres(vendeurA.session()).publier(TestEnv.creerProduit("lA"), new BigDecimal("10000"), EtatOffre.NEUF, 10, 2);
        offreB = TestEnv.offres(vendeurB.session()).publier(TestEnv.creerProduit("lB"), new BigDecimal("5000"), EtatOffre.NEUF, 10, 2);
    }

    // ---------- EF-25, EF-26, EF-27, RG-12, RG-13, RG-15 ----------
    @Test
    void cycleDeLivraison_RG12_commandeLivreeQuandToutesLesSousCommandesLeSont() {
        long id = commandePayee();
        Commande cmd = commandes.detail(id);
        long scA = sousDe(cmd, vendeurA.boutiqueId()).getId();
        long scB = sousDe(cmd, vendeurB.boutiqueId()).getId();
        String numA = "TRK-A-" + System.nanoTime(), numB = "TRK-B-" + System.nanoTime();
        LivraisonService livA = TestEnv.livraison(vendeurA.session(), transporteur);
        LivraisonService livB = TestEnv.livraison(vendeurB.session(), transporteur);

        assertThrows(MetierException.class, () -> livA.creerExpedition(scA, "DHL", numA));       // pas encore en préparation
        TestEnv.commandes(vendeurA.session(), gateway).preparer(scA);
        TestEnv.commandes(vendeurB.session(), gateway).preparer(scB);
        assertThrows(AccesRefuseException.class, () -> livB.creerExpedition(scA, "UPS", "X-" + System.nanoTime())); // RG-15
        assertThrows(ValidationException.class, () -> livA.creerExpedition(scA, "", numA));

        livA.creerExpedition(scA, "DHL", numA);
        assertThrows(MetierException.class, () -> livA.creerExpedition(scA, "DHL", "AUTRE-" + System.nanoTime())); // déjà expédiée
        livB.creerExpedition(scB, "UPS", numB);
        assertEquals(StatutCommande.EXPEDIEE, commandes.detail(id).getStatut());

        assertEquals(Optional.of(StatutSuivi.EN_TRANSIT), livA.actualiserSuivi(numA));
        assertEquals(Optional.of(StatutSuivi.LIVREE), livA.actualiserSuivi(numA));
        assertTrue(livA.actualiserSuivi(numA).isEmpty());                                         // plus rien après la livraison
        assertEquals(StatutCommande.EXPEDIEE, commandes.detail(id).getStatut());                  // B pas encore livrée

        livB.actualiserSuivi(numB);
        livB.actualiserSuivi(numB);
        assertEquals(StatutCommande.LIVREE, commandes.detail(id).getStatut());                    // RG-12

        Expedition e = TestEnv.livraison(client.session(), transporteur).suivi(scA).orElseThrow();   // EF-27
        assertEquals("DHL", e.getTransporteur());
        assertEquals(List.of(StatutSuivi.PREPAREE, StatutSuivi.EXPEDIEE, StatutSuivi.EN_TRANSIT, StatutSuivi.LIVREE),
                e.getEvenements().stream().map(EvenementSuivi::getStatut).toList());

        Client autre = TestEnv.creerClient("livCli2");
        assertThrows(AccesRefuseException.class, () -> TestEnv.livraison(autre.session(), transporteur).suivi(scA));
    }

    @Test
    void echecDeLivraison_laSousCommandeResteExpediee() {
        long id = commandePayee();
        long scA = sousDe(commandes.detail(id), vendeurA.boutiqueId()).getId();
        String num = "TRK-F-" + System.nanoTime();
        LivraisonService liv = TestEnv.livraison(vendeurA.session(), transporteur);
        TestEnv.commandes(vendeurA.session(), gateway).preparer(scA);
        liv.creerExpedition(scA, "DHL", num);

        transporteur.simulerEchec(num);
        assertEquals(Optional.of(StatutSuivi.ECHEC), liv.actualiserSuivi(num));
        assertTrue(liv.actualiserSuivi(num).isEmpty());
        assertEquals(StatutSousCommande.EXPEDIEE, sousDe(commandes.detail(id), vendeurA.boutiqueId()).getStatut());
    }

    @Test
    void actualiserTousLesColisEnCours() {
        long id = commandePayee();
        long scA = sousDe(commandes.detail(id), vendeurA.boutiqueId()).getId();
        LivraisonService liv = TestEnv.livraison(vendeurA.session(), transporteur);
        TestEnv.commandes(vendeurA.session(), gateway).preparer(scA);
        liv.creerExpedition(scA, "DHL", "TRK-T-" + System.nanoTime());
        assertTrue(liv.actualiserTousLesColis() >= 1);
    }

    // ---------- EF-28, RG-14 ----------
    @Test
    void RG14_avisSeulementSurUnArticleRecuEtUneSeuleFois() {
        long id = commandePayee();
        Commande cmd = commandes.detail(id);
        SousCommande scA = sousDe(cmd, vendeurA.boutiqueId());
        long ligneA = scA.getLignes().get(0).getId();
        long ligneB = sousDe(cmd, vendeurB.boutiqueId()).getLignes().get(0).getId();
        AvisService avis = TestEnv.avis(client.session());

        assertThrows(MetierException.class, () -> avis.laisserAvis(ligneA, 5, "Top"));            // pas encore livré
        livrer(scA.getId(), vendeurA);

        assertThrows(ValidationException.class, () -> avis.laisserAvis(ligneA, 6, "Trop"));
        assertThrows(ValidationException.class, () -> avis.laisserAvis(ligneA, 0, "Nul"));
        avis.laisserAvis(ligneA, 5, "Très bien");
        assertThrows(MetierException.class, () -> avis.laisserAvis(ligneA, 4, "Encore"));          // une seule fois par ligne
        assertThrows(MetierException.class, () -> avis.laisserAvis(ligneB, 4, "Pas livré"));       // B pas livrée
        Client autre = TestEnv.creerClient("livCli3");
        assertThrows(AccesRefuseException.class, () -> TestEnv.avis(autre.session()).laisserAvis(ligneA, 1, "Pas à moi"));

        assertEquals(5.0, avis.noteMoyenne(offreA).orElseThrow(), 0.001);
        assertEquals(1, avis.avisDeLOffre(offreA, 0, 10).size());
        assertTrue(avis.noteMoyenne(offreB).isEmpty());
    }

    // ---------- EF-23, EF-31 ----------
    @Test
    void EF23_releveVendeur_EF31_tableauxDeBord() {
        Acteur r = TestEnv.creerVendeurValide("livR");
        long offre = TestEnv.offres(r.session()).publier(TestEnv.creerProduit("rel"), new BigDecimal("10000"), EtatOffre.NEUF, 10, 20);

        acheter(offre, 2, true);                       // vendue : 20 000
        acheter(offre, 1, true);                       // vendue : 10 000
        acheter(offre, 1, false);                      // non payée : exclue
        long annulee = acheter(offre, 1, true);        // payée puis annulée : exclue
        commandes.annuler(annulee);

        LocalDate aujourdhui = LocalDate.now();
        ReleveService releves = TestEnv.releves(r.session());
        ReleveVendeur rel = releves.releve(aujourdhui.minusDays(1), aujourdhui.plusDays(1));
        assertMontant("30000", rel.chiffreAffairesBrut());
        assertMontant("3000.00", rel.commissions());                  // 10 % par défaut
        assertMontant("27000.00", rel.netAReverser());
        assertEquals(2, rel.nbSousCommandes());
        assertEquals(2, rel.lignes().size());

        assertMontant("0", releves.releve(aujourdhui.minusDays(30), aujourdhui.minusDays(20)).chiffreAffairesBrut());
        assertThrows(ValidationException.class, () -> releves.releve(aujourdhui, aujourdhui.minusDays(1)));
        assertThrows(AccesRefuseException.class,
                () -> TestEnv.releves(client.session()).releve(aujourdhui, aujourdhui));          // RG-15 : réservé aux vendeurs

        TableauDeBordVendeur tb = TestEnv.tableauxDeBord(r.session()).vendeur();
        assertEquals(2, tb.sousCommandesATraiter());
        assertTrue(tb.offresSousSeuil().stream().anyMatch(a -> a.offreId() == offre));            // seuil 20 > stock disponible
        assertMontant("30000", tb.chiffreAffairesDuMois());

        TableauDeBordAdmin ta = TestEnv.tableauxDeBord(TestEnv.adminSession).admin();
        assertTrue(ta.commissionsPercuesDuMois().compareTo(new BigDecimal("3000")) >= 0);
        assertTrue(ta.boutiquesAValider() >= 0);
    }

    // ---------- utilitaires ----------
    /** Commande payée contenant 1 offre de A et 1 offre de B. */
    long commandePayee() {
        panier.ajouter(offreA, 1);
        panier.ajouter(offreB, 1);
        long id = commandes.validerPanier(client.adresseId());
        assertEquals(ResultatPaiement.REUSSI, paiements.payer(id));
        return id;
    }

    long acheter(long offre, int quantite, boolean payer) {
        panier.ajouter(offre, quantite);
        long id = commandes.validerPanier(client.adresseId());
        if (payer) paiements.payer(id);
        return id;
    }

    /** Prépare, expédie et livre la sous-commande d'un vendeur. */
    void livrer(long sousCommandeId, Acteur vendeur) {
        String num = "TRK-L-" + System.nanoTime();
        LivraisonService liv = TestEnv.livraison(vendeur.session(), transporteur);
        TestEnv.commandes(vendeur.session(), gateway).preparer(sousCommandeId);
        liv.creerExpedition(sousCommandeId, "DHL", num);
        liv.actualiserSuivi(num);
        liv.actualiserSuivi(num);
    }

    static SousCommande sousDe(Commande cmd, long boutiqueId) {
        return cmd.getSousCommandes().stream().filter(s -> s.getBoutiqueId() == boutiqueId).findFirst().orElseThrow();
    }

    static void assertMontant(String attendu, BigDecimal reel) {
        assertEquals(0, new BigDecimal(attendu).compareTo(reel), "attendu " + attendu + " mais obtenu " + reel);
    }
}
