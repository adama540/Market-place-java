package sn.isep.marche.perf;

import sn.isep.marche.dao.*;
import sn.isep.marche.modele.*;
import sn.isep.marche.service.*;
import sn.isep.marche.util.CacheCatalogue;
import sn.isep.marche.util.Config;
import sn.isep.marche.util.ConnectionPool;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Injecteur de charge : 100 threads pendant 5 minutes (par défaut) appellent directement la couche service :
 * 70 % de recherches à facettes, 20 % de consultations de fiche produit, 10 % de passages de commande
 * (panier + validation + paiement simulé). Les temps sont mesurés avec System.nanoTime() ; le programme calcule
 * lui-même moyenne, p95 et taux d'erreur.
 *
 * mvn exec:java -Dexec.mainClass=sn.isep.marche.perf.InjecteurCharge -Dexec.args="--label=apres --duree=300 --threads=100"
 * Bascules « avant optimisation » (propriétés système) : -Dpool.actif=false -Dcache.actif=false -Drecherche.fulltext=false
 */
public final class InjecteurCharge {
    private static final String[] MOTS = {"robe", "chemise", "sneaker", "sandale", "sac", "montre", "casque", "lampe", "chaise",
            "table", "boubou", "pagne", "bracelet", "collier", "ballon", "livre", "rouge", "bleu", "noir", "cuir", "coton", "bois"};
    private static final String[] COULEURS = {"rouge", "bleu", "vert", "jaune", "noir", "blanc", "orange", "violet"};

    private enum Type { RECHERCHE, FICHE, COMMANDE }

    /** Mesures d'un thread (sans partage : pas de verrou sur le chemin chaud). */
    private static final class Mesures {
        final List<Long>[] latences;
        final long[] erreurs = new long[3];
        final long[] refusMetier = new long[3];
        @SuppressWarnings("unchecked")
        Mesures() {
            latences = new List[3];
            for (int i = 0; i < 3; i++) latences[i] = new ArrayList<>();
        }
    }

    private InjecteurCharge() {}

