package sn.isep.marche.modele;

public class StockInsuffisantException extends MetierException {
    private final int demande;
    private final int disponible;

    public StockInsuffisantException(long offreId, int demande, int disponible) {
        super("Stock insuffisant pour l'offre " + offreId + " : demandé " + demande + ", disponible " + disponible);
        this.demande = demande;
        this.disponible = disponible;
    }
    public int getDemande() { return demande; }
    public int getDisponible() { return disponible; }
}
