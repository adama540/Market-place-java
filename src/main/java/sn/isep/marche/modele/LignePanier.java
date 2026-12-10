package sn.isep.marche.modele;

import java.math.BigDecimal;

/** Ligne de panier avec les informations de l'offre (chargées en une seule requête, sans N+1). */
public class LignePanier {
    private final long offreId;
    private final int quantite;
    private final BigDecimal prixUnitaire;
    private final long boutiqueId;
    private final String boutiqueNom;
    private final String produitNom;
    private final long categorieId;
    private final int stockDisponible;
    private final boolean active;

    public LignePanier(long offreId, int quantite, BigDecimal prixUnitaire, long boutiqueId, String boutiqueNom,
                       String produitNom, long categorieId, int stockDisponible, boolean active) {
        this.offreId = offreId; this.quantite = quantite; this.prixUnitaire = prixUnitaire;
        this.boutiqueId = boutiqueId; this.boutiqueNom = boutiqueNom; this.produitNom = produitNom;
        this.categorieId = categorieId; this.stockDisponible = stockDisponible; this.active = active;
    }

    public BigDecimal sousTotal() { return prixUnitaire.multiply(BigDecimal.valueOf(quantite)); }

    public long getOffreId() { return offreId; }
    public int getQuantite() { return quantite; }
    public BigDecimal getPrixUnitaire() { return prixUnitaire; }
    public long getBoutiqueId() { return boutiqueId; }
    public String getBoutiqueNom() { return boutiqueNom; }
    public String getProduitNom() { return produitNom; }
    public long getCategorieId() { return categorieId; }
    public int getStockDisponible() { return stockDisponible; }
    public boolean isActive() { return active; }
}
