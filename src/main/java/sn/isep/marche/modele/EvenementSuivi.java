package sn.isep.marche.modele;

import java.time.LocalDateTime;

public class EvenementSuivi {
    private final StatutSuivi statut;
    private final LocalDateTime date;

    public EvenementSuivi(StatutSuivi statut, LocalDateTime date) { this.statut = statut; this.date = date; }
    public StatutSuivi getStatut() { return statut; }
    public LocalDateTime getDate() { return date; }
}
