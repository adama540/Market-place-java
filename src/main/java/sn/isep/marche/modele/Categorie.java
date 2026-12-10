package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class Categorie {
    private long id;
    private String nom;
    private Long parentId;                 // null = catégorie racine
    private BigDecimal tauxCommission;     // null = hérite du taux par défaut (RG-08)
    private final List<Categorie> enfants = new ArrayList<>(); // renseigné par CatalogueService.arbre()

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public BigDecimal getTauxCommission() { return tauxCommission; }
    public void setTauxCommission(BigDecimal t) { this.tauxCommission = t; }
    public List<Categorie> getEnfants() { return enfants; }
}
