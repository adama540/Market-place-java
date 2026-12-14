package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.util.List;

public record TableauDeBordVendeur(int sousCommandesATraiter, List<OffreAlerte> offresSousSeuil, BigDecimal chiffreAffairesDuMois) {}
