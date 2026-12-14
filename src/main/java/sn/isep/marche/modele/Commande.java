package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Commande {
    private long id;
    private long clientId;
    private long adresseId;
    private StatutCommande statut = StatutCommande.EN_ATTENTE;
    private BigDecimal total = BigDecimal.ZERO;
    private LocalDateTime dateCreation;
    private long ageSecondes;             // âge calculé par MySQL (horloge unique, RG-06)
    private final List<SousCommande> sousCommandes = new ArrayList<>();

    public BigDecimal calculerTotal() {
        BigDecimal t = BigDecimal.ZERO;
        for (SousCommande s : sousCommandes) t = t.add(s.getSousTotal());
        return t;
    }

    /** RG-12 : le statut découle des sous-commandes (le plus en retard des sous-commandes non annulées). */
    public void recalculerStatut() {
        if (statut == StatutCommande.ANNULEE || statut == StatutCommande.EXPIREE) return;
        StatutSousCommande min = null;
        for (SousCommande s : sousCommandes) {
            if (s.getStatut() == StatutSousCommande.ANNULEE) continue;
            if (min == null || s.getStatut().ordinal() < min.ordinal()) min = s.getStatut();
        }
        statut = (min == null) ? StatutCommande.ANNULEE : StatutCommande.valueOf(min.name());
    }

    /** RG-11 : annulable tant qu'aucune sous-commande n'est expédiée ou livrée. */
    public boolean peutEtreAnnulee() {
        if (statut != StatutCommande.EN_ATTENTE && statut != StatutCommande.PAYEE && statut != StatutCommande.EN_PREPARATION)
            return false;
        for (SousCommande s : sousCommandes)
            if (s.getStatut() == StatutSousCommande.EXPEDIEE || s.getStatut() == StatutSousCommande.LIVREE) return false;
        return true;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getClientId() { return clientId; }
    public void setClientId(long v) { this.clientId = v; }
    public long getAdresseId() { return adresseId; }
    public void setAdresseId(long v) { this.adresseId = v; }
    public StatutCommande getStatut() { return statut; }
    public void setStatut(StatutCommande s) { this.statut = s; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal t) { this.total = t; }
    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime d) { this.dateCreation = d; }
    public long getAgeSecondes() { return ageSecondes; }
    public void setAgeSecondes(long a) { this.ageSecondes = a; }
    public List<SousCommande> getSousCommandes() { return sousCommandes; }
}
