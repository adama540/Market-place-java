package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Part d'une commande revenant à un vendeur (EF-17). */
public class SousCommande {
    private long id;
    private long commandeId;
    private long boutiqueId;
    private StatutSousCommande statut = StatutSousCommande.EN_ATTENTE;
    private BigDecimal sousTotal = BigDecimal.ZERO;
    private final List<LigneCommande> lignes = new ArrayList<>();

    public BigDecimal calculerSousTotal() {
        BigDecimal t = BigDecimal.ZERO;
        for (LigneCommande l : lignes) t = t.add(l.sousTotal());
        return t;
    }

    public BigDecimal commissionTotale() {
        BigDecimal t = BigDecimal.ZERO;
        for (LigneCommande l : lignes) t = t.add(l.getCommission());
        return t;
    }

    /** RG-13 : seules les transitions autorisées sont acceptées. */
    public void changerStatut(StatutSousCommande cible) {
        if (!statut.peutPasserA(cible))
            throw new MetierException("Transition de statut interdite : " + statut + " → " + cible);
        statut = cible;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getCommandeId() { return commandeId; }
    public void setCommandeId(long v) { this.commandeId = v; }
    public long getBoutiqueId() { return boutiqueId; }
    public void setBoutiqueId(long v) { this.boutiqueId = v; }
    public StatutSousCommande getStatut() { return statut; }
    public void setStatut(StatutSousCommande s) { this.statut = s; }
    public BigDecimal getSousTotal() { return sousTotal; }
    public void setSousTotal(BigDecimal s) { this.sousTotal = s; }
    public List<LigneCommande> getLignes() { return lignes; }
}
