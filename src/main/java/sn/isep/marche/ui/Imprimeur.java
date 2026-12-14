package sn.isep.marche.ui;

import sn.isep.marche.modele.Document;
import sn.isep.marche.util.Formats;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Mise en page d'un Document (EF-33) : en-tête de la plateforme, numéro et date, tableau des lignes, totaux,
 * pagination automatique. Utilisé par l'aperçu et par PrinterJob (java.awt.print).
 */
public class Imprimeur implements Printable {
    public static final Color VERT = new Color(0x0F4F4A);
    private static final Font F_NORMAL = new Font("SansSerif", Font.PLAIN, 10);
    private static final Font F_GRAS = new Font("SansSerif", Font.BOLD, 10);
    private static final Font F_TITRE = new Font("SansSerif", Font.BOLD, 17);
    private static final Font F_PLATEFORME = new Font("SansSerif", Font.BOLD, 14);
    private static final Pattern NUMERIQUE = Pattern.compile("^[-\\d\\s,.]+( FCFA)?$");
    private static final int BAS_DE_PAGE = 18;

    private final Document doc;

    public Imprimeur(Document doc) { this.doc = doc; }

    public Document document() { return doc; }

    public int nombrePages(PageFormat pf) { return decouper(pf).size(); }

    // ------------------------------------------------------------------ pagination
    /** Chaque page : {première ligne, dernière ligne exclue, 1 si les totaux sont imprimés sur cette page}. */
    private List<int[]> decouper(PageFormat pf) {
        int rowH = hauteurLigne();
        int n = doc.lignes().size();
        double h = pf.getImageableHeight() - BAS_DE_PAGE;
        double hautTotaux = doc.totaux().size() * rowH + 16;
        List<int[]> pages = new ArrayList<>();
        int debut = 0;
        boolean premiere = true;
        while (true) {
            double dispo = h - (premiere ? hauteurEntetePremierePage() : 30) - (doc.entetes().isEmpty() ? 0 : rowH);
            int capacite = Math.max(1, (int) (dispo / rowH));
            int fin = Math.min(n, debut + capacite);
            if (fin == n) {
                double reste = dispo - (fin - debut) * rowH;
                if (reste < hautTotaux && fin > debut) {      // les totaux ne tiennent pas : page supplémentaire
                    pages.add(new int[]{debut, fin, 0});
                    pages.add(new int[]{fin, fin, 1});
                } else {
                    pages.add(new int[]{debut, fin, 1});
                }
                return pages;
            }
            pages.add(new int[]{debut, fin, 0});
            debut = fin;
            premiere = false;
        }
    }

    private int hauteurLigne() { return metriques(F_NORMAL).getHeight() + 6; }

    private double hauteurEntetePremierePage() {
        return 46 + 26 + 22 + doc.infos().size() * hauteurLigne() + 14;
    }

    private static FontMetrics metriques(Font f) {
        BufferedImage img = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        FontMetrics fm = g.getFontMetrics(f);
        g.dispose();
        return fm;
    }

