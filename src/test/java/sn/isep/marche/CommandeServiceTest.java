package sn.isep.marche;

import org.junit.jupiter.api.*;
import sn.isep.marche.TestEnv.Acteur;
import sn.isep.marche.TestEnv.Client;
import sn.isep.marche.modele.*;
import sn.isep.marche.service.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** EF-16..EF-24 ; RG-04..RG-13 (MySQL + schema.sql requis ; sinon les tests sont ignorés). */
class CommandeServiceTest {
    static Acteur vendeurA, vendeurB;
    static Client client;

    PasserelleSimulee gateway;
    PanierService panier;
    CommandeService commandes;
    PaiementService paiements;
    long offreA, offreB;        // offreA : 10 000 FCFA, stock 10 (vendeur A) ; offreB : 5 000 FCFA, stock 10 (vendeur B)

    @BeforeAll
    static void init() {
        Assumptions.assumeTrue(TestEnv.init(), "MySQL indisponible : tests ignorés");
        vendeurA = TestEnv.creerVendeurValide("vendA");
        vendeurB = TestEnv.creerVendeurValide("vendB");
        client = TestEnv.creerClient("cli1");
    }

    @AfterAll
    static void nettoyer() throws Exception { TestEnv.nettoyer(); }

    @BeforeEach
    void preparer() {
        gateway = new PasserelleSimulee();
        panier = TestEnv.panier(client.session());
        commandes = TestEnv.commandes(client.session(), gateway);
        paiements = TestEnv.paiements(client.session(), gateway);
        panier.vider();
        offreA = TestEnv.offres(vendeurA.session()).publier(TestEnv.creerProduit("pA"), new BigDecimal("10000"), EtatOffre.NEUF, 10, 2);
        offreB = TestEnv.offres(vendeurB.session()).publier(TestEnv.creerProduit("pB"), new BigDecimal("5000"), EtatOffre.NEUF, 10, 2);
    }

    // ---------- EF-16, RG-04 ----------
    @Test
    void EF16_RG04_panierEtQuantiteMaximale() {
        panier.ajouter(offreA, 2);
        panier.ajouter(offreB, 1);
        List<LignePanier> lignes = panier.consulter();
        assertEquals(2, lignes.size());
        assertMontant("25000", PanierService.total(lignes));

        assertThrows(StockInsuffisantException.class, () -> panier.ajouter(offreA, 9));   // 2 + 9 > 10
        panier.modifierQuantite(offreA, 10);                                               // exactement le stock : accepté
        assertThrows(StockInsuffisantException.class, () -> panier.modifierQuantite(offreA, 11));
        panier.retirer(offreA);
        assertEquals(1, panier.consulter().size());
    }

    // ---------- EF-17, RG-05, RG-08, RG-09 ----------
    @Test
    void EF17_commandeMultiVendeurs_RG05_prixFige_RG08_RG09_commissions() throws Exception {
        BoutiqueService admin = new BoutiqueService(TestEnv.pool, TestEnv.adminSession, TestEnv.bdao, TestEnv.udao);
        admin.parametrerCommission(vendeurA.boutiqueId(), new BigDecimal("0.20"));
        try {
            panier.ajouter(offreA, 2);
            panier.ajouter(offreB, 1);
            long id = commandes.validerPanier(client.adresseId());

            Commande cmd = commandes.detail(id);
            assertEquals(StatutCommande.EN_ATTENTE, cmd.getStatut());
            assertEquals(2, cmd.getSousCommandes().size());                      // une sous-commande par vendeur
            assertMontant("25000", cmd.getTotal());

            SousCommande scA = sousDe(cmd, vendeurA.boutiqueId());
            SousCommande scB = sousDe(cmd, vendeurB.boutiqueId());
            assertMontant("20000", scA.getSousTotal());
            assertMontant("5000", scB.getSousTotal());
            assertMontant("4000.00", scA.getLignes().get(0).getCommission());    // 2 x 10 000 x 0,20 (taux du vendeur)
            assertMontant("500.00", scB.getLignes().get(0).getCommission());     // 1 x 5 000 x 0,10 (taux par défaut)
            assertMontant("16000.00", scA.getLignes().get(0).netVendeur());

            assertEquals(2, TestEnv.stock().consulter(offreA).getStockReserve());  // stock réservé (EF-14)
            assertEquals(1, TestEnv.stock().consulter(offreB).getStockReserve());
            assertTrue(panier.consulter().isEmpty());                            // panier vidé

            TestEnv.exec("UPDATE offre SET prix = 99999 WHERE id = ?", offreA);   // RG-05
            assertMontant("10000", sousDe(commandes.detail(id), vendeurA.boutiqueId()).getLignes().get(0).getPrixUnitaire());
        } finally {
            admin.parametrerCommission(vendeurA.boutiqueId(), null);
        }
    }

