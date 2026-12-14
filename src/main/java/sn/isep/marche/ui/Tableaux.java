package sn.isep.marche.ui;

import sn.isep.marche.util.Formats;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Tableaux triables (clic sur l'en-tête), montants « 12 500 FCFA », dates « jj/mm/aaaa ». */
public final class Tableaux {
    private Tableaux() {}

    private static class Rendu extends DefaultTableCellRenderer {
        private final java.util.function.Function<Object, String> format;
        Rendu(java.util.function.Function<Object, String> format, int alignement) {
            this.format = format;
            setHorizontalAlignment(alignement);
        }
        @Override protected void setValue(Object v) { setText(v == null ? "" : format.apply(v)); }
    }

    public static JTable creer(ModeleTable<?> modele) {
        JTable t = new JTable(modele);
        t.setAutoCreateRowSorter(true);
        t.setRowHeight(26);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setFillsViewportHeight(true);
        t.getTableHeader().setReorderingAllowed(false);
        t.setDefaultRenderer(BigDecimal.class, new Rendu(v -> Formats.montant((BigDecimal) v), SwingConstants.RIGHT));
        t.setDefaultRenderer(LocalDateTime.class, new Rendu(v -> Formats.dateHeure((LocalDateTime) v), SwingConstants.LEFT));
        t.setDefaultRenderer(LocalDate.class, new Rendu(v -> Formats.date((LocalDate) v), SwingConstants.LEFT));
        t.setDefaultRenderer(Integer.class, new Rendu(Object::toString, SwingConstants.RIGHT));
        t.setDefaultRenderer(Long.class, new Rendu(Object::toString, SwingConstants.RIGHT));
        return t;
    }

    /** Indice de la ligne sélectionnée dans le modèle, ou -1. */
    public static int selection(JTable t) {
        int v = t.getSelectedRow();
        return v < 0 ? -1 : t.convertRowIndexToModel(v);
    }

    public static <T> T selectionnee(JTable t, ModeleTable<T> m) {
        int i = selection(t);
        return i < 0 ? null : m.get(i);
    }
}
