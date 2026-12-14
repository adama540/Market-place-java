package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** EF-23 : relevé d'une période — chiffre d'affaires brut, commissions, net à reverser. */
public record ReleveVendeur(String boutique, LocalDate du, LocalDate au, int nbSousCommandes,
                            BigDecimal chiffreAffairesBrut, BigDecimal commissions, BigDecimal netAReverser,
                            List<LigneReleve> lignes) {}
