package sn.isep.marche.ui;

import sn.isep.marche.modele.MetierException;

import javax.swing.*;
import java.awt.Component;

/** Messages à l'utilisateur, en français. Les erreurs métier s'affichent telles quelles. */
public final class Dialogues {
    private Dialogues() {}

    public static void erreur(Component parent, Throwable t) {
        boolean metier = t instanceof MetierException;
        String message = metier ? t.getMessage() : "Une erreur inattendue est survenue : " + t.getMessage();
        if (!metier) t.printStackTrace();
        JOptionPane.showMessageDialog(parent, message, "Erreur", JOptionPane.ERROR_MESSAGE);
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Information", JOptionPane.INFORMATION_MESSAGE);
    }

    /** Confirmation obligatoire avant toute action irréversible (annuler une commande, suspendre une boutique). */
    public static boolean confirmer(Component parent, String message) {
        Object[] options = {"Oui", "Non"};
        return JOptionPane.showOptionDialog(parent, message, "Confirmation", JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE, null, options, options[1]) == 0;
    }
}
