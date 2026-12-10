package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Boutique {
    private Long id;
    private Long vendeurId;
    private String nom;
    private String description;
    private String coordonneesReversement;
    private StatutBoutique statut;
    private BigDecimal tauxCommission; // Nullable : si null, priorité catégorie puis 10% (RG-08)
    private LocalDateTime dateCreation;

    public Boutique() {
    }

    public Boutique(Long id, Long vendeurId, String nom, String description, String coordonneesReversement, StatutBoutique statut, BigDecimal tauxCommission, LocalDateTime dateCreation) {
        this.id = id;
        this.vendeurId = vendeurId;
        this.nom = nom;
        this.description = description;
        this.coordonneesReversement = coordonneesReversement;
        this.statut = statut;
        this.tauxCommission = tauxCommission;
        this.dateCreation = dateCreation;
    }

    public boolean peutPublierOffres() {
        return this.statut == StatutBoutique.VALIDEE;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getVendeurId() { return vendeurId; }
    public void setVendeurId(Long vendeurId) { this.vendeurId = vendeurId; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCoordonneesReversement() { return coordonneesReversement; }
    public void setCoordonneesReversement(String coordonneesReversement) { this.coordonneesReversement = coordonneesReversement; }

    public StatutBoutique getStatut() { return statut; }
    public void setStatut(StatutBoutique statut) { this.statut = statut; }

    public BigDecimal getTauxCommission() { return tauxCommission; }
    public void setTauxCommission(BigDecimal tauxCommission) { this.tauxCommission = tauxCommission; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
}