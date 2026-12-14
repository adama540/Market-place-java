package sn.isep.marche.dao;

import sn.isep.marche.modele.*;
import sn.isep.marche.util.Config;

import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

/**
 * Recherche à facettes en SQL pur (PreparedStatement, jamais de concaténation de valeurs saisies).
 * Un filtre = un fragment SQL nommé ; les facettes réutilisent tous les fragments sauf le leur.
 */
public class RechercheDaoJdbc implements RechercheDao {
    private record Fragment(String sql, List<Object> params) {}

    private static final String FROM = " FROM offre o JOIN produit p ON p.id = o.produit_id JOIN boutique b ON b.id = o.boutique_id ";
    private static final String BASE = "o.active = TRUE AND b.statut = 'VALIDEE'";
    private static final String MATCH = "MATCH(p.nom, p.description) AGAINST (? IN BOOLEAN MODE)";

    /** Désactivable (recherche.fulltext=false) pour mesurer LIKE '%mot%' avant l'index FULLTEXT. */
    private static final boolean FULLTEXT = !"false".equalsIgnoreCase(String.valueOf(Config.get("recherche.fulltext")).trim());

    // ------------------------------------------------------------------ recherche
    @Override
    public Page rechercher(Connection c, CritereRecherche k, List<Long> categorieIds) throws SQLException {
        String[] mots = mots(k.getTexte());
        boolean ft = FULLTEXT && mots.length > 0 && tousAssezLongs(mots);
        Map<String, Fragment> f = fragments(k, categorieIds, mots, ft);

        long total = -1;
        if (k.isAvecTotal()) {
            List<Object> p = new ArrayList<>();
            String sql = "SELECT COUNT(*)" + FROM + "WHERE " + where(f, Set.of(), p);
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                lier(ps, p);
                try (ResultSet rs = ps.executeQuery()) { rs.next(); total = rs.getLong(1); }
            }
        }

        List<Object> params = new ArrayList<>();
        String score = "0";
        if (ft) { score = MATCH; params.add(requeteBooleenne(mots)); }
        String where = where(f, Set.of(), params);

        Tri tri = k.getTri();
        Curseur cur = k.getCurseur();
        String keyset = "";
        if (cur != null) {
            switch (tri) {
                case PRIX_CROISSANT -> { keyset = " AND (o.prix, o.id) > (?, ?)"; params.add(cur.prix()); params.add(cur.offreId()); }
                case PRIX_DECROISSANT -> { keyset = " AND (o.prix, o.id) < (?, ?)"; params.add(cur.prix()); params.add(cur.offreId()); }
                case NOUVEAUTE -> { keyset = " AND o.id < ?"; params.add(cur.offreId()); }
                default -> throw new IllegalArgumentException("Pagination par curseur indisponible pour ce tri");
            }
        }
        String ordre = switch (tri) {
            case PRIX_CROISSANT -> "o.prix ASC, o.id ASC";
            case PRIX_DECROISSANT -> "o.prix DESC, o.id DESC";
            case NOUVEAUTE -> "o.id DESC";
            case PERTINENCE -> ft ? "score DESC, o.id DESC" : "o.id DESC";
        };
        int limite = k.getTaille();
        int decalage = cur != null ? 0 : k.getPage() * limite;
        params.add(limite);
        params.add(decalage);