    @Test
    void RG08_tauxDeLaCategorieSiPasDeTauxVendeur() {
        CatalogueService cat = new CatalogueService(TestEnv.pool, TestEnv.adminSession, TestEnv.cdao, TestEnv.pdao);
        cat.parametrerCommission(TestEnv.categorieId, new BigDecimal("0.05"));
        try {
            panier.ajouter(offreB, 1);
            Commande cmd = commandes.detail(commandes.validerPanier(client.adresseId()));
            assertMontant("250.00", cmd.getSousCommandes().get(0).getLignes().get(0).getCommission());   // 5 000 x 0,05
        } finally {
            cat.parametrerCommission(TestEnv.categorieId, null);
        }
    }

    // ---------- EF-14, EF-20, EF-21, RG-10 ----------
    @Test
    void EF20_paiement_RG10_confirmationIdempotente() throws Exception {
        panier.ajouter(offreA, 2);
        long id = commandes.validerPanier(client.adresseId());
        assertEquals(ResultatPaiement.REUSSI, paiements.payer(id));

        Commande cmd = commandes.detail(id);
        assertEquals(StatutCommande.PAYEE, cmd.getStatut());
        assertEquals(StatutSousCommande.PAYEE, cmd.getSousCommandes().get(0).getStatut());
        Offre o = TestEnv.stock().consulter(offreA);
        assertEquals(8, o.getStockPhysique());                                   // décrément définitif (EF-14)
        assertEquals(0, o.getStockReserve());

        String idTx = (String) TestEnv.scalaire("SELECT id_transaction FROM paiement WHERE commande_id = ?", id);
        assertEquals(ResultatPaiement.REUSSI, paiements.confirmerPaiement(id, idTx));   // même transaction reçue 2 fois
        assertEquals(ResultatPaiement.REUSSI, paiements.confirmerPaiement(id, idTx));
        assertEquals(1, TestEnv.compter("SELECT COUNT(*) FROM paiement WHERE commande_id = ?", id));
        assertEquals(8, TestEnv.stock().consulter(offreA).getStockPhysique());          // un seul effet

        assertThrows(MetierException.class, () -> paiements.payer(id));          // déjà payée
    }

    @Test
    void EF20_paiementRefuseLaCommandeResteEnAttenteEtOnPeutReessayer() {
        panier.ajouter(offreA, 1);
        long id = commandes.validerPanier(client.adresseId());

        gateway.refuserLesPaiements(true);
        assertEquals(ResultatPaiement.ECHOUE, paiements.payer(id));
        assertEquals(StatutCommande.EN_ATTENTE, commandes.detail(id).getStatut());
        assertEquals(1, TestEnv.stock().consulter(offreA).getStockReserve());    // réservation conservée

        gateway.refuserLesPaiements(false);
        assertEquals(ResultatPaiement.REUSSI, paiements.payer(id));
        assertEquals(StatutCommande.PAYEE, commandes.detail(id).getStatut());
    }

