package sn.isep.marche.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class FenetrePrincipale extends JFrame {
    private final Contexte ctx;
    private final CardLayout cartes = new CardLayout();
    private final JPanel racine = new JPanel(cartes);
    private Espace espaceCourant;

    public FenetrePrincipale(Contexte ctx) {
        super("Place de marché multi-vendeurs — ISEP Amadou Trawaré");
        this.ctx = ctx;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { ctx.arreter(); dispose(); System.exit(0); }
        });
        racine.add(new PanneauConnexion(ctx, this), "connexion");
        setContentPane(racine);
        setSize(1180, 740);
        setMinimumSize(new Dimension(980, 620));
        setLocationRelativeTo(null);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
        afficherConnexion();
    }

    public void afficherConnexion() {
        ctx.auth.deconnecter();
        cartes.show(racine, "connexion");
    }

    /** Ouvre l'espace correspondant au rôle de l'utilisateur connecté (ou le catalogue pour un visiteur). */
    public void afficherEspace() {
        if (espaceCourant != null) racine.remove(espaceCourant);
        espaceCourant = new Espace(ctx, this);
        racine.add(espaceCourant, "espace");
        cartes.show(racine, "espace");
        racine.revalidate();
    }
}
