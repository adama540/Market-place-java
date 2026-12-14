package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.util.*;

/** Critères d'une recherche à facettes (EF-09 à EF-12). Construction fluide. */
public class CritereRecherche {
    private String texte;
    private Long categorieId;
    private BigDecimal prixMin, prixMax;
    private final Set<Long> boutiques = new LinkedHashSet<>();
    private final Set<String> marques = new TreeSet<>();
    private final Set<EtatOffre> etats = new LinkedHashSet<>();
    private final Map<String, Set<String>> attributs = new TreeMap<>();
    private boolean disponibleSeulement;
    private Integer noteMin;
    private Tri tri = Tri.PERTINENCE;
    private int page;
    private int taille = 20;
    private Curseur curseur;
    private boolean avecTotal = true;

    public CritereRecherche texte(String t) { this.texte = t; return this; }
    public CritereRecherche categorie(Long id) { this.categorieId = id; return this; }
    public CritereRecherche prix(BigDecimal min, BigDecimal max) { this.prixMin = min; this.prixMax = max; return this; }
    public CritereRecherche boutique(long id) { boutiques.add(id); return this; }
    public CritereRecherche marque(String m) { marques.add(m); return this; }
    public CritereRecherche etat(EtatOffre e) { etats.add(e); return this; }
    public CritereRecherche attribut(String nom, String valeur) { attributs.computeIfAbsent(nom, k -> new TreeSet<>()).add(valeur); return this; }
    public CritereRecherche disponibleSeulement(boolean b) { this.disponibleSeulement = b; return this; }
    public CritereRecherche noteMin(Integer n) { this.noteMin = n; return this; }
    public CritereRecherche tri(Tri t) { this.tri = t; return this; }
    public CritereRecherche page(int p) { this.page = p; return this; }
    public CritereRecherche taille(int t) { this.taille = t; return this; }
    public CritereRecherche curseur(Curseur c) { this.curseur = c; return this; }
    public CritereRecherche avecTotal(boolean b) { this.avecTotal = b; return this; }

    public String getTexte() { return texte; }
    public Long getCategorieId() { return categorieId; }
    public BigDecimal getPrixMin() { return prixMin; }
    public BigDecimal getPrixMax() { return prixMax; }
    public Set<Long> getBoutiques() { return boutiques; }
    public Set<String> getMarques() { return marques; }
    public Set<EtatOffre> getEtats() { return etats; }
    public Map<String, Set<String>> getAttributs() { return attributs; }
    public boolean isDisponibleSeulement() { return disponibleSeulement; }
    public Integer getNoteMin() { return noteMin; }
    public Tri getTri() { return tri; }
    public int getPage() { return page; }
    public int getTaille() { return taille; }
    public Curseur getCurseur() { return curseur; }
    public boolean isAvecTotal() { return avecTotal; }

    /** Clé de cache des facettes : tous les filtres, mais ni la page, ni le tri, ni le curseur. */
    public String cleFacettes() {
        String t = texte == null ? "" : texte.trim().toLowerCase(Locale.ROOT);
        return String.join("|", t, String.valueOf(categorieId), String.valueOf(prixMin), String.valueOf(prixMax),
                boutiques.toString(), marques.toString(), etats.toString(), attributs.toString(),
                String.valueOf(disponibleSeulement), String.valueOf(noteMin));
    }
}
