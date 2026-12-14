package sn.isep.marche.modele;

import java.math.BigDecimal;

/** Curseur de pagination par clé (keyset) : position de la dernière ligne affichée. */
public record Curseur(BigDecimal prix, long offreId) {}