    public static void main(String[] args) throws Exception {
        int duree = Options.entier(args, "duree", 300);
        int nbThreads = Options.entier(args, "threads", 100);
        String label = Options.texte(args, "label", "mesure");

        ConnectionPool pool = ConnectionPool.get();
        RechercheService recherche = new RechercheService(pool, new RechercheDaoJdbc(), new CategorieDaoJdbc());
        UtilisateurDao udao = new UtilisateurDaoJdbc();
        OffreDao odao = new OffreDaoJdbc();

        List<Utilisateur> clients = new ArrayList<>();
        List<Long> adresses = new ArrayList<>();
        List<Long> offres = new ArrayList<>();
        List<Long> categories = new ArrayList<>();
        try (Connection c = pool.emprunter()) {
            try (PreparedStatement ps = c.prepareStatement("SELECT u.id, a.id FROM utilisateur u JOIN adresse a ON a.utilisateur_id = u.id "
                    + "WHERE u.email LIKE ? ORDER BY u.id")) {
                ps.setString(1, "client%@perf.sn");
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) { clients.add(udao.trouverParId(c, rs.getLong(1)).orElseThrow()); adresses.add(rs.getLong(2)); }
                }
            }
            try (PreparedStatement ps = c.prepareStatement("SELECT id FROM offre WHERE active = TRUE AND stock_physique - stock_reserve > 5 ORDER BY id LIMIT 20000");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) offres.add(rs.getLong(1));
            }
            try (PreparedStatement ps = c.prepareStatement("SELECT id FROM categorie"); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) categories.add(rs.getLong(1));
            }
        }
        if (clients.isEmpty() || offres.isEmpty()) throw new IllegalStateException("Base vide : lancez d'abord le programme Peuplement");

        System.out.printf("Campagne « %s » : %d threads, %d s | pool=%s (taille %s) cache=%s fulltext=%s%n", label, nbThreads, duree,
                !ConnectionPool.get().isSansPool(), Config.get("pool.taille"), CacheCatalogue.isActif(), Config.get("recherche.fulltext"));

        PasserelleSimulee passerelle = new PasserelleSimulee();
        long finNs = System.nanoTime() + duree * 1_000_000_000L;
        ExecutorService executor = Executors.newFixedThreadPool(nbThreads);
        List<Future<Mesures>> futures = new ArrayList<>();
        for (int t = 0; t < nbThreads; t++) {
            final int numero = t;
            futures.add(executor.submit(() -> {
                Mesures m = new Mesures();
                Random rnd = new Random(1000 + numero);
                int idx = numero % clients.size();                 // un client par thread : pas de panier partagé
                Session session = new Session();
                session.ouvrir(clients.get(idx));
                long adresse = adresses.get(idx);
                PanierService panier = new PanierService(pool, session, new PanierDaoJdbc(), odao);
                CommandeService commandes = new CommandeService(pool, session, new CommandeDaoJdbc(), new PanierDaoJdbc(), odao,
                        new BoutiqueDaoJdbc(), new CategorieDaoJdbc(), new AdresseDaoJdbc(), new PaiementDaoJdbc(), passerelle,
                        new BigDecimal("0.10"), 15);
                PaiementService paiements = new PaiementService(pool, session, new CommandeDaoJdbc(), new PaiementDaoJdbc(), passerelle, commandes);

                while (System.nanoTime() < finNs) {
                    int tirage = rnd.nextInt(100);
                    Type type = tirage < 70 ? Type.RECHERCHE : tirage < 90 ? Type.FICHE : Type.COMMANDE;
                    long debut = System.nanoTime();
                    try {
                        switch (type) {
                            case RECHERCHE -> recherche.rechercher(critereAleatoire(rnd, categories));
                            case FICHE -> recherche.ficheOffre(offres.get(rnd.nextInt(offres.size())));
                            case COMMANDE -> {
                                panier.vider();
                                panier.ajouter(offres.get(rnd.nextInt(offres.size())), 1);
                                long id = commandes.validerPanier(adresse);
                                paiements.payer(id);
                            }
                        }
                        m.latences[type.ordinal()].add(System.nanoTime() - debut);
                    } catch (MetierException e) {
                        m.refusMetier[type.ordinal()]++;             // refus métier (stock épuisé...) : pas une erreur technique
                    } catch (Exception e) {
                        m.erreurs[type.ordinal()]++;
                    }
                }
                return m;
            }));
        }
        executor.shutdown();
        List<Mesures> toutes = new ArrayList<>();
        for (Future<Mesures> f : futures) toutes.add(f.get());

        long survente = 0;
        try (Connection c = pool.emprunter(); PreparedStatement ps = c.prepareStatement(
                "SELECT COUNT(*) FROM offre WHERE stock_physique < 0 OR stock_reserve < 0 OR stock_reserve > stock_physique");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            survente = rs.getLong(1);
        }
        rapport(label, duree, nbThreads, toutes, survente);
    }

    private static CritereRecherche critereAleatoire(Random rnd, List<Long> categories) {
        CritereRecherche k = new CritereRecherche();
        if (rnd.nextInt(10) < 7) k.texte(MOTS[rnd.nextInt(MOTS.length)] + (rnd.nextInt(4) == 0 ? " " + MOTS[rnd.nextInt(MOTS.length)] : ""));
        if (rnd.nextInt(10) < 3) k.categorie(categories.get(rnd.nextInt(categories.size())));
        if (rnd.nextInt(10) < 3) k.attribut("couleur", COULEURS[rnd.nextInt(COULEURS.length)]);
        if (rnd.nextInt(10) < 2) k.marque("Marque" + String.format("%02d", 1 + rnd.nextInt(30)));
        if (rnd.nextInt(10) < 3) k.prix(BigDecimal.valueOf(rnd.nextInt(50) * 500L), BigDecimal.valueOf(25_000 + rnd.nextInt(150) * 500L));
        if (rnd.nextInt(10) < 3) k.disponibleSeulement(true);
        k.tri(Tri.values()[rnd.nextInt(Tri.values().length)]);
        k.page(rnd.nextInt(4)).taille(20);
        return k;
    }

    private static void rapport(String label, int duree, int threads, List<Mesures> toutes, long survente) throws IOException {
        StringBuilder csv = new StringBuilder("label,type,requetes,moyenne_ms,p50_ms,p95_ms,p99_ms,max_ms,erreurs,refus_metier\n");
        System.out.printf("%n%-10s %9s %10s %9s %9s %9s %9s %8s %10s%n", "Type", "Requêtes", "Moyenne ms", "p50 ms", "p95 ms", "p99 ms", "max ms", "Erreurs", "Refus mét.");
        long total = 0, erreursTotal = 0;
        for (Type type : Type.values()) {
            List<Long> l = new ArrayList<>();
            long erreurs = 0, refus = 0;
            for (Mesures m : toutes) { l.addAll(m.latences[type.ordinal()]); erreurs += m.erreurs[type.ordinal()]; refus += m.refusMetier[type.ordinal()]; }
            Collections.sort(l);
            double moyenne = l.stream().mapToLong(Long::longValue).average().orElse(0) / 1e6;
            double p50 = percentile(l, 50), p95 = percentile(l, 95), p99 = percentile(l, 99);
            double max = l.isEmpty() ? 0 : l.get(l.size() - 1) / 1e6;
            System.out.printf("%-10s %9d %10.1f %9.1f %9.1f %9.1f %9.1f %8d %10d%n", type, l.size(), moyenne, p50, p95, p99, max, erreurs, refus);
            csv.append(String.format(Locale.ROOT, "%s,%s,%d,%.2f,%.2f,%.2f,%.2f,%.2f,%d,%d%n", label, type, l.size(), moyenne, p50, p95, p99, max, erreurs, refus));
            total += l.size() + erreurs;
            erreursTotal += erreurs;
        }
        double tauxErreur = total == 0 ? 0 : 100.0 * erreursTotal / total;
        System.out.printf("%nDébit : %.1f requêtes/s | taux d'erreur : %.2f %% | survente (stock négatif) : %d cas%n",
                total / (double) duree, tauxErreur, survente);
        System.out.printf("Cache : fiches %d succès / %d échecs ; facettes %d succès / %d échecs%n",
                CacheCatalogue.FICHES.succes(), CacheCatalogue.FICHES.echecs(), CacheCatalogue.FACETTES.succes(), CacheCatalogue.FACETTES.echecs());
        csv.append(String.format(Locale.ROOT, "%s,GLOBAL,%d,,,,,,%d,%n", label, total, erreursTotal));
        csv.append(String.format(Locale.ROOT, "# threads=%d duree=%ds debit=%.1f/s taux_erreur=%.2f%% survente=%d%n", threads, duree, total / (double) duree, tauxErreur, survente));
        Files.createDirectories(Path.of("docs"));
        Files.writeString(Path.of("docs", "perf-" + label + ".csv"), csv.toString());
        System.out.println("Résultats enregistrés dans docs/perf-" + label + ".csv");
    }

    private static double percentile(List<Long> triee, int p) {
        if (triee.isEmpty()) return 0;
        int index = (int) Math.ceil(p / 100.0 * triee.size()) - 1;
        return triee.get(Math.max(0, Math.min(index, triee.size() - 1))) / 1e6;
    }
}
