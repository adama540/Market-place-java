package sn.isep.marche.ui;

import sn.isep.marche.modele.OffreAlerte;
import sn.isep.marche.modele.TableauDeBordVendeur;
import sn.isep.marche.util.Formats;

import javax.swing.*;
import java.awt.*;

/** EF-31 : sous-commandes à traiter, offres sous le seuil d'alerte, chiffre d'affaires du mois. */
public class PanneauTableauBordVendeur extends JPanel implements Rafraichissable {
    private final Contexte ctx;
    private final JLabel aTraiter = Theme.titre("—");
    private final JLabel ca = Theme.titre("—");
    private final ModeleTable<OffreAlerte> modele = new ModeleTable<OffreAlerte>(
            new String[]{"Offre n°", "Produit", "Stock disponible", "Seuil d'alerte"},
            a -> a.offreId(), a -> a.produit(), a -> a.stockDisponible(), a -> a.seuilAlerte());

    public PanneauTableauBordVendeur(Contexte ctx) {
        super(new BorderLayout(8, 12));
        this.ctx = ctx;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(Theme.titre("Tableau de bord"), BorderLayout.NORTH);

        JPanel chiffres = new JPanel(new GridLayout(1, 2, 12, 0));
        chiffres.add(carte("Sous-commandes à traiter", aTraiter));
        chiffres.add(carte("Chiffre d'affaires du mois", ca));
        JPanel centre = new JPanel(new BorderLayout(0, 8));
        centre.add(chiffres, BorderLayout.NORTH);
        JPanel alertes = new JPanel(new BorderLayout());
        alertes.setBorder(BorderFactory.createTitledBorder("Offres sous le seuil d'alerte"));
        alertes.add(new JScrollPane(Tableaux.creer(modele)));
        centre.add(alertes, BorderLayout.CENTER);
        add(centre, BorderLayout.CENTER);
        add(Theme.bouton("Actualiser", e -> rafraichir()), BorderLayout.SOUTH);
    }

    private static JPanel carte(String libelle, JLabel valeur) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createTitledBorder(libelle));
        valeur.setHorizontalAlignment(SwingConstants.CENTER);
        p.add(valeur);
        return p;
    }

    @Override
    public void rafraichir() {
        Taches.executer(this, () -> ctx.tableauxDeBord.vendeur(), (TableauDeBordVendeur t) -> {
            aTraiter.setText(String.valueOf(t.sousCommandesATraiter()));
            ca.setText(Formats.montant(t.chiffreAffairesDuMois()));
            modele.setLignes(t.offresSousSeuil());
        });
    }
}
