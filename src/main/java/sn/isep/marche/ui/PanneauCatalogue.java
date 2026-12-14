package sn.isep.marche.ui;

import sn.isep.marche.modele.*;
import sn.isep.marche.util.Formats;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** EF-30 : recherche à facettes — filtres sur le côté (cases à cocher, bornes de prix) avec le nombre de résultats par valeur. */
public class PanneauCatalogue extends JPanel implements Rafraichissable {
    private static final int TAILLE_PAGE = 20;

    private final Contexte ctx;
    private final JTextField champTexte = new JTextField(26);
    private final JComboBox<String> comboTri = new JComboBox<>(new String[]{"Pertinence", "Prix croissant", "Prix décroissant", "Nouveautés"});
    private final JTextField prixMin = new JTextField(6);
    private final JTextField prixMax = new JTextField(6);
    private final JLabel erreurPrix = new JLabel(" ");
    private final JCheckBox dispo = new JCheckBox("Disponibles seulement");
    private final JComboBox<String> comboNote = new JComboBox<>(new String[]{"Toutes les notes", "3 étoiles et plus", "4 étoiles et plus"});
    private final JPanel panneauFacettes = new JPanel();
    private final Set<String> selection = new LinkedHashSet<>();
    private final ModeleTable<ResultatOffre> modele = new ModeleTable<ResultatOffre>(
            new String[]{"Produit", "Marque", "Vendeur", "État", "Prix", "Stock", "Note"},
            o -> o.nom(), o -> o.marque() == null ? "" : o.marque(), o -> o.boutique(),
            o -> o.etat() == EtatOffre.NEUF ? "Neuf" : "Occasion", o -> o.prix(), o -> o.stockDisponible(),
            o -> o.noteMoyenne() == null ? "—" : String.format("%.1f ★", o.noteMoyenne()));
    private final JTable table = Tableaux.creer(modele);
    private final JLabel infoPage = new JLabel(" ");
    private int page;
    private int totalPages = 1;
    private boolean charge;

