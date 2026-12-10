package sn.isep.marche.modele;

import java.math.BigDecimal;

public class Paiement {
    private long id;
    private long commandeId;
    private String idTransaction;
    private BigDecimal montant;
    private StatutPaiement statut;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getCommandeId() { return commandeId; }
    public void setCommandeId(long v) { this.commandeId = v; }
    public String getIdTransaction() { return idTransaction; }
    public void setIdTransaction(String v) { this.idTransaction = v; }
    public BigDecimal getMontant() { return montant; }
    public void setMontant(BigDecimal m) { this.montant = m; }
    public StatutPaiement getStatut() { return statut; }
    public void setStatut(StatutPaiement s) { this.statut = s; }
}
