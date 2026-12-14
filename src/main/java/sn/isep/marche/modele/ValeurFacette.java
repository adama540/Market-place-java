package sn.isep.marche.modele;

/** Une valeur possible d'une facette et le nombre de résultats correspondants (EF-11), ex. rouge (12). */
public record ValeurFacette(String valeur, String libelle, long nombre) {}
