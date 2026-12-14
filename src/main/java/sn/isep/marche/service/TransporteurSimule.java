package sn.isep.marche.service;

import sn.isep.marche.modele.StatutSuivi;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Simule un transporteur : EXPEDIEE → EN_TRANSIT → LIVREE, ou ECHEC pour les colis déclarés en échec. */
public class TransporteurSimule implements Transporteur {
    private final Set<String> colisEnEchec = ConcurrentHashMap.newKeySet();

    public void simulerEchec(String numeroSuivi) { colisEnEchec.add(numeroSuivi); }

    @Override
    public Optional<StatutSuivi> evenementSuivant(String numeroSuivi, StatutSuivi dernier) {
        if (dernier != StatutSuivi.EXPEDIEE && dernier != StatutSuivi.EN_TRANSIT) return Optional.empty();
        if (colisEnEchec.contains(numeroSuivi)) return Optional.of(StatutSuivi.ECHEC);
        return Optional.of(dernier == StatutSuivi.EXPEDIEE ? StatutSuivi.EN_TRANSIT : StatutSuivi.LIVREE);
    }
}
