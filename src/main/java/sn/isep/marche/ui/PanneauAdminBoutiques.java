package sn.isep.marche.ui;

import sn.isep.marche.modele.*;
import sn.isep.marche.util.Formats;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** EF-03 (modération), EF-31 (tableau de bord administrateur), taux de commission par vendeur (RG-08). */
public class PanneauAdminBoutiques extends JPanel implements Rafraichissable {
    private final Contexte ctx;
    private final JLabel aValider = Theme.titre("—");
    private final JLabel commissions = Theme.titre("—");
    private final JComboBox<String> filtre = new JComboBox<>(new String[]{"En attente de validation", "Validées", "Suspendues"});
    private final ModeleTable<Boutique> modele = new ModeleTable<Boutique>(
            new String[]{"N°", "Boutique", "Propriétaire n°", "Statut", "Commission"},
            b -> b.getId(), b -> b.getNom(), b -> b.getProprietaireId(), b -> Libelles.boutique(b.getStatut()), b -> Libelles.taux(b.getTauxCommission()));
    private final JTable table = Tableaux.creer(modele);

    public PanneauAdminBoutiques(Contexte ctx) {
        super(new BorderLayout(8, 8));
        this.ctx = ctx;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(Theme.titre("Boutiques"), BorderLayout.NORTH);

        JPanel kpi = new JPanel(new GridLayout(1, 2, 12, 0));
        kpi.add(carte("Boutiques à valider", aValider));
        kpi.add(carte("Commissions perçues ce mois-ci", commissions));
        JPanel liste = new JPanel(new BorderLayout(0, 6));
        JPanel barre = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        barre.add(new JLabel("Afficher :"));
        barre.add(filtre);
        filtre.addActionListener(e -> rafraichir());
        liste.add(barre, BorderLayout.NORTH);
        liste.add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel centre = new JPanel(new BorderLayout(0, 8));
        centre.add(kpi, BorderLayout.NORTH);
        centre.add(liste, BorderLayout.CENTER);
        add(centre, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.add(Theme.bouton("Valider", e -> valider()));
        actions.add(Theme.bouton("Suspendre…", e -> suspendre()));
        actions.add(Theme.bouton("Réactiver", e -> reactiver()));
        actions.add(Theme.bouton("Taux de commission…", e -> taux()));
        add(actions, BorderLayout.SOUTH);
    }

    private static JPanel carte(String libelle, JLabel valeur) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createTitledBorder(libelle));
        valeur.setHorizontalAlignment(SwingConstants.CENTER);
        p.add(valeur);
        return p;
    }

    private StatutBoutique statutFiltre() {
        return switch (filtre.getSelectedIndex()) {
            case 1 -> StatutBoutique.VALIDEE;
            case 2 -> StatutBoutique.SUSPENDUE;
            default -> StatutBoutique.EN_ATTENTE;
        };
    }

    @Override
    public void rafraichir() {
        StatutBoutique statut = statutFiltre();
        Taches.executer(this, () -> {
            List<Object> r = new ArrayList<>();
            r.add(ctx.boutiques.boutiquesParStatut(statut));
            r.add(ctx.tableauxDeBord.admin());
            return r;
        }, r -> {
            @SuppressWarnings("unchecked") List<Boutique> boutiques = (List<Boutique>) r.get(0);
            TableauDeBordAdmin t = (TableauDeBordAdmin) r.get(1);
            modele.setLignes(boutiques);
            aValider.setText(String.valueOf(t.boutiquesAValider()));
            commissions.setText(Formats.montant(t.commissionsPercuesDuMois()));
        });
    }

    private Boutique choisie() {
        Boutique b = Tableaux.selectionnee(table, modele);
        if (b == null) Dialogues.info(this, "Sélectionnez d'abord une boutique.");
        return b;
    }

    private void valider() {
        Boutique b = choisie();
        if (b != null) Taches.lancer(this, () -> ctx.boutiques.valider(b.getId()), this::rafraichir);
    }

    private void suspendre() {
        Boutique b = choisie();
        if (b == null) return;
        if (!Dialogues.confirmer(this, "Suspendre la boutique « " + b.getNom() + " » ?\nToutes ses offres seront désactivées.")) return;
        Taches.executer(this, () -> ctx.boutiques.suspendre(b.getId()), n -> {
            Dialogues.info(this, "Boutique suspendue (" + n + " offre(s) désactivée(s)).");
            rafraichir();
        });
    }

    private void reactiver() {
        Boutique b = choisie();
        if (b != null) Taches.lancer(this, () -> ctx.boutiques.reactiver(b.getId()), this::rafraichir);
    }

    private void taux() {
        Boutique b = choisie();
        if (b == null) return;
        Formulaire form = new Formulaire();
        JTextField champ = form.ajouter("taux", "Taux en % (vide = taux par défaut)", new JTextField(
                b.getTauxCommission() == null ? "" : Libelles.taux(b.getTauxCommission()).replace(" %", ""), 8));
        new DialogueFormulaire(SwingUtilities.getWindowAncestor(this), "Commission de « " + b.getNom() + " »", "Enregistrer", form, () -> {
            BigDecimal t = Libelles.enFraction(champ.getText(), "taux");
            ctx.boutiques.parametrerCommission(b.getId(), t);
            return t;
        }, this::rafraichir).setVisible(true);
    }
}
