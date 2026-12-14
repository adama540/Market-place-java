package sn.isep.marche.modele;

import java.util.LinkedHashMap;
import java.util.Map;

public class Produit {
    private long id;
    private String nom;
    private String description;
    private String marque;
    private long categorieId;
    private final Map<String, String> attributs = new LinkedHashMap<>(); // couleur, taille, matière...

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getDescription() { return description; }
    public void setDescription(String d) { this.description = d; }
    public String getMarque() { return marque; }
    public void setMarque(String marque) { this.marque = marque; }
    public long getCategorieId() { return categorieId; }
    public void setCategorieId(long c) { this.categorieId = c; }
    public Map<String, String> getAttributs() { return attributs; }
}
