package sn.isep.marche.ui;

import javax.swing.*;
import java.awt.*;
import java.util.concurrent.Callable;

/** Fenêtre modale contenant un Formulaire ; reste ouverte tant que la saisie est refusée. */
public class DialogueFormulaire extends JDialog {
    public DialogueFormulaire(Window parent, String titre, String libelleOk, Formulaire form,
                              Callable<?> soumission, Runnable apres) {
        super(parent, titre, ModalityType.APPLICATION_MODAL);
        JButton ok = new JButton(libelleOk);
        JButton annuler = Theme.bouton("Annuler", e -> dispose());
        ok.addActionListener(e -> {
            form.effacerErreurs();
            ok.setEnabled(false);
            Taches.executer(this, soumission, r -> { dispose(); if (apres != null) apres.run(); }, t -> {
                ok.setEnabled(true);
                form.afficherErreur(t);
            });
        });
        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        boutons.add(annuler);
        boutons.add(ok);
        form.setBorder(BorderFactory.createEmptyBorder(10, 10, 4, 10));
        setLayout(new BorderLayout());
        add(form, BorderLayout.CENTER);
        add(boutons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(ok);
        pack();
        setMinimumSize(new Dimension(420, getHeight()));
        setLocationRelativeTo(parent);
    }
}
