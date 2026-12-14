package sn.isep.marche.ui;

import sn.isep.marche.modele.Boutique;
import sn.isep.marche.modele.StatutBoutique;

import javax.swing.*;
import java.awt.*;
import java.util.Optional;

/** EF-02 : demande d'ouverture de boutique par un client ; suivi du statut de la demande. */
public class PanneauBoutique extends JPanel implements Rafraichissable {
    private final Contexte ctx;
    private final FenetrePrincipale fenetre;
    private final JPanel contenu = new JPanel(new BorderLayout());

    public PanneauBoutique(Contexte ctx, FenetrePrincipale fenetre) {
        super(new BorderLayout(8, 8));
        this.ctx = ctx;
        this.fenetre = fenetre;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(Theme.titre("Ouvrir une boutique"), BorderLayout.NORTH);
        add(contenu, BorderLayout.CENTER);
    }

    @Override
    public void rafraichir() {
        Taches.executer(this, () -> ctx.boutiques.maBoutique(), this::afficher);
    }

    private void afficher(Optional<Boutique> boutique) {
        contenu.removeAll();
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        if (boutique.isEmpty()) {
            p.add(new JLabel("Vendez vos articles sur la place de marché : envoyez une demande, l'administrateur la validera."));
            Formulaire form = new Formulaire();
            JTextField nom = form.ajouter("nom", "Nom de la boutique", new JTextField(26));
            JTextField description = form.ajouter("description", "Description", new JTextField(26));
            JTextField reversement = form.ajouter("reversement", "Coordonnées de reversement", new JTextField(26));
            JButton envoyer = Theme.bouton("Envoyer la demande", e -> {
                form.effacerErreurs();
                Taches.executer(this, () -> ctx.boutiques.demanderOuverture(nom.getText(), description.getText(), reversement.getText()),
                        id -> { Dialogues.info(this, "Demande envoyée. Elle sera examinée par l'administrateur."); rafraichir(); },
                        form::afficherErreur);
            });
            p.add(form);
            p.add(envoyer);
        } else {
            Boutique b = boutique.get();
            p.add(Theme.sousTitre("Boutique : " + b.getNom()));
            p.add(new JLabel("Statut : " + Libelles.boutique(b.getStatut())));
            if (b.getStatut() == StatutBoutique.VALIDEE) {
                p.add(Box.createVerticalStrut(8));
                p.add(new JLabel("Votre boutique est validée. Reconnectez-vous pour accéder à votre espace vendeur."));
                p.add(Theme.bouton("Me reconnecter", e -> fenetre.afficherConnexion()));
            } else if (b.getStatut() == StatutBoutique.EN_ATTENTE) {
                p.add(new JLabel("Votre demande est en attente de validation par l'administrateur."));
            } else {
                p.add(new JLabel("Votre boutique est suspendue : contactez l'administrateur."));
            }
        }
        contenu.add(p, BorderLayout.NORTH);
        contenu.revalidate();
        contenu.repaint();
    }
}