        String sql = "SELECT o.id, p.id, p.nom, p.marque, b.nom, o.prix, o.etat, o.stock_physique - o.stock_reserve, "
                + "o.note_moyenne, " + score + " AS score" + FROM + "WHERE " + where + keyset
                + " ORDER BY " + ordre + " LIMIT ? OFFSET ?";
        List<ResultatOffre> liste = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            lier(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal note = rs.getBigDecimal(9);
                    liste.add(new ResultatOffre(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4), rs.getString(5),
                            rs.getBigDecimal(6), EtatOffre.valueOf(rs.getString(7)), rs.getInt(8),
                            note == null ? null : note.doubleValue()));
                }
            }
        }
        Curseur suivant = null;
        if (tri != Tri.PERTINENCE && liste.size() == limite) {
            ResultatOffre dernier = liste.get(liste.size() - 1);
            suivant = new Curseur(dernier.prix(), dernier.offreId());
        }
        return new Page(liste, total, suivant);
    }

    // ------------------------------------------------------------------ facettes
    @Override
    public Facettes facettes(Connection c, CritereRecherche k, List<Long> categorieIds) throws SQLException {
        String[] mots = mots(k.getTexte());
        boolean ft = FULLTEXT && mots.length > 0 && tousAssezLongs(mots);
        Map<String, Fragment> f = fragments(k, categorieIds, mots, ft);

        List<Facette> facettes = new ArrayList<>();
        facettes.add(new Facette("categorie", "Catégorie", compter(c, f, "categorie",
                "SELECT c.id, c.nom, COUNT(*) n" + FROM + "JOIN categorie c ON c.id = p.categorie_id WHERE %WHERE% "
                        + "GROUP BY c.id, c.nom ORDER BY n DESC, c.nom LIMIT 30")));
        facettes.add(new Facette("marque", "Marque", compter(c, f, "marque",
                "SELECT p.marque, p.marque, COUNT(*) n" + FROM + "WHERE %WHERE% AND p.marque IS NOT NULL "
                        + "GROUP BY p.marque ORDER BY n DESC, p.marque LIMIT 30")));
        facettes.add(new Facette("boutique", "Vendeur", compter(c, f, "boutique",
                "SELECT b.id, b.nom, COUNT(*) n" + FROM + "WHERE %WHERE% GROUP BY b.id, b.nom ORDER BY n DESC, b.nom LIMIT 30")));
        facettes.add(new Facette("etat", "État", compter(c, f, "etat",
                "SELECT o.etat, o.etat, COUNT(*) n" + FROM + "WHERE %WHERE% GROUP BY o.etat ORDER BY o.etat")));

        Map<String, List<ValeurFacette>> attrs = attributs(c, f, Set.of(), null);
        for (String nom : k.getAttributs().keySet()) {     // facette d'un attribut déjà filtré : on ignore son propre filtre
            attrs.put(nom, attributs(c, f, Set.of("attr:" + nom), nom).getOrDefault(nom, List.of()));
        }
        for (Map.Entry<String, List<ValeurFacette>> e : attrs.entrySet())
            facettes.add(new Facette("attr:" + e.getKey(), majuscule(e.getKey()), e.getValue()));

        BigDecimal min = null, max = null;
        List<Object> p = new ArrayList<>();
        String sql = "SELECT MIN(o.prix), MAX(o.prix)" + FROM + "WHERE " + where(f, Set.of("prix"), p);
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            lier(ps, p);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) { min = rs.getBigDecimal(1); max = rs.getBigDecimal(2); } }
        }
        return new Facettes(facettes, min, max);
    }

    private List<ValeurFacette> compter(Connection c, Map<String, Fragment> f, String exclu, String modele) throws SQLException {
        List<Object> p = new ArrayList<>();
        String sql = modele.replace("%WHERE%", where(f, Set.of(exclu), p));
        List<ValeurFacette> valeurs = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            lier(ps, p);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) valeurs.add(new ValeurFacette(rs.getString(1), rs.getString(2), rs.getLong(3)));
            }
        }
        return valeurs;
    }

    private Map<String, List<ValeurFacette>> attributs(Connection c, Map<String, Fragment> f, Set<String> exclus, String nomUnique) throws SQLException {
        List<Object> p = new ArrayList<>();
        String sql = "SELECT ap.nom, ap.valeur, COUNT(DISTINCT o.id) n" + FROM
                + "JOIN attribut_produit ap ON ap.produit_id = p.id WHERE " + where(f, exclus, p)
                + (nomUnique != null ? " AND ap.nom = ?" : "")
                + " GROUP BY ap.nom, ap.valeur ORDER BY ap.nom, n DESC, ap.valeur LIMIT 200";
        if (nomUnique != null) p.add(nomUnique);
        Map<String, List<ValeurFacette>> m = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            lier(ps, p);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next())
                    m.computeIfAbsent(rs.getString(1), x -> new ArrayList<>())
                            .add(new ValeurFacette(rs.getString(2), rs.getString(2), rs.getLong(3)));
            }
        }
        return m;
    }

    // ------------------------------------------------------------------ fiche
    @Override
    public Optional<FicheOffre> ficheOffre(Connection c, long offreId) throws SQLException {
        String sql = "SELECT o.id, p.id, p.nom, p.description, p.marque, b.id, b.nom, o.prix, o.etat, "
                + "o.stock_physique - o.stock_reserve, o.note_moyenne, o.active, "
                + "(SELECT COUNT(*) FROM avis a WHERE a.offre_id = o.id) "
                + "FROM offre o JOIN produit p ON p.id = o.produit_id JOIN boutique b ON b.id = o.boutique_id WHERE o.id = ?";
        long produitId;
        FicheOffre base;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, offreId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                produitId = rs.getLong(2);
                BigDecimal note = rs.getBigDecimal(11);
                base = new FicheOffre(rs.getLong(1), produitId, rs.getString(3), rs.getString(4), rs.getString(5),
                        rs.getLong(6), rs.getString(7), rs.getBigDecimal(8), EtatOffre.valueOf(rs.getString(9)),
                        rs.getInt(10), note == null ? null : note.doubleValue(), rs.getInt(13), rs.getBoolean(12),
                        new LinkedHashMap<>());
            }
        }
        try (PreparedStatement ps = c.prepareStatement("SELECT nom, valeur FROM attribut_produit WHERE produit_id = ? ORDER BY id")) {
            ps.setLong(1, produitId);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) base.attributs().put(rs.getString(1), rs.getString(2)); }
        }
        return Optional.of(base);
    }

    // ------------------------------------------------------------------ construction des filtres
    private Map<String, Fragment> fragments(CritereRecherche k, List<Long> categorieIds, String[] mots, boolean ft) {
        Map<String, Fragment> f = new LinkedHashMap<>();
        if (mots.length > 0) {
            if (ft) {
                f.put("texte", new Fragment(MATCH, List.of(requeteBooleenne(mots))));
            } else {                       // mots courts ou FULLTEXT désactivé : LIKE
                StringBuilder sb = new StringBuilder();
                List<Object> p = new ArrayList<>();
                for (String m : mots) {
                    if (sb.length() > 0) sb.append(" AND ");
                    sb.append("(p.nom LIKE ? OR p.description LIKE ?)");
                    p.add("%" + m + "%");
                    p.add("%" + m + "%");
                }
                f.put("texte", new Fragment(sb.toString(), p));
            }
        }
        if (categorieIds != null && !categorieIds.isEmpty())
            f.put("categorie", new Fragment("p.categorie_id IN (" + marques(categorieIds.size()) + ")", new ArrayList<>(categorieIds)));
        if (k.getPrixMin() != null || k.getPrixMax() != null) {
            List<String> cond = new ArrayList<>();
            List<Object> p = new ArrayList<>();
            if (k.getPrixMin() != null) { cond.add("o.prix >= ?"); p.add(k.getPrixMin()); }
            if (k.getPrixMax() != null) { cond.add("o.prix <= ?"); p.add(k.getPrixMax()); }
            f.put("prix", new Fragment(String.join(" AND ", cond), p));
        }
        if (!k.getBoutiques().isEmpty())
            f.put("boutique", new Fragment("o.boutique_id IN (" + marques(k.getBoutiques().size()) + ")", new ArrayList<>(k.getBoutiques())));
        if (!k.getMarques().isEmpty())
            f.put("marque", new Fragment("p.marque IN (" + marques(k.getMarques().size()) + ")", new ArrayList<>(k.getMarques())));
        if (!k.getEtats().isEmpty()) {
            List<Object> p = new ArrayList<>();
            for (EtatOffre e : k.getEtats()) p.add(e.name());
            f.put("etat", new Fragment("o.etat IN (" + marques(p.size()) + ")", p));
        }
        if (k.isDisponibleSeulement())
            f.put("dispo", new Fragment("o.stock_physique - o.stock_reserve > 0", List.of()));
        if (k.getNoteMin() != null)
            f.put("note", new Fragment("o.note_moyenne >= ?", List.of(k.getNoteMin())));
        for (Map.Entry<String, Set<String>> e : k.getAttributs().entrySet()) {
            if (e.getValue().isEmpty()) continue;
            List<Object> p = new ArrayList<>();
            p.add(e.getKey());
            p.addAll(e.getValue());
            f.put("attr:" + e.getKey(), new Fragment("EXISTS (SELECT 1 FROM attribut_produit ap WHERE ap.produit_id = p.id "
                    + "AND ap.nom = ? AND ap.valeur IN (" + marques(e.getValue().size()) + "))", p));
        }
        return f;
    }

    private static String where(Map<String, Fragment> f, Set<String> exclus, List<Object> params) {
        StringBuilder sb = new StringBuilder(BASE);
        for (Map.Entry<String, Fragment> e : f.entrySet()) {
            if (exclus.contains(e.getKey())) continue;
            sb.append(" AND ").append(e.getValue().sql());
            params.addAll(e.getValue().params());
        }
        return sb.toString();
    }

    private static void lier(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
    }

    /** "?, ?, ?" — uniquement des marqueurs : les valeurs saisies ne sont jamais concaténées. */
    private static String marques(int n) { return String.join(", ", Collections.nCopies(n, "?")); }

    private static String[] mots(String texte) {
        if (texte == null || texte.isBlank()) return new String[0];
        return Arrays.stream(texte.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}_]+")).filter(s -> !s.isEmpty()).limit(8).toArray(String[]::new);
    }

    private static boolean tousAssezLongs(String[] mots) {
        for (String m : mots) if (m.length() < 3) return false;   // innodb_ft_min_token_size = 3
        return true;
    }

    /** « +mot1* +mot2* » : tous les mots doivent être présents, en préfixe. */
    private static String requeteBooleenne(String[] mots) {
        StringBuilder sb = new StringBuilder();
        for (String m : mots) sb.append("+").append(m).append("* ");
        return sb.toString().trim();
    }

    private static String majuscule(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }
}
