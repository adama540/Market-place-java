package sn.isep.marche.service;

import sn.isep.marche.modele.StatutSuivi;

import java.util.Optional;

/** Système externe « Transporteur » : fournit les événements de suivi des colis (EF-26). */
public interface Transporteur {
    /** Prochain événement du colis après `dernier`, ou vide s'il n'y en a plus. */
    Optional<StatutSuivi> evenementSuivant(String numeroSuivi, StatutSuivi dernier);
}
