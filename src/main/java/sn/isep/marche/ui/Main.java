package sn.isep.marche.ui;

import javax.swing.*;

/** Point d'entrée : mvn exec:java (Swing). */
public class Main {
    public static void main(String[] args) {
        Theme.installer();
        SwingUtilities.invokeLater(() -> {
            Contexte ctx;
            try {
                ctx = new Contexte();
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null,
                        "Impossible de se connecter à la base MySQL.\nVérifiez que MySQL est démarré, que schema.sql a été exécuté\n"
                                + "et que config.properties est correct.\n\n" + e.getMessage(),
                        "Erreur de connexion", JOptionPane.ERROR_MESSAGE);
                return;
            }
            ctx.demarrerTachesDeFond();
            new FenetrePrincipale(ctx).setVisible(true);
        });
    }
}
