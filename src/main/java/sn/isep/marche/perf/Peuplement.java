package sn.isep.marche.perf;

import sn.isep.marche.util.Config;
import sn.isep.marche.util.PasswordHasher;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Programme de peuplement (JDBC, executeBatch) : par défaut 50 vendeurs, 20 000 produits, 50 000 offres et
 * 10 000 commandes. À lancer sur une base créée par schema.sql :
 *   mvn exec:java -Dexec.mainClass=sn.isep.marche.perf.Peuplement -Dexec.args="--produits=20000 --offres=50000"
 * Comptes générés : vendeurN@perf.sn et clientN@perf.sn, mot de passe « motdepasse1 ».
 */
public final class Peuplement {
    private static final String[] TYPES = {"Robe", "Chemise", "Sneaker", "Sandale", "Sac", "Montre", "Casque", "Lampe", "Chaise",
            "Table", "Théière", "Tapis", "Boubou", "Pagne", "Bracelet", "Collier", "Ballon", "Maillot", "Livre", "Cahier"};
    private static final String[] COULEURS = {"rouge", "bleu", "vert", "jaune", "noir", "blanc", "orange", "violet"};
    private static final String[] MATIERES = {"coton", "cuir", "bois", "métal", "verre", "wax", "soie", "plastique"};
    private static final int NB_MARQUES = 30;
    private static final int BATCH = 1000;

    private Peuplement() {}

    public static void main(String[] args) throws Exception {
        int nbVendeurs = Options.entier(args, "vendeurs", 50);
        int nbProduits = Options.entier(args, "produits", 20_000);
        int nbOffres = Options.entier(args, "offres", 50_000);
        int nbCommandes = Options.entier(args, "commandes", 10_000);
        int nbClients = Options.entier(args, "clients", 200);

        String url = Config.get("db.url");
        if (!url.contains("rewriteBatchedStatements")) url += (url.contains("?") ? "&" : "?") + "rewriteBatchedStatements=true";
        long debut = System.currentTimeMillis();
        try (Connection c = DriverManager.getConnection(url, Config.get("db.user"), Config.get("db.password"))) {
            c.setAutoCommit(false);
            Random rnd = new Random(42);
            String sel = PasswordHasher.genererSel();
            String hash = PasswordHasher.hacher("motdepasse1", sel);     // un seul hachage réutilisé : les comptes de charge partagent le mot de passe

            long[] vendeurs = utilisateurs(c, "vendeur", nbVendeurs, "VENDEUR", hash, sel);
            long[] boutiques = boutiques(c, vendeurs);
            long[] clients = utilisateurs(c, "client", nbClients, "CLIENT", hash, sel);
            long[] adresses = adresses(c, clients);
            long[] categories = categories(c);
            System.out.printf("Utilisateurs : %d vendeurs, %d clients ; %d catégories%n", vendeurs.length, clients.length, categories.length);

            long[] produits = produits(c, rnd, nbProduits, categories);
            System.out.printf("Produits : %d (%d s)%n", produits.length, (System.currentTimeMillis() - debut) / 1000);

            Offres offres = offres(c, rnd, nbOffres, produits, boutiques);
            System.out.printf("Offres : %d (%d s)%n", offres.ids.length, (System.currentTimeMillis() - debut) / 1000);

            commandes(c, rnd, nbCommandes, clients, adresses, offres);
            System.out.printf("Commandes : %d (%d s)%n", nbCommandes, (System.currentTimeMillis() - debut) / 1000);

            try (Statement st = c.createStatement()) {            // statistiques à jour pour l'optimiseur MySQL
                st.execute("ANALYZE TABLE utilisateur, boutique, categorie, produit, attribut_produit, offre, commande, sous_commande, ligne_commande");
            }
            c.commit();
            for (String t : new String[]{"utilisateur", "boutique", "produit", "attribut_produit", "offre", "commande", "sous_commande", "ligne_commande"})
                System.out.printf("  %-18s %,d lignes%n", t, compter(c, t));
        }
        System.out.printf("Terminé en %d s.%n", (System.currentTimeMillis() - debut) / 1000);
    }

