package sn.isep.marche.ui;

import sn.isep.marche.modele.Categorie;

import javax.swing.*;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;

/** EF-05 : arbre de catégories ; taux de commission par catégorie (RG-08). */
public class PanneauCategories extends JPanel implements Rafraichissable {
    private record Noeud(Categorie c) {
        @Override public String toString() { return c.getNom() + (c.getTauxCommission() == null ? "" : "   — commission " + Libelles.taux(c.getTauxCommission())); }
    }

    private final Contexte ctx;
    private final DefaultMutableTreeNode racine = new DefaultMutableTreeNode("Catégories");
    private final DefaultTreeModel modele = new DefaultTreeModel(racine);
    private final JTree arbre = new JTree(modele);

    public PanneauCategories(Contexte ctx) {
        super(new BorderLayout(8, 8));
        this.ctx = ctx;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(Theme.titre("Catégories et commissions"), BorderLayout.NORTH);
        add(new JScrollPane(arbre), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.add(Theme.bouton("Ajouter une catégorie…", e -> ajouter()));
        actions.add(Theme.bouton("Taux de commission…", e -> taux()));
        actions.add(Theme.bouton("Actualiser", e -> rafraichir()));
        add(actions, BorderLayout.SOUTH);
    }

    @Override
    public void rafraichir() {
        Taches.executer(this, () -> ctx.catalogue.arbre(), racines -> {
            racine.removeAllChildren();
            ajouterNoeuds(racine, racines);
            modele.reload();
            for (int i = 0; i < arbre.getRowCount(); i++) arbre.expandRow(i);
        });
    }

    private void ajouterNoeuds(DefaultMutableTreeNode parent, List<Categorie> categories) {
        for (Categorie c : categories) {
            DefaultMutableTreeNode n = new DefaultMutableTreeNode(new Noeud(c));
            parent.add(n);
            ajouterNoeuds(n, c.getEnfants());
        }
    }

    private Categorie selection() {
        Object n = arbre.getLastSelectedPathComponent();
        if (n instanceof DefaultMutableTreeNode d && d.getUserObject() instanceof Noeud noeud) return noeud.c();
        return null;
    }

    private void ajouter() {
        Categorie parent = selection();
        Formulaire form = new Formulaire();
        JTextField nom = form.ajouter("nom", "Nom", new JTextField(22));
        JTextField taux = form.ajouter("taux", "Taux en % (facultatif)", new JTextField(8));
        String titre = parent == null ? "Nouvelle catégorie racine" : "Nouvelle sous-catégorie de « " + parent.getNom() + " »";
        new DialogueFormulaire(SwingUtilities.getWindowAncestor(this), titre, "Créer", form,
                () -> ctx.catalogue.creerCategorie(nom.getText(), parent == null ? null : parent.getId(),
                        Libelles.enFraction(taux.getText(), "taux")), this::rafraichir).setVisible(true);
    }

    private void taux() {
        Categorie c = selection();
        if (c == null) { Dialogues.info(this, "Sélectionnez d'abord une catégorie."); return; }
        Formulaire form = new Formulaire();
        JTextField champ = form.ajouter("taux", "Taux en % (vide = taux par défaut)", new JTextField(
                c.getTauxCommission() == null ? "" : Libelles.taux(c.getTauxCommission()).replace(" %", ""), 8));
        new DialogueFormulaire(SwingUtilities.getWindowAncestor(this), "Commission de « " + c.getNom() + " »", "Enregistrer", form, () -> {
            BigDecimal t = Libelles.enFraction(champ.getText(), "taux");
            ctx.catalogue.parametrerCommission(c.getId(), t);
            return t;
        }, this::rafraichir).setVisible(true);
    }
}
