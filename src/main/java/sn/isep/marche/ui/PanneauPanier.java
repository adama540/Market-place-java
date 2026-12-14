package sn.isep.marche.ui;

import sn.isep.marche.modele.*;
import sn.isep.marche.service.PanierService;
import sn.isep.marche.service.ResultatPaiement;
import sn.isep.marche.util.Formats;

import javax.swing.*;
import java.awt.*;
import java.util.List;

/** EF-16 : panier multi-vendeurs ; validation du panier (EF-17) puis paiement en mode test (EF-20). */
public class PanneauPanier extends JPanel implements Rafraichissable {
    private record Donnees(List<LignePanier> lignes, List<Adresse> adresses) {}
    private record AdresseItem(Adresse a) {
        @Override public String toString() { return a.getLigne() + ", " + a.getVille() + (a.isParDefaut() ? "  (par défaut)" : ""); }
    }

    private final Contexte ctx;
    private final Espace espace;
    private final ModeleTable<LignePanier> modele = new ModeleTable<LignePanier>(
            new String[]{"Produit", "Vendeur", "Prix", "Qté", "Sous-total", "Disponible"},
            l -> l.getProduitNom(), l -> l.getBoutiqueNom(), l -> l.getPrixUnitaire(), l -> l.getQuantite(),
            l -> l.sousTotal(), l -> l.getStockDisponible());
    private final JTable table = Tableaux.creer(modele);
    private final JLabel total = Theme.sousTitre("Total : 0 FCFA");
    private final JComboBox<AdresseItem> comboAdresse = new JComboBox<>();
    private final JCheckBox refuserCarte = new JCheckBox("Simuler un refus de carte (démonstration)");

    public PanneauPanier(Contexte ctx, Espace espace) {
        super(new BorderLayout(8, 8));
        this.ctx = ctx;
        this.espace = espace;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(Theme.titre("Mon panier"), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.add(Theme.bouton("Modifier la quantité", e -> modifier()));
        actions.add(Theme.bouton("Retirer", e -> retirer()));
        actions.add(Theme.bouton("Vider le panier", e -> vider()));

        JPanel livraison = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        livraison.add(new JLabel("Livraison :"));
        livraison.add(comboAdresse);
        livraison.add(Theme.bouton("Nouvelle adresse…", e -> nouvelleAdresse()));

        JPanel validation = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        validation.add(total);
        validation.add(Theme.bouton("Valider et payer", e -> validerEtPayer()));
        validation.add(refuserCarte);

        JPanel bas = new JPanel(new GridLayout(3, 1, 0, 6));
        bas.add(actions);
        bas.add(livraison);
        bas.add(validation);
        add(bas, BorderLayout.SOUTH);
    }

    @Override
    public void rafraichir() {
        Taches.executer(this, () -> new Donnees(ctx.panier.consulter(), ctx.adresses.mesAdresses()), d -> {
            modele.setLignes(d.lignes());
            total.setText("Total : " + Formats.montant(PanierService.total(d.lignes())));
            comboAdresse.removeAllItems();
            for (Adresse a : d.adresses()) comboAdresse.addItem(new AdresseItem(a));
        });
    }

    private LignePanier ligneChoisie() {
        LignePanier l = Tableaux.selectionnee(table, modele);
        if (l == null) Dialogues.info(this, "Sélectionnez d'abord une ligne du panier.");
        return l;
    }

    private void modifier() {
        LignePanier l = ligneChoisie();
        if (l == null) return;
        JSpinner q = new JSpinner(new SpinnerNumberModel(l.getQuantite(), 1, 999, 1));
        if (JOptionPane.showConfirmDialog(this, new Object[]{"Nouvelle quantité pour « " + l.getProduitNom() + " » :", q},
                "Modifier la quantité", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        int quantite = (Integer) q.getValue();
        Taches.lancer(this, () -> ctx.panier.modifierQuantite(l.getOffreId(), quantite), this::rafraichir);
    }

    private void retirer() {
        LignePanier l = ligneChoisie();
        if (l != null) Taches.lancer(this, () -> ctx.panier.retirer(l.getOffreId()), this::rafraichir);
    }

    private void vider() {
        if (!modele.lignes().isEmpty() && Dialogues.confirmer(this, "Vider tout le panier ?"))
            Taches.lancer(this, () -> ctx.panier.vider(), this::rafraichir);
    }

    private void nouvelleAdresse() {
        Formulaire form = new Formulaire();
        JTextField ligne = form.ajouter("ligne", "Adresse", new JTextField(24));
        JTextField ville = form.ajouter("ville", "Ville", new JTextField(24));
        JTextField tel = form.ajouter("telephone", "Téléphone", new JTextField(24));
        JCheckBox defaut = form.ajouter("defaut", "", new JCheckBox("Adresse par défaut"));
        new DialogueFormulaire(SwingUtilities.getWindowAncestor(this), "Nouvelle adresse de livraison", "Enregistrer", form,
                () -> ctx.adresses.ajouter(ligne.getText(), ville.getText(), tel.getText(), defaut.isSelected()),
                this::rafraichir).setVisible(true);
    }

    private void validerEtPayer() {
        AdresseItem adresse = (AdresseItem) comboAdresse.getSelectedItem();
        if (modele.lignes().isEmpty()) { Dialogues.info(this, "Votre panier est vide."); return; }
        if (adresse == null) { Dialogues.info(this, "Ajoutez d'abord une adresse de livraison."); return; }
        if (!Dialogues.confirmer(this, total.getText() + "\n\nConfirmer la commande et payer (mode test) ?")) return;
        ctx.passerelle.refuserLesPaiements(refuserCarte.isSelected());
        long adresseId = adresse.a().getId();
        Taches.executer(this, () -> {
            long id = ctx.commandes.validerPanier(adresseId);                   // réserve le stock, une sous-commande par vendeur
            return new Object[]{id, ctx.paiements.payer(id)};
        }, r -> {
            long id = (Long) r[0];
            ResultatPaiement res = (ResultatPaiement) r[1];
            if (res == ResultatPaiement.REUSSI)
                Dialogues.info(this, "Paiement accepté (mode test). Votre commande n° " + id + " est enregistrée.");
            else
                Dialogues.info(this, "Paiement refusé. La commande n° " + id + " est conservée 15 minutes : vous pouvez la payer depuis « Mes commandes ».");
            espace.aller("commandes");
        });
    }
}