    private static long[] utilisateurs(Connection c, String prefixe, int n, String role, String hash, String sel) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT IGNORE INTO utilisateur (nom, email, mot_de_passe, sel, telephone, role) VALUES (?,?,?,?,?,?)")) {
            for (int i = 1; i <= n; i++) {
                ps.setString(1, prefixe + " " + i);
                ps.setString(2, prefixe + i + "@perf.sn");
                ps.setString(3, hash);
                ps.setString(4, sel);
                ps.setString(5, "+221 77 " + String.format("%06d", i));
                ps.setString(6, role);
                ps.addBatch();
            }
            ps.executeBatch();
        }
        c.commit();
        return ids(c, "SELECT id FROM utilisateur WHERE email LIKE ? ORDER BY id", prefixe + "%@perf.sn");
    }

    private static long[] boutiques(Connection c, long[] vendeurs) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT IGNORE INTO boutique (proprietaire_id, nom, description, reversement, statut) VALUES (?,?,?,?,'VALIDEE')")) {
            for (int i = 0; i < vendeurs.length; i++) {
                ps.setLong(1, vendeurs[i]);
                ps.setString(2, "Boutique Perf " + (i + 1));
                ps.setString(3, "Boutique générée pour les mesures de charge");
                ps.setString(4, "Wave 77 000 " + String.format("%04d", i));
                ps.addBatch();
            }
            ps.executeBatch();
        }
        c.commit();
        return ids(c, "SELECT id FROM boutique WHERE nom LIKE ? ORDER BY id", "Boutique Perf %");
    }

    private static long[] adresses(Connection c, long[] clients) throws SQLException {
        long[] existantes = ids(c, "SELECT a.id FROM adresse a JOIN utilisateur u ON u.id = a.utilisateur_id WHERE u.email LIKE ? ORDER BY u.id", "client%@perf.sn");
        if (existantes.length == clients.length) return existantes;
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO adresse (utilisateur_id, ligne, ville, telephone, par_defaut) VALUES (?,?,?,?,TRUE)")) {
            for (long client : clients) {
                ps.setLong(1, client);
                ps.setString(2, "Rue " + client + ", quartier test");
                ps.setString(3, "Dakar");
                ps.setString(4, "+221 78 000 000");
                ps.addBatch();
            }
            ps.executeBatch();
        }
        c.commit();
        return ids(c, "SELECT a.id FROM adresse a JOIN utilisateur u ON u.id = a.utilisateur_id WHERE u.email LIKE ? ORDER BY u.id", "client%@perf.sn");
    }

    private static long[] categories(Connection c) throws SQLException {
        long[] existantes = ids(c, "SELECT id FROM categorie ORDER BY id");
        if (existantes.length >= 20) return existantes;
        for (int i = 1; i <= 10; i++) {
            long racine;
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO categorie (nom, parent_id) VALUES (?, NULL)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, "Perf catégorie " + i);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); racine = rs.getLong(1); }
            }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO categorie (nom, parent_id) VALUES (?, ?)")) {
                for (int j = 1; j <= 5; j++) { ps.setString(1, "Perf sous-catégorie " + i + "." + j); ps.setLong(2, racine); ps.addBatch(); }
                ps.executeBatch();
            }
        }
        c.commit();
        return ids(c, "SELECT id FROM categorie ORDER BY id");
    }

    private static long[] produits(Connection c, Random rnd, int n, long[] categories) throws SQLException {
        long avant = maxId(c, "produit");
        int[] couleur = new int[n], matiere = new int[n];
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO produit (nom, description, marque, categorie_id) VALUES (?,?,?,?)")) {
            for (int i = 0; i < n; i++) {
                int t = rnd.nextInt(TYPES.length);
                couleur[i] = rnd.nextInt(COULEURS.length);
                matiere[i] = rnd.nextInt(MATIERES.length);
                ps.setString(1, TYPES[t] + " " + COULEURS[couleur[i]] + " " + MATIERES[matiere[i]] + " ref" + i);
                ps.setString(2, "Article " + TYPES[t].toLowerCase(Locale.ROOT) + " de qualité, " + COULEURS[couleur[i]] + ", "
                        + MATIERES[matiere[i]] + ", idéal pour la maison ou en cadeau.");
                ps.setString(3, "Marque" + String.format("%02d", 1 + rnd.nextInt(NB_MARQUES)));
                ps.setLong(4, categories[rnd.nextInt(categories.length)]);
                ps.addBatch();
                if ((i + 1) % BATCH == 0) ps.executeBatch();
            }
            ps.executeBatch();
        }
        c.commit();
        long[] ids = ids(c, "SELECT id FROM produit WHERE id > ? ORDER BY id", avant);
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (?,?,?)")) {
            for (int i = 0; i < ids.length; i++) {
                ajouterAttribut(ps, ids[i], "couleur", COULEURS[couleur[i]]);
                ajouterAttribut(ps, ids[i], "matière", MATIERES[matiere[i]]);
                if (rnd.nextInt(3) == 0) ajouterAttribut(ps, ids[i], "taille", String.valueOf(36 + rnd.nextInt(10)));
                if ((i + 1) % BATCH == 0) ps.executeBatch();
            }
            ps.executeBatch();
        }
        c.commit();
        return ids;
    }

    private static void ajouterAttribut(PreparedStatement ps, long produit, String nom, String valeur) throws SQLException {
        ps.setLong(1, produit);
        ps.setString(2, nom);
        ps.setString(3, valeur);
        ps.addBatch();
    }

    private record Offres(long[] ids, long[] boutique, BigDecimal[] prix) {}

    private static Offres offres(Connection c, Random rnd, int n, long[] produits, long[] boutiques) throws SQLException {
        long avant = maxId(c, "offre");
        Set<Long> deja = new HashSet<>();
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, "
                + "stock_reserve, seuil_alerte, active, note_moyenne) VALUES (?,?,?,?,?,0,5,?,?)")) {
            int crees = 0;
            while (crees < n) {
                int p = rnd.nextInt(produits.length), b = rnd.nextInt(boutiques.length);
                boolean occasion = rnd.nextInt(5) == 0;
                long cle = ((long) p * boutiques.length + b) * 2 + (occasion ? 1 : 0);
                if (!deja.add(cle)) continue;                                   // RG-02 : une offre par produit, vendeur et état
                ps.setLong(1, produits[p]);
                ps.setLong(2, boutiques[b]);
                ps.setBigDecimal(3, BigDecimal.valueOf((1 + rnd.nextInt(400)) * 500L).setScale(2));
                ps.setString(4, occasion ? "OCCASION" : "NEUF");
                ps.setInt(5, rnd.nextInt(10) == 0 ? 0 : 1 + rnd.nextInt(200));
                ps.setBoolean(6, rnd.nextInt(20) != 0);
                if (rnd.nextInt(10) < 6) ps.setBigDecimal(7, BigDecimal.valueOf(100 + rnd.nextInt(401), 2));
                else ps.setNull(7, Types.DECIMAL);
                ps.addBatch();
                if (++crees % BATCH == 0) ps.executeBatch();
            }
            ps.executeBatch();
        }
        c.commit();
        List<long[]> lignes = new ArrayList<>();
        List<BigDecimal> prix = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT id, boutique_id, prix FROM offre WHERE id > ? ORDER BY id")) {
            ps.setLong(1, avant);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { lignes.add(new long[]{rs.getLong(1), rs.getLong(2)}); prix.add(rs.getBigDecimal(3)); }
            }
        }
        long[] ids = new long[lignes.size()], boutique = new long[lignes.size()];
        for (int i = 0; i < ids.length; i++) { ids[i] = lignes.get(i)[0]; boutique[i] = lignes.get(i)[1]; }
        return new Offres(ids, boutique, prix.toArray(new BigDecimal[0]));
    }

    private static void commandes(Connection c, Random rnd, int n, long[] clients, long[] adresses, Offres o) throws SQLException {
        long baseCommande = maxId(c, "commande"), baseSous = maxId(c, "sous_commande");
        String[] statuts = {"LIVREE", "EXPEDIEE", "PAYEE", "ANNULEE"};
        BigDecimal taux = new BigDecimal("0.10");
        long idSous = baseSous;
        try (PreparedStatement psC = c.prepareStatement("INSERT INTO commande (id, client_id, adresse_id, statut, total, date_creation) VALUES (?,?,?,?,?,?)");
             PreparedStatement psS = c.prepareStatement("INSERT INTO sous_commande (id, commande_id, boutique_id, statut, sous_total) VALUES (?,?,?,?,?)");
             PreparedStatement psL = c.prepareStatement("INSERT INTO ligne_commande (sous_commande_id, offre_id, quantite, prix_unitaire, taux_commission, commission) VALUES (?,?,?,?,?,?)")) {
            for (int i = 0; i < n; i++) {
                long idCommande = baseCommande + i + 1;
                int client = rnd.nextInt(clients.length);
                int r = rnd.nextInt(100);
                String statut = r < 45 ? statuts[0] : r < 70 ? statuts[1] : r < 90 ? statuts[2] : statuts[3];

                Map<Long, List<int[]>> parBoutique = new LinkedHashMap<>();   // boutique -> [indice d'offre, quantité]
                Set<Integer> choisies = new HashSet<>();
                int nbLignes = 1 + rnd.nextInt(3);
                while (choisies.size() < nbLignes) {
                    int k = rnd.nextInt(o.ids.length);
                    if (choisies.add(k)) parBoutique.computeIfAbsent(o.boutique[k], x -> new ArrayList<>()).add(new int[]{k, 1 + rnd.nextInt(3)});
                }
                BigDecimal total = BigDecimal.ZERO;
                for (Map.Entry<Long, List<int[]>> e : parBoutique.entrySet()) {
                    long sc = ++idSous;
                    BigDecimal sousTotal = BigDecimal.ZERO;
                    for (int[] l : e.getValue()) {
                        BigDecimal prix = o.prix[l[0]];
                        sousTotal = sousTotal.add(prix.multiply(BigDecimal.valueOf(l[1])));
                        psL.setLong(1, sc);
                        psL.setLong(2, o.ids[l[0]]);
                        psL.setInt(3, l[1]);
                        psL.setBigDecimal(4, prix);
                        psL.setBigDecimal(5, taux);
                        psL.setBigDecimal(6, prix.multiply(BigDecimal.valueOf(l[1])).multiply(taux).setScale(2, RoundingMode.HALF_UP));
                        psL.addBatch();
                    }
                    psS.setLong(1, sc);
                    psS.setLong(2, idCommande);
                    psS.setLong(3, e.getKey());
                    psS.setString(4, statut);
                    psS.setBigDecimal(5, sousTotal);
                    psS.addBatch();
                    total = total.add(sousTotal);
                }
                psC.setLong(1, idCommande);
                psC.setLong(2, clients[client]);
                psC.setLong(3, adresses[client]);
                psC.setString(4, statut);
                psC.setBigDecimal(5, total);
                psC.setTimestamp(6, Timestamp.valueOf(LocalDateTime.now().minusMinutes(rnd.nextInt(90 * 24 * 60))));
                psC.addBatch();
                if ((i + 1) % 500 == 0) { psC.executeBatch(); psS.executeBatch(); psL.executeBatch(); c.commit(); }  // parents avant enfants
            }
            psC.executeBatch();
            psS.executeBatch();
            psL.executeBatch();
        }
        c.commit();
    }

    // ---- utilitaires ----
    private static long[] ids(Connection c, String sql, Object... params) throws SQLException {
        List<Long> liste = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) liste.add(rs.getLong(1)); }
        }
        return liste.stream().mapToLong(Long::longValue).toArray();
    }

    private static long maxId(Connection c, String table) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) FROM " + table)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static long compter(Connection c, String table) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getLong(1);
        }
    }
}
