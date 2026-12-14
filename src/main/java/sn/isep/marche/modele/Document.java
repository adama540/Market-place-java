package sn.isep.marche.modele;

import java.time.LocalDate;
import java.util.List;

/**
 * Document commercial imprimable (EF-32, EF-33) : décrit uniquement des données ; la mise en page
 * (en-tête de la plateforme, tableau, totaux) est faite par l'interface (Imprimeur).
 * totaux : paires {libellé, valeur}.
 */
public record Document(String titre, String numero, LocalDate date, List<String> infos,
                       List<String> entetes, List<List<String>> lignes, List<String[]> totaux) {}
