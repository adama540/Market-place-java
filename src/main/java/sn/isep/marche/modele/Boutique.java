package sn.isep.marche.modele;

import java.math.BigDecimal;

public class Boutique {
    private long id;
    private long proprietaireId;
    private String nom;
    private String description;
    private String reversement;
    private StatutBoutique statut = StatutBoutique.EN_ATTENTE;
    private BigDecimal tauxCommission; // null = pas de taux propre (RG-08)

    public void valider() {
        if (statut != StatutBoutique.EN_ATTENTE) throw new MetierException("Seule une boutique en attente peut être validée");
        statut = StatutBoutique.VALIDEE;
    }
    public void suspendre() {
        if (statut != StatutBoutique.VALIDEE) throw new MetierException("Seule une boutique validée peut être suspendue");
        statut = StatutBoutique.SUSPENDUE;
    }
    public void reactiver() {
        if (statut != StatutBoutique.SUSPENDUE) throw new MetierException("Seule une boutique suspendue peut être réactivée");
        statut = StatutBoutique.VALIDEE;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getProprietaireId() { return proprietaireId; }
    public void setProprietaireId(long v) { this.proprietaireId = v; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getDescription() { return description; }
    public void setDescription(String d) { this.description = d; }
    public String getReversement() { return reversement; }
    public void setReversement(String r) { this.reversement = r; }
    public StatutBoutique getStatut() { return statut; }
    public void setStatut(StatutBoutique s) { this.statut = s; }
    public BigDecimal getTauxCommission() { return tauxCommission; }
    public void setTauxCommission(BigDecimal t) { this.tauxCommission = t; }
}
