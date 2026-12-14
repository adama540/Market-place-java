package sn.isep.marche;

import org.junit.jupiter.api.*;
import sn.isep.marche.dao.OffreDao;
import sn.isep.marche.dao.OffreDaoJdbc;
import sn.isep.marche.modele.*;
import sn.isep.marche.service.StockService;
import sn.isep.marche.util.ConnectionPool;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** Tests des stocks : RG-03, RG-04, RG-07 (nécessite MySQL + schema.sql ; sinon les tests sont ignorés). */
class StockServiceTest {
    static ConnectionPool pool;
    static OffreDao dao = new OffreDaoJdbc();
    static StockService service;
    static long userId, boutiqueId, categorieId, produitId;
    long offreId;

    @BeforeAll
    static void init() throws Exception {
        try {
            pool = ConnectionPool.get();
        } catch (Exception e) {
            Assumptions.assumeTrue(false, "MySQL indisponible : tests de stock ignorés");
        }
        service = new StockService(pool, dao);
        try (Connection c = pool.emprunter()) {
            String suffixe = String.valueOf(System.nanoTime());
            userId = insert(c, "INSERT INTO utilisateur (nom,email,mot_de_passe,sel,role) VALUES (?,?,?,?,?)",
                    "Test", "test" + suffixe + "@x.sn", "h", "s", "VENDEUR");
            boutiqueId = insert(c, "INSERT INTO boutique (proprietaire_id,nom,reversement,statut) VALUES (?,?,?,?)",
                    userId, "Boutique" + suffixe, "OM 77", "VALIDEE");
            categorieId = insert(c, "INSERT INTO categorie (nom) VALUES (?)", "Cat" + suffixe);
            produitId = insert(c, "INSERT INTO produit (nom,categorie_id) VALUES (?,?)", "Produit" + suffixe, categorieId);
        }
    }

    @AfterAll
    static void nettoyer() throws Exception {
        if (pool == null) return;
        try (Connection c = pool.emprunter()) {
            exec(c, "DELETE FROM produit WHERE id = ?", produitId);
            exec(c, "DELETE FROM categorie WHERE id = ?", categorieId);
            exec(c, "DELETE FROM boutique WHERE id = ?", boutiqueId);
            exec(c, "DELETE FROM utilisateur WHERE id = ?", userId);
        }
    }

    @BeforeEach
    void creerOffre() throws Exception {
        Offre o = new Offre();
        o.setProduitId(produitId);
        o.setBoutiqueId(boutiqueId);
        o.setPrix(new BigDecimal("12500.00"));
        o.setStockPhysique(10);
        try (Connection c = pool.emprunter()) {
            offreId = dao.inserer(c, o);
        }
    }

    @AfterEach
    void supprimerOffre() throws Exception {
        try (Connection c = pool.emprunter()) {
            exec(c, "DELETE FROM mouvement_stock WHERE offre_id = ?", offreId);
            exec(c, "DELETE FROM offre WHERE id = ?", offreId);
        }
    }

    @Test
    void RG03_stockDisponibleEgalPhysiqueMoinsReserve() {
        service.reserver(offreId, 3);
        Offre o = service.consulter(offreId);
        assertEquals(7, o.stockDisponible());
        assertEquals(10, o.getStockPhysique());
    }

    @Test
    void RG04_reservationAuDelaDuStockRefusee() {
        assertThrows(StockInsuffisantException.class, () -> service.reserver(offreId, 11));
        assertEquals(10, service.consulter(offreId).stockDisponible());
    }

    @Test
    void RG03_ajustementSousLeStockReserveRefuse() {
        service.reserver(offreId, 8);
        assertThrows(MetierException.class, () -> service.ajuster(offreId, -5)); // 10-5=5 < 8 réservés
        service.ajuster(offreId, -2);                                            // 8 >= 8 : accepté
        assertEquals(0, service.consulter(offreId).stockDisponible());
    }

    @Test
    void EF14_liberationEtSortieDefinitive() {
        service.reserver(offreId, 4);
        service.liberer(offreId, 1);
        assertEquals(3, service.consulter(offreId).getStockReserve());
        service.confirmerSortie(offreId, 3);
        Offre o = service.consulter(offreId);
        assertEquals(7, o.getStockPhysique());
        assertEquals(0, o.getStockReserve());
    }

    @Test
    void RG07_concurrence_derniereUnitePasVendueDeuxFois() throws Exception {
        int clients = 50;                       // 50 clients veulent 1 unité chacun, stock = 10
        ExecutorService ex = Executors.newFixedThreadPool(clients);
        CountDownLatch depart = new CountDownLatch(1);
        AtomicInteger succes = new AtomicInteger();
        AtomicInteger refus = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < clients; i++) {
            futures.add(ex.submit(() -> {
                try {
                    depart.await();
                    service.reserver(offreId, 1);
                    succes.incrementAndGet();
                } catch (StockInsuffisantException e) {
                    refus.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
        }
        depart.countDown();
        for (Future<?> f : futures) f.get(30, TimeUnit.SECONDS);
        ex.shutdown();

        assertEquals(10, succes.get());
        assertEquals(40, refus.get());
        Offre o = service.consulter(offreId);
        assertEquals(10, o.getStockReserve());
        assertTrue(o.stockDisponible() >= 0, "Survente détectée");
    }

    // ---- utilitaires JDBC de test ----
    static long insert(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); return rs.getLong(1); }
        }
    }

    static void exec(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            ps.executeUpdate();
        }
    }
}
