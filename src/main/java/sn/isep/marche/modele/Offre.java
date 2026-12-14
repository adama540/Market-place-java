package sn.isep.marche.modele;

import java.math.BigDecimal;

/** Offre d'un vendeur sur un produit (EF-07). POJO sans dépendance JDBC. */
public class Offre {
    private long id;
    private long produitId;
    private long boutiqueId;
    private BigDecimal prix;
    private EtatOffre etat = EtatOffre.NEUF;
    private int stockPhysique;
    private int stockReserve;
    private int seuilAlerte = 5;
    private boolean active = true;
    private int version;

    /** RG-03 : disponible = physique - réservé. */
    public int stockDisponible() { return stockPhysique - stockReserve; }

    public boolean sousSeuilAlerte() { return stockDisponible() <= seuilAlerte; }

    public void reserver(int q) {
        verifierQuantite(q);
        if (q > stockDisponible()) throw new StockInsuffisantException(id, q, stockDisponible());
        stockReserve += q;
    }

    public void liberer(int q) {
        verifierQuantite(q);
        if (q > stockReserve) throw new MetierException("Libération supérieure au stock réservé");
        stockReserve -= q;
    }

    /** Sortie définitive au paiement (EF-14). */
    public void decrementer(int q) {
        verifierQuantite(q);
        if (q > stockReserve) throw new MetierException("Sortie supérieure au stock réservé");
        stockReserve -= q;
        stockPhysique -= q;
    }

    private static void verifierQuantite(int q) {
        if (q <= 0) throw new MetierException("La quantité doit être strictement positive");
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getProduitId() { return produitId; }
    public void setProduitId(long v) { this.produitId = v; }
    public long getBoutiqueId() { return boutiqueId; }
    public void setBoutiqueId(long v) { this.boutiqueId = v; }
    public BigDecimal getPrix() { return prix; }
    public void setPrix(BigDecimal prix) { this.prix = prix; }
    public EtatOffre getEtat() { return etat; }
    public void setEtat(EtatOffre etat) { this.etat = etat; }
    public int getStockPhysique() { return stockPhysique; }
    public void setStockPhysique(int v) { this.stockPhysique = v; }
    public int getStockReserve() { return stockReserve; }
    public void setStockReserve(int v) { this.stockReserve = v; }
    public int getSeuilAlerte() { return seuilAlerte; }
    public void setSeuilAlerte(int v) { this.seuilAlerte = v; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
}