    // ---------- EF-19, EF-24, RG-11 ----------
    @Test
    void RG11_annulationDUneCommandePayeeRembourseEtRemetLeStock() throws Exception {
        panier.ajouter(offreA, 3);
        long id = commandes.validerPanier(client.adresseId());
        paiements.payer(id);

        commandes.annuler(id);
        Commande cmd = commandes.detail(id);
        assertEquals(StatutCommande.ANNULEE, cmd.getStatut());
        assertEquals(StatutSousCommande.ANNULEE, cmd.getSousCommandes().get(0).getStatut());
        assertEquals("REMBOURSE", TestEnv.scalaire("SELECT statut FROM paiement WHERE commande_id = ?", id));
        Offre o = TestEnv.stock().consulter(offreA);
        assertEquals(10, o.getStockPhysique());
        assertEquals(0, o.getStockReserve());
    }

    @Test
    void RG11_annulationDUneCommandeNonPayeeLiberelaReservation() {
        panier.ajouter(offreA, 4);
        long id = commandes.validerPanier(client.adresseId());
        commandes.annuler(id);
        assertEquals(StatutCommande.ANNULEE, commandes.detail(id).getStatut());
        assertEquals(0, TestEnv.stock().consulter(offreA).getStockReserve());
    }

    @Test
    void RG11_annulationRefuseeSiUneSousCommandeEstExpediee() throws Exception {
        panier.ajouter(offreA, 1);
        panier.ajouter(offreB, 1);
        long id = commandes.validerPanier(client.adresseId());
        paiements.payer(id);
        TestEnv.exec("UPDATE sous_commande SET statut = 'EXPEDIEE' WHERE commande_id = ? AND boutique_id = ?", id, vendeurA.boutiqueId());

        assertThrows(MetierException.class, () -> commandes.annuler(id));
        assertEquals(StatutCommande.PAYEE, commandes.detail(id).getStatut());
    }

    // ---------- RG-06 ----------
    @Test
    void RG06_commandeNonPayeeExpireEtLibereLeStock() throws Exception {
        panier.ajouter(offreA, 5);
        long id = commandes.validerPanier(client.adresseId());
        assertEquals(5, TestEnv.stock().consulter(offreA).getStockReserve());

        TestEnv.exec("UPDATE commande SET date_creation = NOW() - INTERVAL 20 MINUTE WHERE id = ?", id);
        assertTrue(commandes.expirerCommandesImpayees() >= 1);

        assertEquals(StatutCommande.EXPIREE, commandes.detail(id).getStatut());
        assertEquals(0, TestEnv.stock().consulter(offreA).getStockReserve());
        assertThrows(MetierException.class, () -> paiements.payer(id));
    }

    @Test
    void RG06_paiementTardifEstRembourseAutomatiquement() throws Exception {
        panier.ajouter(offreA, 2);
        long id = commandes.validerPanier(client.adresseId());
        TestEnv.exec("UPDATE commande SET date_creation = NOW() - INTERVAL 20 MINUTE WHERE id = ?", id);

        assertEquals(ResultatPaiement.REMBOURSE, paiements.payer(id));          // le job d'expiration n'a pas encore tourné
        assertEquals(StatutCommande.EXPIREE, commandes.detail(id).getStatut());
        assertEquals(0, TestEnv.stock().consulter(offreA).getStockReserve());
        assertEquals(10, TestEnv.stock().consulter(offreA).getStockPhysique());
        assertEquals("REMBOURSE", TestEnv.scalaire("SELECT statut FROM paiement WHERE commande_id = ?", id));
    }

