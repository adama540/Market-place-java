package sn.isep.marche.modele;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Expédition d'une sous-commande (EF-25) avec son historique d'événements horodatés (EF-26, EF-27). */
public class Expedition {
    private long id;
    private long sousCommandeId;
    private String transporteur;
    private String numeroSuivi;
    private final List<EvenementSuivi> evenements = new ArrayList<>();   // du plus ancien au plus récent

    public Optional<StatutSuivi> dernierStatut() {
        return evenements.isEmpty() ? Optional.empty() : Optional.of(evenements.get(evenements.size() - 1).getStatut());
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getSousCommandeId() { return sousCommandeId; }
    public void setSousCommandeId(long v) { this.sousCommandeId = v; }
    public String getTransporteur() { return transporteur; }
    public void setTransporteur(String t) { this.transporteur = t; }
    public String getNumeroSuivi() { return numeroSuivi; }
    public void setNumeroSuivi(String n) { this.numeroSuivi = n; }
    public List<EvenementSuivi> getEvenements() { return evenements; }
}
