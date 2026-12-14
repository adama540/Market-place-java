package sn.isep.marche.ui;

import sn.isep.marche.modele.*;

import javax.swing.*;
import java.awt.*;

/** EF-18 (côté vendeur), EF-25, EF-32 : traiter ses sous-commandes, expédier, imprimer bon de préparation et étiquette. */
public class PanneauSousCommandes extends JPanel implements Rafraichissable {
    private final Contexte ctx;
    private final ModeleTable<SousCommande> modele = new ModeleTable<SousCommande>(
            new String[]{"Sous-commande", "Commande", "Statut", "Sous-total"},
            s -> s.getId(), s -> s.getCommandeId(), s -> Libelles.sousCommande(s.getStatut()), s -> s.getSousTotal());
    private final JTable table = Tableaux.creer(modele);

    public PanneauSousCommandes(Contexte ctx) {
        super(new BorderLayout(8, 8));
        this.ctx = ctx;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(Theme.titre("Sous-commandes à traiter"), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.add(Theme.bouton("Préparer", e -> preparer()));
        actions.add(Theme.bouton("Expédier…", e -> expedier()));
        actions.add(Theme.bouton("Bon de préparation", e -> imprimerBon()));
        actions.add(Theme.bouton("Étiquette d'expédition", e -> imprimerEtiquette()));
        actions.add(Theme.bouton("Actualiser", e -> rafraichir()));
        add(actions, BorderLayout.SOUTH);
    }

    @Override
    public void rafraichir() {
        Taches.executer(this, () -> ctx.commandes.mesSousCommandes(0, 50), modele::setLignes);
    }

    private SousCommande choisie() {
        SousCommande s = Tableaux.selectionnee(table, modele);
        if (s == null) Dialogues.info(this, "Sélectionnez d'abord une sous-commande.");
        return s;
    }

    private void preparer() {
        SousCommande s = choisie();
        if (s != null) Taches.lancer(this, () -> ctx.commandes.preparer(s.getId()), this::rafraichir);
    }

    private void expedier() {
        SousCommande s = choisie();
        if (s == null) return;
        Formulaire form = new Formulaire();
        JComboBox<String> transporteur = form.ajouter("transporteur", "Transporteur",
                new JComboBox<>(new String[]{"DHL", "UPS", "FedEx", "La Poste"}));
        transporteur.setEditable(true);
        JTextField numero = form.ajouter("numeroSuivi", "N° de suivi", new JTextField("TRK-" + System.currentTimeMillis(), 20));
        new DialogueFormulaire(SwingUtilities.getWindowAncestor(this), "Expédier la sous-commande n° " + s.getId(), "Expédier", form,
                () -> ctx.livraison.creerExpedition(s.getId(), String.valueOf(transporteur.getEditor().getItem()), numero.getText()),
                this::rafraichir).setVisible(true);
    }

    private void imprimerBon() {
        SousCommande s = choisie();
        if (s != null) Taches.executer(this, () -> ctx.documents.bonPreparation(s.getId()), d -> ApercuImpression.afficher(this, d));
    }

    private void imprimerEtiquette() {
        SousCommande s = choisie();
        if (s != null) Taches.executer(this, () -> ctx.documents.etiquetteExpedition(s.getId()), d -> ApercuImpression.afficher(this, d));
    }
}
