package sn.isep.marche.ui;

import sn.isep.marche.modele.Role;
import sn.isep.marche.modele.Utilisateur;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * EF-29 : espace dédié à chaque rôle. Navigation cohérente : la même barre latérale reste visible sur tous les
 * écrans ; chaque action fréquente est à un clic du menu.
 */
public class Espace extends JPanel {
    private record Entree(String cle, String libelle, Supplier<JPanel> fabrique) {}

    private final Contexte ctx;
    private final FenetrePrincipale fenetre;
    private final CardLayout cartes = new CardLayout();
    private final JPanel contenu = new JPanel(cartes);
    private final Map<String, JPanel> panneaux = new HashMap<>();
    private final Map<String, JButton> boutonsMenu = new HashMap<>();
    private final List<Entree> entrees = new ArrayList<>();

    public Espace(Contexte ctx, FenetrePrincipale fenetre) {
        super(new BorderLayout());
        this.ctx = ctx;
        this.fenetre = fenetre;
        Utilisateur u = ctx.session.utilisateur();
        Role role = u == null ? null : u.getRole();
        construireMenu(role);

        add(entete(u), BorderLayout.NORTH);
        add(menuLateral(), BorderLayout.WEST);
        add(contenu, BorderLayout.CENTER);
        aller(entrees.get(0).cle());
    }

    private void construireMenu(Role role) {
        if (role == null) {
            entrees.add(new Entree("catalogue", "Catalogue", () -> new PanneauCatalogue(ctx, this)));
        } else if (role == Role.CLIENT) {
            entrees.add(new Entree("catalogue", "Catalogue", () -> new PanneauCatalogue(ctx, this)));
            entrees.add(new Entree("panier", "Mon panier", () -> new PanneauPanier(ctx, this)));
            entrees.add(new Entree("commandes", "Mes commandes", () -> new PanneauCommandes(ctx, this)));
            entrees.add(new Entree("boutique", "Ouvrir une boutique", () -> new PanneauBoutique(ctx, fenetre)));
        } else if (role == Role.VENDEUR) {
            entrees.add(new Entree("bord", "Tableau de bord", () -> new PanneauTableauBordVendeur(ctx)));
            entrees.add(new Entree("offres", "Mes offres", () -> new PanneauOffres(ctx)));
            entrees.add(new Entree("sous", "Sous-commandes", () -> new PanneauSousCommandes(ctx)));
            entrees.add(new Entree("releve", "Relevé", () -> new PanneauReleve(ctx)));
            entrees.add(new Entree("catalogue", "Catalogue", () -> new PanneauCatalogue(ctx, this)));
        } else {
            entrees.add(new Entree("boutiques", "Boutiques", () -> new PanneauAdminBoutiques(ctx)));
            entrees.add(new Entree("categories", "Catégories et commissions", () -> new PanneauCategories(ctx)));
            entrees.add(new Entree("catalogue", "Catalogue", () -> new PanneauCatalogue(ctx, this)));
        }
    }

    private JComponent entete(Utilisateur u) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Theme.VERT);
        p.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        JLabel titre = new JLabel("PLACE DE MARCHÉ");
        titre.setForeground(Color.WHITE);
        titre.setFont(Theme.POLICE.deriveFont(Font.BOLD, 16f));
        String qui = u == null ? "Visiteur" : u.getNom() + " — " + libelleRole(u.getRole());
        JLabel utilisateur = new JLabel(qui + "   ");
        utilisateur.setForeground(Color.WHITE);
        JButton sortie = Theme.bouton(u == null ? "Se connecter" : "Déconnexion", e -> fenetre.afficherConnexion());
        JPanel droite = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        droite.setOpaque(false);
        droite.add(utilisateur);
        droite.add(sortie);
        p.add(titre, BorderLayout.WEST);
        p.add(droite, BorderLayout.EAST);
        return p;
    }

    private JComponent menuLateral() {
        JPanel menu = new JPanel(new GridLayout(0, 1, 0, 4));
        menu.setBorder(BorderFactory.createEmptyBorder(12, 10, 12, 10));
        menu.setBackground(new Color(0xE3EFEC));
        for (Entree e : entrees) {
            JButton b = Theme.bouton(e.libelle(), x -> aller(e.cle()));
            b.setHorizontalAlignment(SwingConstants.LEFT);
            boutonsMenu.put(e.cle(), b);
            menu.add(b);
        }
        JPanel conteneur = new JPanel(new BorderLayout());
        conteneur.setPreferredSize(new Dimension(210, 0));
        conteneur.setBackground(new Color(0xE3EFEC));
        conteneur.add(menu, BorderLayout.NORTH);
        return conteneur;
    }

    /** Affiche un écran (créé à la première demande) et le recharge. */
    public void aller(String cle) {
        JPanel p = panneaux.get(cle);
        if (p == null) {
            Entree e = entrees.stream().filter(x -> x.cle().equals(cle)).findFirst().orElseThrow();
            p = e.fabrique().get();
            panneaux.put(cle, p);
            contenu.add(p, cle);
        }
        boutonsMenu.forEach((k, b) -> b.setFont(Theme.POLICE.deriveFont(k.equals(cle) ? Font.BOLD : Font.PLAIN)));
        cartes.show(contenu, cle);
        if (p instanceof Rafraichissable r) r.rafraichir();
    }

    private static String libelleRole(Role r) {
        return switch (r) { case CLIENT -> "Client"; case VENDEUR -> "Vendeur"; case ADMIN -> "Administrateur"; };
    }
}
