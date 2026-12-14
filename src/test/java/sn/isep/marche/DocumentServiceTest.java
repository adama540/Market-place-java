package sn.isep.marche;

import org.junit.jupiter.api.*;
import sn.isep.marche.TestEnv.Acteur;
import sn.isep.marche.TestEnv.Client;
import sn.isep.marche.modele.*;
import sn.isep.marche.service.*;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/** EF-32, EF-33 : facture, bon de préparation, étiquette d'expédition (MySQL + schema.sql requis). */
class DocumentServiceTest {
    static Acteur vendeurA, vendeurB;
    static Client client;
    static long offreA, offreB;

    @BeforeAll
    static void init() {
        Assumptions.assumeTrue(TestEnv.init(), "MySQL indisponible : tests ignorés");
        vendeurA = TestEnv.creerVendeurValide("docA");
        vendeurB = TestEnv.creerVendeurValide("docB");
        client = TestEnv.creerClient("docCli");
        offreA = TestEnv.offres(vendeurA.session()).publier(TestEnv.creerProduit("dA"), new BigDecimal("10000"), EtatOffre.NEUF, 10, 2);
        offreB = TestEnv.offres(vendeurB.session()).publier(TestEnv.creerProduit("dB"), new BigDecimal("5000"), EtatOffre.NEUF, 10, 2);
    }

    @AfterAll
    static void nettoyer() throws Exception { TestEnv.nettoyer(); }

    @Test
    void factureBonDePreparationEtEtiquette() {
        PasserelleSimulee gateway = new PasserelleSimulee();
        PanierService panier = TestEnv.panier(client.session());
        CommandeService commandes = TestEnv.commandes(client.session(), gateway);
        panier.ajouter(offreA, 2);
        panier.ajouter(offreB, 1);
        long id = commandes.validerPanier(client.adresseId());
        TestEnv.paiements(client.session(), gateway).payer(id);

        // facture client : en-tête, numéro, date, tableau des lignes, totaux (EF-33)
        DocumentService docs = new DocumentService(TestEnv.pool, client.session(), TestEnv.commandeDao, new sn.isep.marche.dao.DocumentDaoJdbc(),
                TestEnv.bdao, TestEnv.expeditionDao);
        Document facture = docs.facture(id);
        assertEquals("FACTURE", facture.titre());
        assertTrue(facture.numero().startsWith("FAC-"));
        assertNotNull(facture.date());
        assertEquals(2, facture.lignes().size());
        assertEquals("25 000 FCFA", facture.totaux().get(0)[1]);

        Client autre = TestEnv.creerClient("docCli2");
        DocumentService docsAutre = new DocumentService(TestEnv.pool, autre.session(), TestEnv.commandeDao,
                new sn.isep.marche.dao.DocumentDaoJdbc(), TestEnv.bdao, TestEnv.expeditionDao);
        assertThrows(AccesRefuseException.class, () -> docsAutre.facture(id));

        // bon de préparation et étiquette du vendeur A
        long scA = commandes.detail(id).getSousCommandes().stream().filter(s -> s.getBoutiqueId() == vendeurA.boutiqueId())
                .findFirst().orElseThrow().getId();
        DocumentService docsA = new DocumentService(TestEnv.pool, vendeurA.session(), TestEnv.commandeDao,
                new sn.isep.marche.dao.DocumentDaoJdbc(), TestEnv.bdao, TestEnv.expeditionDao);
        Document bon = docsA.bonPreparation(scA);
        assertEquals(1, bon.lignes().size());
        assertEquals("2", bon.lignes().get(0).get(1));
        assertEquals("2", bon.totaux().get(0)[1]);

        assertThrows(MetierException.class, () -> docsA.etiquetteExpedition(scA));      // pas encore expédié
        TestEnv.commandes(vendeurA.session(), gateway).preparer(scA);
        TestEnv.livraison(vendeurA.session(), new TransporteurSimule()).creerExpedition(scA, "DHL", "TRK-DOC-" + System.nanoTime());
        Document etiquette = docsA.etiquetteExpedition(scA);
        assertTrue(etiquette.infos().stream().anyMatch(s -> s.contains("Transporteur : DHL")));
        assertTrue(etiquette.infos().stream().anyMatch(s -> s.contains("Dakar")));

        DocumentService docsB = new DocumentService(TestEnv.pool, vendeurB.session(), TestEnv.commandeDao,
                new sn.isep.marche.dao.DocumentDaoJdbc(), TestEnv.bdao, TestEnv.expeditionDao);
        assertThrows(AccesRefuseException.class, () -> docsB.bonPreparation(scA));        // RG-15
    }
}
