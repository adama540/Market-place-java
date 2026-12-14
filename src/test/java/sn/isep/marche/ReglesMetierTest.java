package sn.isep.marche;

import org.junit.jupiter.api.Test;
import sn.isep.marche.modele.*;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/** Tests unitaires purs (sans base de données) : RG-03, RG-08, RG-09, RG-11, RG-12, RG-13. */
class ReglesMetierTest {

    @Test
    void RG08_prioriteDuTauxDeCommission() {
        BigDecimal vendeur = new BigDecimal("0.20"), categorie = new BigDecimal("0.05"), defaut = new BigDecimal("0.10");
        assertEquals(vendeur, Commission.tauxApplicable(vendeur, categorie, defaut));
        assertEquals(categorie, Commission.tauxApplicable(null, categorie, defaut));
        assertEquals(defaut, Commission.tauxApplicable(null, null, defaut));
    }

    @Test
    void RG09_commissionEtNetVendeurEnBigDecimal() {
        BigDecimal commission = Commission.calculer(new BigDecimal("12500.00"), 3, new BigDecimal("0.10"));
        assertEquals(new BigDecimal("3750.00"), commission);
        assertEquals(new BigDecimal("33750.00"), Commission.net(new BigDecimal("37500.00"), commission));
        // arrondi : 99.99 x 3 x 0.0725 = 21.747825 -> 21.75
        assertEquals(new BigDecimal("21.75"), Commission.calculer(new BigDecimal("99.99"), 3, new BigDecimal("0.0725")));
    }

    @Test
    void RG13_transitionsDeStatutDUneSousCommande() {
        SousCommande sc = new SousCommande();
        for (StatutSousCommande s : new StatutSousCommande[]{StatutSousCommande.PAYEE, StatutSousCommande.EN_PREPARATION,
                StatutSousCommande.EXPEDIEE, StatutSousCommande.LIVREE}) {
            sc.changerStatut(s);
            assertEquals(s, sc.getStatut());
        }
        SousCommande neuve = new SousCommande();
        assertThrows(MetierException.class, () -> neuve.changerStatut(StatutSousCommande.EXPEDIEE));      // saut interdit
        assertThrows(MetierException.class, () -> sc.changerStatut(StatutSousCommande.EN_PREPARATION));   // retour arrière
        assertTrue(StatutSousCommande.PAYEE.peutPasserA(StatutSousCommande.ANNULEE));
        assertFalse(StatutSousCommande.EXPEDIEE.peutPasserA(StatutSousCommande.ANNULEE));
    }

    @Test
    void RG12_leStatutDeLaCommandeDecouleDesSousCommandes() {
        Commande cmd = commande(StatutSousCommande.LIVREE, StatutSousCommande.LIVREE);
        cmd.recalculerStatut();
        assertEquals(StatutCommande.LIVREE, cmd.getStatut());

        cmd = commande(StatutSousCommande.LIVREE, StatutSousCommande.EXPEDIEE);
        cmd.recalculerStatut();
        assertEquals(StatutCommande.EXPEDIEE, cmd.getStatut());

        cmd = commande(StatutSousCommande.ANNULEE, StatutSousCommande.LIVREE);   // sous-commande annulée ignorée
        cmd.recalculerStatut();
        assertEquals(StatutCommande.LIVREE, cmd.getStatut());

        cmd = commande(StatutSousCommande.ANNULEE, StatutSousCommande.ANNULEE);
        cmd.recalculerStatut();
        assertEquals(StatutCommande.ANNULEE, cmd.getStatut());
    }

    @Test
    void RG11_annulationInterditeSiExpedieeOuLivree() {
        Commande payee = commande(StatutSousCommande.PAYEE, StatutSousCommande.EN_PREPARATION);
        payee.setStatut(StatutCommande.PAYEE);
        assertTrue(payee.peutEtreAnnulee());

        Commande expediee = commande(StatutSousCommande.PAYEE, StatutSousCommande.EXPEDIEE);
        expediee.setStatut(StatutCommande.PAYEE);
        assertFalse(expediee.peutEtreAnnulee());

        Commande expiree = commande(StatutSousCommande.ANNULEE, StatutSousCommande.ANNULEE);
        expiree.setStatut(StatutCommande.EXPIREE);
        assertFalse(expiree.peutEtreAnnulee());
    }

    @Test
    void RG03_stockDisponibleJamaisNegatif() {
        Offre o = new Offre();
        o.setStockPhysique(5);
        o.reserver(5);
        assertEquals(0, o.stockDisponible());
        assertThrows(StockInsuffisantException.class, () -> o.reserver(1));
        o.liberer(2);
        assertEquals(2, o.stockDisponible());
    }

    private static Commande commande(StatutSousCommande a, StatutSousCommande b) {
        Commande c = new Commande();
        for (StatutSousCommande s : new StatutSousCommande[]{a, b}) {
            SousCommande sc = new SousCommande();
            sc.setStatut(s);
            c.getSousCommandes().add(sc);
        }
        return c;
    }
}
