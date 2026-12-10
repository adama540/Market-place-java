package sn.isep.marche.modele;

/** Erreur métier affichable telle quelle à l'utilisateur (message en français). */
public class MetierException extends RuntimeException {
    public MetierException(String message) { super(message); }
    public MetierException(String message, Throwable cause) { super(message, cause); }
}
