package sn.isep.marche.modele;

import java.math.BigDecimal;

public class LigneCommande {
    private long id;
    private long offreId;
    private int quantite;
    private BigDecimal prixUnitaire;     // figé à la validation du panier (RG-05)
    private BigDecimal tauxCommission;   // figé (RG-08)
    private BigDecimal commission;       // RG-09

    public BigDecimal sousTotal() { return prixUnitaire.multiply(BigDecimal.valueOf(quantite)); }
    public BigDecimal netVendeur() { return Commission.net(sousTotal(), commission); }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getOffreId() { return offreId; }
    public void setOffreId(long v) { this.offreId = v; }
    public int getQuantite() { return quantite; }
    public void setQuantite(int q) { this.quantite = q; }
    public BigDecimal getPrixUnitaire() { return prixUnitaire; }
    public void setPrixUnitaire(BigDecimal p) { this.prixUnitaire = p; }
    public BigDecimal getTauxCommission() { return tauxCommission; }
    public void setTauxCommission(BigDecimal t) { this.tauxCommission = t; }
    public BigDecimal getCommission() { return commission; }
    public void setCommission(BigDecimal c) { this.commission = c; }
}