    // ------------------------------------------------------------------ rendu
    @Override
    public int print(Graphics g, PageFormat pf, int pageIndex) {
        List<int[]> pages = decouper(pf);
        if (pageIndex < 0 || pageIndex >= pages.size()) return NO_SUCH_PAGE;
        int[] page = pages.get(pageIndex);

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.translate(pf.getImageableX(), pf.getImageableY());
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int largeur = (int) pf.getImageableWidth();
            int rowH = hauteurLigne();
            int y;

            if (pageIndex == 0) {
                g2.setColor(VERT);
                g2.fillRect(0, 0, largeur, 46);                                   // EF-33 : en-tête de la plateforme
                g2.setColor(Color.WHITE);
                g2.setFont(F_PLATEFORME);
                g2.drawString("PLACE DE MARCHÉ MULTI-VENDEURS", 12, 21);
                g2.setFont(F_NORMAL);
                g2.drawString("ISEP Amadou Trawaré — Diamniadio", 12, 37);
                g2.setColor(Color.BLACK);
                y = 46 + 26;
                g2.setFont(F_TITRE);
                g2.drawString(doc.titre(), 0, y);
                g2.setFont(F_GRAS);
                droite(g2, "N° " + doc.numero(), largeur, y - 8);                   // EF-33 : numéro et date
                g2.setFont(F_NORMAL);
                droite(g2, "Date : " + Formats.date(doc.date()), largeur, y + 6);
                y += 22;
                g2.setFont(F_NORMAL);
                for (String info : doc.infos()) { g2.drawString(info, 0, y); y += rowH; }
                y += 6;
            } else {
                g2.setFont(F_GRAS);
                g2.setColor(VERT);
                g2.drawString("PLACE DE MARCHÉ — " + doc.titre() + " " + doc.numero() + " (suite)", 0, 12);
                g2.setColor(Color.BLACK);
                g2.drawLine(0, 18, largeur, 18);
                y = 30;
            }

            if (!doc.entetes().isEmpty()) {
                int[] largeurs = largeursColonnes(largeur);
                boolean[] droite = colonnesNumeriques();
                g2.setFont(F_GRAS);
                g2.setColor(new Color(0xE3EFEC));
                g2.fillRect(0, y - rowH + 5, largeur, rowH);
                g2.setColor(Color.BLACK);
                ligne(g2, doc.entetes(), largeurs, droite, y);
                g2.drawLine(0, y + 5, largeur, y + 5);
                y += rowH;
                g2.setFont(F_NORMAL);
                for (int i = page[0]; i < page[1]; i++) {
                    ligne(g2, doc.lignes().get(i), largeurs, droite, y);
                    g2.setColor(new Color(0xCCCCCC));
                    g2.drawLine(0, y + 5, largeur, y + 5);
                    g2.setColor(Color.BLACK);
                    y += rowH;
                }
            }

            if (page[2] == 1) {
                y += 10;
                g2.setFont(F_GRAS);
                for (String[] t : doc.totaux()) {
                    droite(g2, t[1], largeur, y);
                    g2.drawString(t[0], largeur / 2, y);
                    y += rowH;
                }
            }

            g2.setFont(F_NORMAL);
            g2.setColor(Color.GRAY);
            String pied = "Page " + (pageIndex + 1) + " / " + pages.size();
            g2.drawString(pied, (largeur - g2.getFontMetrics().stringWidth(pied)) / 2, (int) pf.getImageableHeight() - 4);
        } finally {
            g2.dispose();
        }
        return PAGE_EXISTS;
    }

    private void ligne(Graphics2D g2, List<String> cellules, int[] largeurs, boolean[] droite, int y) {
        FontMetrics fm = g2.getFontMetrics();
        int x = 0;
        for (int i = 0; i < largeurs.length && i < cellules.size(); i++) {
            String texte = tronquer(cellules.get(i), fm, largeurs[i] - 8);
            int tx = droite[i] ? x + largeurs[i] - 4 - fm.stringWidth(texte) : x + 4;
            g2.drawString(texte, tx, y);
            x += largeurs[i];
        }
    }

    private int[] largeursColonnes(int largeurTotale) {
        int n = doc.entetes().size();
        double[] poids = new double[n];
        double somme = 0;
        for (int i = 0; i < n; i++) {
            int max = doc.entetes().get(i).length();
            for (List<String> l : doc.lignes()) if (i < l.size()) max = Math.max(max, Math.min(l.get(i).length(), 40));
            poids[i] = Math.max(max, 4) + 2;
            somme += poids[i];
        }
        int[] largeurs = new int[n];
        for (int i = 0; i < n; i++) largeurs[i] = (int) (largeurTotale * poids[i] / somme);
        return largeurs;
    }

    private boolean[] colonnesNumeriques() {
        int n = doc.entetes().size();
        boolean[] num = new boolean[n];
        for (int i = 0; i < n; i++) {
            boolean ok = !doc.lignes().isEmpty();
            for (List<String> l : doc.lignes())
                if (i >= l.size() || !NUMERIQUE.matcher(l.get(i)).matches()) { ok = false; break; }
            num[i] = ok;
        }
        return num;
    }

    private static void droite(Graphics2D g2, String texte, int largeur, int y) {
        g2.drawString(texte, largeur - g2.getFontMetrics().stringWidth(texte), y);
    }

    static String tronquer(String s, FontMetrics fm, int largeur) {
        if (fm.stringWidth(s) <= largeur) return s;
        String suite = "…";
        int fin = s.length();
        while (fin > 0 && fm.stringWidth(s.substring(0, fin) + suite) > largeur) fin--;
        return s.substring(0, fin) + suite;
    }
}
