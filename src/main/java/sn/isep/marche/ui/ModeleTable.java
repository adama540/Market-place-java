package sn.isep.marche.ui;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Modèle de tableau générique : une fonction par colonne. Les montants restent des BigDecimal (tri numérique). */
public class ModeleTable<T> extends AbstractTableModel {
    private final String[] colonnes;
    private final List<Function<T, Object>> extracteurs;
    private List<T> lignes = new ArrayList<>();

    @SafeVarargs
    public ModeleTable(String[] colonnes, Function<T, Object>... extracteurs) {
        this.colonnes = colonnes;
        this.extracteurs = List.of(extracteurs);
    }

    public void setLignes(List<T> nouvelles) { this.lignes = new ArrayList<>(nouvelles); fireTableDataChanged(); }
    public T get(int ligne) { return lignes.get(ligne); }
    public List<T> lignes() { return lignes; }

    @Override public int getRowCount() { return lignes.size(); }
    @Override public int getColumnCount() { return colonnes.length; }
    @Override public String getColumnName(int c) { return colonnes[c]; }
    @Override public Object getValueAt(int l, int c) { return extracteurs.get(c).apply(lignes.get(l)); }

    @Override
    public Class<?> getColumnClass(int c) {
        for (int i = 0; i < Math.min(lignes.size(), 20); i++) {
            Object v = getValueAt(i, c);
            if (v != null) return v.getClass();
        }
        return Object.class;
    }
}
