package sn.isep.marche.ui;

import sn.isep.marche.modele.ValidationException;

import javax.swing.*;
import java.awt.*;
import java.util.HashMap;
import java.util.Map;

/** Formulaire validé : le message d'erreur en français s'affiche à côté du champ concerné. */
public class Formulaire extends JPanel {
    private final Map<String, JLabel> erreurs = new HashMap<>();
    private int ligne;

    public Formulaire() { super(new GridBagLayout()); }

    public <T extends JComponent> T ajouter(String cle, String libelle, T champ) {
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 4, 0, 4);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0; c.gridy = ligne * 2;
        add(new JLabel(libelle), c);
        c.gridx = 1; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL;
        add(champ, c);
        JLabel erreur = new JLabel(" ");
        erreur.setForeground(Theme.ERREUR);
        erreur.setFont(erreur.getFont().deriveFont(11f));
        c.gridy = ligne * 2 + 1; c.insets = new Insets(0, 4, 2, 4);
        add(erreur, c);
        erreurs.put(cle, erreur);
        ligne++;
        return champ;
    }

    public void effacerErreurs() { erreurs.values().forEach(l -> l.setText(" ")); }

    public void erreur(String champ, String message) {
        JLabel l = erreurs.get(champ);
        if (l != null) l.setText(message); else Dialogues.erreur(this, new sn.isep.marche.modele.MetierException(message));
    }

    /** Erreur de saisie : à côté du champ ; autre erreur : boîte de dialogue. */
    public void afficherErreur(Throwable t) {
        if (t instanceof ValidationException v && erreurs.containsKey(v.getChamp())) erreurs.get(v.getChamp()).setText(v.getMessage());
        else Dialogues.erreur(this, t);
    }
}