    // ---------- RG-12, RG-13, RG-15 ----------
    @Test
    void RG13_RG12_preparationParLesVendeurs() {
        panier.ajouter(offreA, 1);
        panier.ajouter(offreB, 1);
        long id = commandes.validerPanier(client.adresseId());
        Commande avant = commandes.detail(id);
        long scA = sousDe(avant, vendeurA.boutiqueId()).getId();
        long scB = sousDe(avant, vendeurB.boutiqueId()).getId();
        CommandeService csA = TestEnv.commandes(vendeurA.session(), gateway);
        CommandeService csB = TestEnv.commandes(vendeurB.session(), gateway);

        assertThrows(MetierException.class, () -> csA.preparer(scA));            // pas encore payée : EN_ATTENTE → EN_PREPARATION interdit
        paiements.payer(id);

        assertThrows(AccesRefuseException.class, () -> csB.preparer(scA));       // RG-15 : pas la sous-commande d'un autre vendeur
        csA.preparer(scA);
        assertEquals(StatutCommande.PAYEE, commandes.detail(id).getStatut());    // RG-12 : B n'a pas encore avancé
        assertThrows(MetierException.class, () -> csA.preparer(scA));            // RG-13 : transition déjà faite
        csB.preparer(scB);
        assertEquals(StatutCommande.EN_PREPARATION, commandes.detail(id).getStatut());

        assertEquals(1, csA.mesSousCommandes(0, 50).stream().filter(s -> s.getId() == scA).count());
    }

    // ---------- EF-18 ----------
    @Test
    void EF18_historiqueEtDetailDuClient_RG15() {
        for (int i = 0; i < 3; i++) {
            panier.ajouter(offreA, 1);
            commandes.validerPanier(client.adresseId());
        }
        assertEquals(2, commandes.mesCommandes(0, 2).size());                    // pagination
        assertTrue(commandes.mesCommandes(1, 2).size() >= 1);
        assertTrue(commandes.mesCommandes(0, 500).size() <= 50);                 // taille de page plafonnée à 50

        long id = commandes.mesCommandes(0, 1).get(0).getId();
        Client autre = TestEnv.creerClient("cli2");
        assertThrows(AccesRefuseException.class, () -> TestEnv.commandes(autre.session(), gateway).detail(id));
    }

    // ---------- RG-07 : dernière unité ----------
    @Test
    void RG07_commandesSimultanees_pasDeSurvente() throws Exception {
        long offre = TestEnv.offres(vendeurA.session()).publier(TestEnv.creerProduit("conc"), new BigDecimal("3000"), EtatOffre.NEUF, 5, 0);
        int nb = 12;                                    // 12 clients veulent chacun 1 unité d'une offre en stock 5
        List<Client> clients = new ArrayList<>();
        for (int i = 0; i < nb; i++) {
            Client c = TestEnv.creerClient("conc" + i);
            TestEnv.panier(c.session()).ajouter(offre, 1);   // tous peuvent l'ajouter : le stock disponible est encore 5
            clients.add(c);
        }

        ExecutorService ex = Executors.newFixedThreadPool(nb);
        CountDownLatch depart = new CountDownLatch(1);
        AtomicInteger succes = new AtomicInteger(), refus = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (Client c : clients) {
            futures.add(ex.submit(() -> {
                try {
                    depart.await();
                    TestEnv.commandes(c.session(), gateway).validerPanier(c.adresseId());
                    succes.incrementAndGet();
                } catch (StockInsuffisantException e) {
                    refus.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
        }
        depart.countDown();
        for (Future<?> f : futures) f.get(60, TimeUnit.SECONDS);
        ex.shutdown();

        assertEquals(5, succes.get());
        assertEquals(7, refus.get());
        Offre o = TestEnv.stock().consulter(offre);
        assertEquals(5, o.getStockReserve());
        assertTrue(o.stockDisponible() >= 0, "Survente détectée");
    }

    // ---------- utilitaires ----------
    static SousCommande sousDe(Commande cmd, long boutiqueId) {
        return cmd.getSousCommandes().stream().filter(s -> s.getBoutiqueId() == boutiqueId).findFirst().orElseThrow();
    }

    static void assertMontant(String attendu, BigDecimal reel) {
        assertEquals(0, new BigDecimal(attendu).compareTo(reel), "attendu " + attendu + " mais obtenu " + reel);
    }
}
