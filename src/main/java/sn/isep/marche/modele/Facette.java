package sn.isep.marche.modele;

import java.util.List;

/** cle : "categorie", "marque", "boutique", "etat" ou "attr:<nom>" (ex. attr:couleur). */
public record Facette(String cle, String libelle, List<ValeurFacette> valeurs) {}
