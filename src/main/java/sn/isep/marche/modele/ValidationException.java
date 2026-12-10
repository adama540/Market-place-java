package sn.isep.marche.modele;

/** Erreur de saisie rattachée à un champ : l'interface affiche le message à côté du champ. */
public class ValidationException extends MetierException {
    private final String champ;
    public ValidationException(String champ, String message) { super(message); this.champ = champ; }
    public String getChamp() { return champ; }
}
