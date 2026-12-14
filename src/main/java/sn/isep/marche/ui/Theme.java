package sn.isep.marche.ui;

import javax.swing.*;
import java.awt.Color;
import java.awt.Font;
import java.awt.event.ActionListener;

/** Charte graphique homogène : couleurs, polices, boutons, titres. */
public final class Theme {
    public static final Color VERT = new Color(0x0F4F4A);
    public static final Color DORE = new Color(0xE9A820);
    public static final Color FOND = new Color(0xF4F6F5);
    public static final Color ERREUR = new Color(0xB3261E);
    public static final Font POLICE = new Font("SansSerif", Font.PLAIN, 13);

    private Theme() {}

    public static void installer() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels())
                if ("Nimbus".equals(info.getName())) { UIManager.setLookAndFeel(info.getClassName()); break; }
        } catch (Exception ignored) { }
        UIManager.put("defaultFont", POLICE);
    }

    public static JButton bouton(String texte, ActionListener action) {
        JButton b = new JButton(texte);
        b.setFocusPainted(false);
        b.addActionListener(action);
        return b;
    }

    public static JLabel titre(String texte) {
        JLabel l = new JLabel(texte);
        l.setFont(POLICE.deriveFont(Font.BOLD, 19f));
        l.setForeground(VERT);
        return l;
    }

    public static JLabel sousTitre(String texte) {
        JLabel l = new JLabel(texte);
        l.setFont(POLICE.deriveFont(Font.BOLD, 14f));
        return l;
    }
}
