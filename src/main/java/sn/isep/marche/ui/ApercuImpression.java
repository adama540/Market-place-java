package sn.isep.marche.ui;

import sn.isep.marche.modele.Document;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;

/**
 * Aperçu avant impression (EF-32, obligatoire) : affiche les pages telles qu'elles seront imprimées, puis lance
 * l'impression. Pour enregistrer en PDF (EF-33), choisir l'imprimante virtuelle « Microsoft Print to PDF » ou CUPS-PDF.
 */
public class ApercuImpression extends JDialog {
    private final Imprimeur imprimeur;
    private final PageFormat format;
    private final JLabel numeroPage = new JLabel();
    private int page;

    public static void afficher(Component parent, Document doc) {
        Window fenetre = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        new ApercuImpression(fenetre, doc).setVisible(true);
    }

    public ApercuImpression(Window parent, Document doc) {
        super(parent, "Aperçu avant impression — " + doc.titre(), ModalityType.APPLICATION_MODAL);
        this.imprimeur = new Imprimeur(doc);
        this.format = pageA4();

        JPanel feuille = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                double echelle = Math.min((getWidth() - 30) / format.getWidth(), (getHeight() - 30) / format.getHeight());
                double x = (getWidth() - format.getWidth() * echelle) / 2, y = (getHeight() - format.getHeight() * echelle) / 2;
                g2.translate(x, y);
                g2.scale(echelle, echelle);
                g2.setColor(Color.WHITE);
                g2.fill(new Rectangle2D.Double(0, 0, format.getWidth(), format.getHeight()));
                g2.setColor(Color.LIGHT_GRAY);
                g2.draw(new Rectangle2D.Double(0, 0, format.getWidth(), format.getHeight()));
                imprimeur.print(g2, format, page);
                g2.dispose();
            }
        };
        feuille.setBackground(new Color(0x8A9A97));
        feuille.setPreferredSize(new Dimension(640, 760));

        JButton precedent = Theme.bouton("◀ Précédent", e -> aller(page - 1, feuille));
        JButton suivant = Theme.bouton("Suivant ▶", e -> aller(page + 1, feuille));
        JButton imprimer = Theme.bouton("Imprimer…", e -> imprimer());
        JButton fermer = Theme.bouton("Fermer", e -> dispose());
        JPanel barre = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 8));
        barre.add(precedent);
        barre.add(numeroPage);
        barre.add(suivant);
        barre.add(imprimer);
        barre.add(fermer);
        JLabel aide = new JLabel("  Pour enregistrer en PDF : choisissez « Microsoft Print to PDF » (ou CUPS-PDF) dans la boîte d'impression.");
        aide.setFont(aide.getFont().deriveFont(11f));

        setLayout(new BorderLayout());
        add(feuille, BorderLayout.CENTER);
        JPanel bas = new JPanel(new BorderLayout());
        bas.add(barre, BorderLayout.CENTER);
        bas.add(aide, BorderLayout.SOUTH);
        add(bas, BorderLayout.SOUTH);
        aller(0, feuille);
        pack();
        setLocationRelativeTo(parent);
    }

    private void aller(int nouvelle, JComponent feuille) {
        int total = imprimeur.nombrePages(format);
        page = Math.max(0, Math.min(nouvelle, total - 1));
        numeroPage.setText("Page " + (page + 1) + " / " + total);
        feuille.repaint();
    }

    /** Impression hors du thread graphique (SwingWorker) : l'écran ne se fige pas. */
    private void imprimer() {
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName(imprimeur.document().titre() + " " + imprimeur.document().numero());
        job.setPrintable(imprimeur, format);
        if (!job.printDialog()) return;
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws PrinterException { job.print(); return null; }
            @Override protected void done() {
                try { get(); Dialogues.info(ApercuImpression.this, "Document envoyé à l'impression."); }
                catch (Exception e) { Dialogues.erreur(ApercuImpression.this, e.getCause() != null ? e.getCause() : e); }
            }
        }.execute();
    }

    private static PageFormat pageA4() {
        Paper p = new Paper();
        p.setSize(595, 842);
        p.setImageableArea(36, 36, 523, 770);
        PageFormat pf = new PageFormat();
        pf.setPaper(p);
        return pf;
    }
}
