package sn.isep.marche.service;

import sn.isep.marche.modele.StatutPaiement;

import java.math.BigDecimal;

/** Vue d'une transaction côté passerelle. */
public record TransactionPaiement(String id, StatutPaiement statut, BigDecimal montant) {}
