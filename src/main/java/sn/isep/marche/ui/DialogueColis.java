package sn.isep.marche.ui;

import sn.isep.marche.modele.*;
import sn.isep.marche.util.Formats;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** EF-27 : historique de suivi de chaque colis ; EF-28 : avis sur un article livré. */
public class DialogueColis extends JDialog {
    private record SousLigne(long sousCommandeId, String boutique, StatutSousCommande statut, BigDecimal sousTotal,
                             String suivi, Expedition expedition) {}
    private record Donnees(List<SousLigne> sousCommandes, List<LigneDoc> lignes) {}

    private final Contexte ctx;
    private final long commandeId;
    private Donnees donnees = new Donnees(List.of(), List.of());
    private final ModeleTable<SousLigne> modele = new ModeleTable<SousLigne>(
            new String[]{"Sous-commande", "Vendeur", "Statut", "Sous-total", "Dernier suivi"},
            s -> s.sousCommandeId(), s -> s.boutique(), s -> Libelles.sousCommande(s.statut()), s -> s.sousTotal(), s -> s.suivi());
    private final JTable table = Tableaux.creer(modele);

    public DialogueColis(Window parent, Contexte ctx, long commandeId) {
        super(parent, "Commande n° " + commandeId + " — colis et avis", ModalityType.APPLICATION_MODAL);
        this.ctx = ctx;
        this.commandeId = commandeId;
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        actions.add(Theme.bouton("Historique du colis", e -> historique()));
        actions.add(Theme.bouton("Donner un avis", e -> avis()));
        actions.add(Theme.bouton("Fermer", e -> dispose()));
        setLayout(new BorderLayout(6, 6));
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);
        setSize(820, 340);
        setLocationRelativeTo(parent);
        charger();
    }

    private void charger() {
        Taches.executer(this, () -> {
            Commande cmd = ctx.commandes.detail(commandeId);
            List<LigneDoc> lignes = ctx.documents.lignesDeCommande(commandeId);
            List<SousLigne> liste = new ArrayList<>();
            for (SousCommande sc : cmd.getSousCommandes()) {
                Optional<Expedition> e = ctx.livraison.suivi(sc.getId());
                String texte = e.map(x -> x.getTransporteur() + " " + x.getNumeroSuivi() + " — "
                        + x.dernierStatut().map(Libelles::suivi).orElse("")).orElse("pas encore expédié");
                String boutique = lignes.stream().filter(l -> l.sousCommandeId() == sc.getId()).map(LigneDoc::boutique)
                        .findFirst().orElse("—");
                liste.add(new SousLigne(sc.getId(), boutique, sc.getStatut(), sc.getSousTotal(), texte, e.orElse(null)));
            }
            return new Donnees(liste, lignes);
        }, d -> { donnees = d; modele.setLignes(d.sousCommandes()); });
    }

    private SousLigne choisie() {
        SousLigne s = Tableaux.selectionnee(table, modele);
        if (s == null) Dialogues.info(this, "Sélectionnez d'abord une sous-commande.");
        return s;
    }

    private void historique() {
        SousLigne s = choisie();
        if (s == null) return;
        if (s.expedition() == null) { Dialogues.info(this, "Ce colis n'a pas encore été expédié."); return; }
        StringBuilder sb = new StringBuilder("Transporteur : " + s.expedition().getTransporteur()
                + "\nN° de suivi : " + s.expedition().getNumeroSuivi() + "\n\n");
        for (EvenementSuivi e : s.expedition().getEvenements())
            sb.append(Formats.dateHeure(e.getDate())).append("   ").append(Libelles.suivi(e.getStatut())).append('\n');
        JTextArea zone = new JTextArea(sb.toString(), 10, 40);
        zone.setEditable(false);
        JOptionPane.showMessageDialog(this, new JScrollPane(zone), "Suivi du colis", JOptionPane.PLAIN_MESSAGE);
    }

    private void avis() {
        SousLigne s = choisie();
        if (s == null) return;
        if (s.statut() != StatutSousCommande.LIVREE) {
            Dialogues.info(this, "Vous pourrez donner votre avis une fois l'article livré.");
            return;
        }
        List<LigneDoc> articles = donnees.lignes().stream().filter(l -> l.sousCommandeId() == s.sousCommandeId()).toList();
        Formulaire form = new Formulaire();
        JComboBox<String> article = form.ajouter("article", "Article", new JComboBox<>(articles.stream().map(LigneDoc::produit).toArray(String[]::new)));
        JSpinner note = form.ajouter("note", "Note (1 à 5)", new JSpinner(new SpinnerNumberModel(5, 0, 6, 1)));
        JTextField commentaire = form.ajouter("commentaire", "Commentaire", new JTextField(26));
        new DialogueFormulaire(this, "Donner un avis", "Publier mon avis", form,
                () -> ctx.avis.laisserAvis(articles.get(article.getSelectedIndex()).ligneId(), (Integer) note.getValue(), commentaire.getText()),
                () -> Dialogues.info(this, "Merci pour votre avis !")).setVisible(true);
    }
}