    public PanneauCatalogue(Contexte ctx, Espace espace) {
        super(new BorderLayout(8, 8));
        this.ctx = ctx;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel haut = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        haut.add(Theme.titre("Catalogue"));
        haut.add(champTexte);
        haut.add(Theme.bouton("Rechercher", e -> nouvelleRecherche()));
        haut.add(new JLabel("Trier par"));
        haut.add(comboTri);
        champTexte.addActionListener(e -> nouvelleRecherche());
        comboTri.addActionListener(e -> { if (charge) nouvelleRecherche(); });
        add(haut, BorderLayout.NORTH);

        JPanel fixe = new JPanel();
        fixe.setLayout(new BoxLayout(fixe, BoxLayout.Y_AXIS));
        fixe.add(Theme.sousTitre("Prix (FCFA)"));
        JPanel prix = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        prix.add(prixMin);
        prix.add(new JLabel("à"));
        prix.add(prixMax);
        fixe.add(prix);
        erreurPrix.setForeground(Theme.ERREUR);
        erreurPrix.setFont(erreurPrix.getFont().deriveFont(11f));
        fixe.add(erreurPrix);
        fixe.add(dispo);
        fixe.add(Box.createVerticalStrut(4));
        fixe.add(comboNote);
        fixe.add(Box.createVerticalStrut(6));
        fixe.add(Theme.bouton("Appliquer les filtres", e -> nouvelleRecherche()));
        dispo.addActionListener(e -> nouvelleRecherche());
        comboNote.addActionListener(e -> { if (charge) nouvelleRecherche(); });
        panneauFacettes.setLayout(new BoxLayout(panneauFacettes, BoxLayout.Y_AXIS));

        JPanel lateral = new JPanel(new BorderLayout());
        lateral.add(fixe, BorderLayout.NORTH);
        lateral.add(panneauFacettes, BorderLayout.CENTER);
        JScrollPane defilementLateral = new JScrollPane(lateral);
        defilementLateral.setPreferredSize(new Dimension(250, 0));
        defilementLateral.setBorder(BorderFactory.createTitledBorder("Filtres"));
        add(defilementLateral, BorderLayout.WEST);

        add(new JScrollPane(table), BorderLayout.CENTER);
        int[] largeurs = {240, 130, 150, 80, 120, 60, 70};
        for (int i = 0; i < largeurs.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(largeurs[i]);

        JPanel bas = new JPanel(new BorderLayout());
        JPanel pagination = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        pagination.add(Theme.bouton("◀ Précédent", e -> { if (page > 0) { page--; lancer(); } }));
        pagination.add(infoPage);
        pagination.add(Theme.bouton("Suivant ▶", e -> { if (page + 1 < totalPages) { page++; lancer(); } }));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(Theme.bouton("Voir la fiche", e -> voirFiche()));
        actions.add(Theme.bouton("Ajouter au panier", e -> ajouterAuPanier(espace)));
        bas.add(pagination, BorderLayout.WEST);
        bas.add(actions, BorderLayout.EAST);
        add(bas, BorderLayout.SOUTH);
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (e.getClickCount() == 2) voirFiche(); }
        });
    }

    @Override
    public void rafraichir() {
        if (!charge) { charge = true; lancer(); }
    }

    private void nouvelleRecherche() { page = 0; lancer(); }

    private void lancer() {
        CritereRecherche k = critere();
        if (k == null) return;
        Taches.executer(this, () -> ctx.recherche.rechercher(k), r -> {
            modele.setLignes(r.resultats());
            totalPages = Math.max(1, (int) Math.ceil(r.total() / (double) TAILLE_PAGE));
            infoPage.setText("Page " + (page + 1) + " / " + totalPages + " — " + r.total() + " résultat(s)");
            if (r.prixMin() != null) prixMin.setToolTipText("Prix minimum du catalogue : " + Formats.montant(r.prixMin()));
            if (r.prixMax() != null) prixMax.setToolTipText("Prix maximum du catalogue : " + Formats.montant(r.prixMax()));
            afficherFacettes(r.facettes());
        });
    }

    /** Lit les contrôles ; une saisie invalide affiche son message à côté du champ concerné. */
    private CritereRecherche critere() {
        erreurPrix.setText(" ");
        CritereRecherche k = new CritereRecherche().texte(champTexte.getText()).page(page).taille(TAILLE_PAGE);
        try {
            k.prix(nombre(prixMin), nombre(prixMax));
        } catch (ValidationException e) {
            erreurPrix.setText(e.getMessage());
            return null;
        }
        k.disponibleSeulement(dispo.isSelected());
        k.noteMin(comboNote.getSelectedIndex() == 0 ? null : comboNote.getSelectedIndex() + 2);
        k.tri(switch (comboTri.getSelectedIndex()) {
            case 1 -> Tri.PRIX_CROISSANT;
            case 2 -> Tri.PRIX_DECROISSANT;
            case 3 -> Tri.NOUVEAUTE;
            default -> Tri.PERTINENCE;
        });
        for (String s : selection) {
            int i = s.indexOf('=');
            String cle = s.substring(0, i), valeur = s.substring(i + 1);
            if (cle.equals("categorie")) k.categorie(Long.valueOf(valeur));
            else if (cle.equals("marque")) k.marque(valeur);
            else if (cle.equals("boutique")) k.boutique(Long.parseLong(valeur));
            else if (cle.equals("etat")) k.etat(EtatOffre.valueOf(valeur));
            else if (cle.startsWith("attr:")) k.attribut(cle.substring(5), valeur);
        }
        return k;
    }

    private static BigDecimal nombre(JTextField champ) {
        String t = champ.getText().trim().replace(" ", "").replace(',', '.');
        if (t.isEmpty()) return null;
        try {
            return new BigDecimal(t);
        } catch (NumberFormatException e) {
            throw new ValidationException("prix", "Prix invalide : « " + champ.getText().trim() + " »");
        }
    }

    private void afficherFacettes(List<Facette> facettes) {
        panneauFacettes.removeAll();
        for (Facette f : facettes) {
            if (f.valeurs().isEmpty()) continue;
            JLabel titre = Theme.sousTitre(f.libelle());
            titre.setBorder(BorderFactory.createEmptyBorder(8, 0, 2, 0));
            panneauFacettes.add(titre);
            for (ValeurFacette v : f.valeurs()) {
                String cle = f.cle() + "=" + v.valeur();
                String libelle = f.cle().equals("etat") ? (v.valeur().equals("NEUF") ? "Neuf" : "Occasion") : v.libelle();
                JCheckBox cb = new JCheckBox(libelle + " (" + v.nombre() + ")", selection.contains(cle));
                cb.addActionListener(e -> {
                    if (cb.isSelected()) {
                        if (f.cle().equals("categorie")) selection.removeIf(s -> s.startsWith("categorie="));   // une seule catégorie
                        selection.add(cle);
                    } else {
                        selection.remove(cle);
                    }
                    nouvelleRecherche();
                });
                panneauFacettes.add(cb);
            }
        }
        panneauFacettes.revalidate();
        panneauFacettes.repaint();
    }

    private ResultatOffre offreChoisie() {
        ResultatOffre o = Tableaux.selectionnee(table, modele);
        if (o == null) Dialogues.info(this, "Sélectionnez d'abord une offre dans la liste.");
        return o;
    }

    private void voirFiche() {
        ResultatOffre o = offreChoisie();
        if (o == null) return;
        Taches.executer(this, () -> ctx.recherche.ficheOffre(o.offreId()), f -> {
            StringBuilder sb = new StringBuilder();
            sb.append(f.nom()).append("\n\n");
            sb.append("Marque : ").append(f.marque() == null ? "—" : f.marque()).append('\n');
            sb.append("Vendeur : ").append(f.boutique()).append('\n');
            sb.append("État : ").append(f.etat() == EtatOffre.NEUF ? "Neuf" : "Occasion").append('\n');
            sb.append("Prix : ").append(Formats.montant(f.prix())).append('\n');
            sb.append("Disponibilité : ").append(f.stockDisponible() > 0 ? f.stockDisponible() + " en stock" : "épuisé").append('\n');
            sb.append("Note : ").append(f.noteMoyenne() == null ? "pas encore d'avis" : String.format("%.1f / 5 (%d avis)", f.noteMoyenne(), f.nbAvis())).append("\n\n");
            if (f.description() != null) sb.append(f.description()).append("\n\n");
            f.attributs().forEach((k, v) -> sb.append(k).append(" : ").append(v).append('\n'));
            JTextArea zone = new JTextArea(sb.toString(), 14, 40);
            zone.setEditable(false);
            zone.setLineWrap(true);
            zone.setWrapStyleWord(true);
            JOptionPane.showMessageDialog(this, new JScrollPane(zone), "Fiche produit", JOptionPane.PLAIN_MESSAGE);
        });
    }

    private void ajouterAuPanier(Espace espace) {
        ResultatOffre o = offreChoisie();
        if (o == null) return;
        if (!ctx.session.estConnecte()) {
            Dialogues.info(this, "Connectez-vous avec un compte client pour ajouter cet article à votre panier.");
            return;
        }
        if (ctx.session.utilisateur().getRole() != Role.CLIENT) {
            Dialogues.info(this, "Seuls les comptes clients peuvent passer commande.");
            return;
        }
        JSpinner quantite = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
        int choix = JOptionPane.showConfirmDialog(this, new Object[]{"Quantité :", quantite}, "Ajouter au panier",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choix != JOptionPane.OK_OPTION) return;
        int q = (Integer) quantite.getValue();
        Taches.executer(this, () -> { ctx.panier.ajouter(o.offreId(), q); return Boolean.TRUE; },
                r -> { if (Dialogues.confirmer(this, "Article ajouté au panier. Voir le panier maintenant ?")) espace.aller("panier"); });
    }
}
