package sn.isep.marche.ui;

import sn.isep.marche.modele.*;
import sn.isep.marche.service.ResultatPaiement;

import javax.swing.*;
import java.awt.*;

/** EF-18 : historique des commandes du client ; paiement, annulation (EF-19), suivi des colis et avis (EF-27, EF-28), facture (EF-32). */
public class PanneauCommandes extends JPanel implements Rafraichissable {
    private static final int TAILLE = 25;

    private final Contexte ctx;
    private final ModeleTable<Commande> modele = new ModeleTable<Commande>(
            new String[]{"N°", "Date", "Statut", "Total"},
            c -> c.getId(), c -> c.getDateCreation(), c -> Libelles.commande(c.getStatut()), c -> c.getTotal());
    private final JTable table = Tableaux.creer(modele);
    private final JLabel infoPage = new JLabel(" ");
    private int page;

    public PanneauCommandes(Contexte ctx, Espace espace) {
        super(new BorderLayout(8, 8));
        this.ctx = ctx;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(Theme.titre("Mes commandes"), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel pagination = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        pagination.add(Theme.bouton("◀ Précédent", e -> { if (page > 0) { page--; rafraichir(); } }));
        pagination.add(infoPage);
        pagination.add(Theme.bouton("Suivant ▶", e -> { if (modele.getRowCount() == TAILLE) { page++; rafraichir(); } }));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(Theme.bouton("Facture", e -> facture()));
        actions.add(Theme.bouton("Payer", e -> payer()));
        actions.add(Theme.bouton("Colis et avis", e -> colis()));
        actions.add(Theme.bouton("Annuler la commande", e -> annuler()));
        JPanel bas = new JPanel(new BorderLayout());
        bas.add(pagination, BorderLayout.WEST);
        bas.add(actions, BorderLayout.EAST);
        add(bas, BorderLayout.SOUTH);
    }

    @Override
    public void rafraichir() {
        Taches.executer(this, () -> ctx.commandes.mesCommandes(page, TAILLE), liste -> {
            modele.setLignes(liste);
            infoPage.setText("Page " + (page + 1));
        });
    }

    private Commande choisie() {
        Commande c = Tableaux.selectionnee(table, modele);
        if (c == null) Dialogues.info(this, "Sélectionnez d'abord une commande.");
        return c;
    }

    private void facture() {
        Commande c = choisie();
        if (c != null) Taches.executer(this, () -> ctx.documents.facture(c.getId()), doc -> ApercuImpression.afficher(this, doc));
    }

    private void payer() {
        Commande c = choisie();
        if (c == null) return;
        if (c.getStatut() != StatutCommande.EN_ATTENTE) {
            Dialogues.info(this, "Cette commande n'est pas en attente de paiement (statut : " + Libelles.commande(c.getStatut()) + ").");
            return;
        }
        ctx.passerelle.refuserLesPaiements(false);
        Taches.executer(this, () -> ctx.paiements.payer(c.getId()), r -> {
            Dialogues.info(this, r == ResultatPaiement.REUSSI ? "Paiement accepté (mode test)."
                    : r == ResultatPaiement.REMBOURSE ? "La commande avait expiré : le paiement a été remboursé."
                    : "Paiement refusé.");
            rafraichir();
        });
    }

    private void annuler() {
        Commande c = choisie();
        if (c == null) return;
        if (!Dialogues.confirmer(this, "Annuler la commande n° " + c.getId() + " ?\nSi elle est payée, elle sera intégralement remboursée.\nCette action est irréversible.")) return;
        Taches.lancer(this, () -> ctx.commandes.annuler(c.getId()), () -> {
            Dialogues.info(this, "Commande annulée.");
            rafraichir();
        });
    }

    private void colis() {
        Commande c = choisie();
        if (c != null) new DialogueColis(SwingUtilities.getWindowAncestor(this), ctx, c.getId()).setVisible(true);
    }
}
