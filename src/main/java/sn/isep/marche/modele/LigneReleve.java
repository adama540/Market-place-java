package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record LigneReleve(LocalDateTime date, long commandeId, String produit, int quantite,
                          BigDecimal brut, BigDecimal commission) {
    public BigDecimal net() { return Commission.net(brut, commission); }
}
