package sn.isep.marche.ui;

import sn.isep.marche.modele.*;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** EF-06, EF-07, EF-08, EF-13 : le vendeur publie ses offres, les active ou désactive et ajuste ses stocks. */
public class PanneauOffres extends JPanel implements Rafraichissable {
    private record ProduitItem(Produit p) {
        @Override public String toString() { return p.getNom() + (p.getMarque() == null ? "" : " — " + p.getMarque()); }
    }
    private record CategorieItem(Categorie c, int niveau) {
        @Override public String toString() { return "    ".repeat(niveau) + c.getNom(); }
    }

    private final Contexte ctx;
    private final ModeleTable<LigneOffre> modele = new ModeleTable<LigneOffre>(
            new String[]{"Offre n°", "Produit", "État", "Prix", "Stock physique", "Réservé", "Disponible", "Seuil", "Active"},
            o -> o.offreId(), o -> o.produit(), o -> Libelles.etat(o.etat()), o -> o.prix(), o -> o.stockPhysique(),
            o -> o.stockReserve(), o -> o.stockDisponible(), o -> o.seuilAlerte(), o -> o.active());
    private final JTable table = Tableaux.creer(modele);

    public PanneauOffres(Contexte ctx) {
        super(new BorderLayout(8, 8));
        this.ctx = ctx;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(Theme.titre("Mes offres"), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.add(Theme.bouton("Publier une offre…", e -> publier()));
        actions.add(Theme.bouton("Activer / désactiver", e -> basculer()));
        actions.add(Theme.bouton("Ajuster le stock…", e -> ajuster()));
        actions.add(Theme.bouton("Actualiser", e -> rafraichir()));
        add(actions, BorderLayout.SOUTH);
    }

    @Override
    public void rafraichir() {
        Taches.executer(this, () -> ctx.offres.mesOffres(0, 50), modele::setLignes);
    }

    private LigneOffre choisie() {
        LigneOffre o = Tableaux.selectionnee(table, modele);
        if (o == null) Dialogues.info(this, "Sélectionnez d'abord une offre.");
        return o;
    }

    private void basculer() {
        LigneOffre o = choisie();
        if (o == null) return;
        boolean active = !o.active();
        if (!active && !Dialogues.confirmer(this, "Désactiver cette offre ? Elle ne sera plus visible dans le catalogue.")) return;
        Taches.lancer(this, () -> ctx.offres.changerActivation(o.offreId(), active), this::rafraichir);
    }

    private void ajuster() {
        LigneOffre o = choisie();
        if (o == null) return;
        JSpinner delta = new JSpinner(new SpinnerNumberModel(0, -100000, 100000, 1));
        if (JOptionPane.showConfirmDialog(this, new Object[]{"Variation du stock (positive = entrée, négative = correction) :", delta},
                "Ajuster le stock", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        int d = (Integer) delta.getValue();
        Taches.lancer(this, () -> ctx.offres.ajusterStock(o.offreId(), d), this::rafraichir);
    }

    // ------------------------------------------------------------------ publication
    private void publier() {
        Formulaire form = new Formulaire();
        JComboBox<ProduitItem> produits = form.ajouter("produit", "Produit", new JComboBox<>());
        JTextField recherche = new JTextField(14);
        JPanel chercher = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        chercher.add(recherche);
        chercher.add(Theme.bouton("Chercher", e -> chargerProduits(recherche.getText(), produits)));
        chercher.add(Theme.bouton("Nouveau produit…", e -> nouveauProduit(produits)));
        form.ajouter("recherche", "Rechercher un produit", chercher);
        JTextField prix = form.ajouter("prix", "Prix (FCFA)", new JTextField(12));
        JComboBox<String> etat = form.ajouter("etat", "État", new JComboBox<>(new String[]{"Neuf", "Occasion"}));
        JSpinner stock = form.ajouter("stock", "Stock initial", new JSpinner(new SpinnerNumberModel(1, 0, 100000, 1)));
        JSpinner seuil = form.ajouter("seuil", "Seuil d'alerte", new JSpinner(new SpinnerNumberModel(5, 0, 100000, 1)));
        chargerProduits("", produits);
        new DialogueFormulaire(SwingUtilities.getWindowAncestor(this), "Publier une offre", "Publier", form, () -> {
            ProduitItem p = (ProduitItem) produits.getSelectedItem();
            if (p == null) throw new ValidationException("produit", "Choisissez ou créez un produit");
            BigDecimal montant;
            try {
                montant = new BigDecimal(prix.getText().trim().replace(" ", "").replace(',', '.'));
            } catch (NumberFormatException e) {
                throw new ValidationException("prix", "Prix invalide");
            }
            return ctx.offres.publier(p.p().getId(), montant, etat.getSelectedIndex() == 0 ? EtatOffre.NEUF : EtatOffre.OCCASION,
                    (Integer) stock.getValue(), (Integer) seuil.getValue());
        }, this::rafraichir).setVisible(true);
    }

    private void chargerProduits(String texte, JComboBox<ProduitItem> combo) {
        Taches.executer(this, () -> ctx.catalogue.rechercherProduits(texte, 30), liste -> {
            combo.removeAllItems();
            for (Produit p : liste) combo.addItem(new ProduitItem(p));
        });
    }

    private void nouveauProduit(JComboBox<ProduitItem> combo) {
        Taches.executer(this, () -> ctx.catalogue.arbre(), arbre -> {
            List<CategorieItem> items = new ArrayList<>();
            aplatir(arbre, 0, items);
            Formulaire form = new Formulaire();
            JTextField nom = form.ajouter("nom", "Nom du produit", new JTextField(24));
            JTextField marque = form.ajouter("marque", "Marque", new JTextField(24));
            JTextField description = form.ajouter("description", "Description", new JTextField(24));
            JComboBox<CategorieItem> categorie = form.ajouter("categorie", "Catégorie", new JComboBox<>(items.toArray(new CategorieItem[0])));
            JTextField attributs = form.ajouter("attributs", "Attributs (ex. couleur=rouge; taille=42)", new JTextField(24));
            new DialogueFormulaire(SwingUtilities.getWindowAncestor(this), "Nouveau produit", "Créer", form, () -> {
                CategorieItem c = (CategorieItem) categorie.getSelectedItem();
                if (c == null) throw new ValidationException("categorie", "Aucune catégorie n'existe encore : contactez l'administrateur");
                long id = ctx.catalogue.creerProduit(nom.getText(), description.getText(), marque.getText(), c.c().getId(), lire(attributs.getText()));
                return ctx.catalogue.consulterProduit(id).orElseThrow();
            }, () -> chargerProduits(nom.getText(), combo)).setVisible(true);
        });
    }

    private static void aplatir(List<Categorie> noeuds, int niveau, List<CategorieItem> sortie) {
        for (Categorie c : noeuds) {
            sortie.add(new CategorieItem(c, niveau));
            aplatir(c.getEnfants(), niveau + 1, sortie);
        }
    }

    /** « couleur=rouge; taille=42 » → {couleur: rouge, taille: 42}. */
    private static Map<String, String> lire(String texte) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String part : texte.split(";")) {
            int i = part.indexOf('=');
            if (i > 0 && i < part.length() - 1) m.put(part.substring(0, i).trim(), part.substring(i + 1).trim());
        }
        return m;
    }
}
