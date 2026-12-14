package sn.isep.marche.ui;

import javax.swing.*;
import java.awt.*;

/** EF-29 : écran de connexion ; le visiteur peut parcourir le catalogue sans compte. */
public class PanneauConnexion extends JPanel {
    public PanneauConnexion(Contexte ctx, FenetrePrincipale fenetre) {
        super(new GridBagLayout());
        setBackground(Theme.FOND);

        JPanel carte = new JPanel(new BorderLayout(0, 10));
        carte.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xCFD8D5)), BorderFactory.createEmptyBorder(24, 30, 24, 30)));
        JLabel titre = Theme.titre("Place de marché");
        JLabel sous = new JLabel("Le client achète, le vendeur expédie, la plateforme encaisse.");

        Formulaire form = new Formulaire();
        JTextField email = form.ajouter("email", "E-mail", new JTextField(24));
        JPasswordField mdp = form.ajouter("motDePasse", "Mot de passe", new JPasswordField(24));

        JButton connexion = new JButton("Se connecter");
        connexion.addActionListener(e -> {
            form.effacerErreurs();
            connexion.setEnabled(false);
            Taches.executer(this, () -> ctx.auth.connecter(email.getText(), new String(mdp.getPassword())),
                    u -> { mdp.setText(""); connexion.setEnabled(true); fenetre.afficherEspace(); },
                    t -> {
                        connexion.setEnabled(true);
                        if (t instanceof sn.isep.marche.modele.MetierException) form.erreur("motDePasse", t.getMessage());
                        else Dialogues.erreur(this, t);
                    });
        });
        JButton inscription = Theme.bouton("Créer un compte…", e -> ouvrirInscription(ctx, email));
        JButton visiteur = Theme.bouton("Parcourir le catalogue sans compte", e -> { ctx.auth.deconnecter(); fenetre.afficherEspace(); });

        JPanel boutons = new JPanel(new GridLayout(3, 1, 0, 6));
        boutons.add(connexion);
        boutons.add(inscription);
        boutons.add(visiteur);

        JPanel haut = new JPanel(new GridLayout(2, 1));
        haut.setOpaque(false);
        haut.add(titre);
        haut.add(sous);
        carte.add(haut, BorderLayout.NORTH);
        carte.add(form, BorderLayout.CENTER);
        carte.add(boutons, BorderLayout.SOUTH);
        add(carte);
        SwingUtilities.invokeLater(() -> { if (getRootPane() != null) getRootPane().setDefaultButton(connexion); });
    }

    private void ouvrirInscription(Contexte ctx, JTextField champEmail) {
        Formulaire form = new Formulaire();
        JTextField nom = form.ajouter("nom", "Nom complet", new JTextField(22));
        JTextField email = form.ajouter("email", "E-mail", new JTextField(22));
        JPasswordField mdp = form.ajouter("motDePasse", "Mot de passe (8 caractères min.)", new JPasswordField(22));
        JTextField tel = form.ajouter("telephone", "Téléphone", new JTextField(22));
        new DialogueFormulaire(SwingUtilities.getWindowAncestor(this), "Créer un compte client", "Créer mon compte", form,
                () -> ctx.auth.inscrire(nom.getText(), email.getText(), new String(mdp.getPassword()), tel.getText()),
                () -> {
                    champEmail.setText(email.getText().trim());
                    Dialogues.info(this, "Votre compte a été créé. Vous pouvez maintenant vous connecter.");
                }).setVisible(true);
    }
}
