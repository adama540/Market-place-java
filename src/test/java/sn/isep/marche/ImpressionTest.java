package sn.isep.marche;

import org.junit.jupiter.api.Test;
import sn.isep.marche.modele.*;
import sn.isep.marche.service.DocumentService;
import sn.isep.marche.ui.Imprimeur;
import sn.isep.marche.util.Formats;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** EF-32, EF-33 et formats d'affichage : tests sans base de données. */
class ImpressionTest {

    @Test
    void montantsEtDatesFormates() {
        assertEquals("12 500 FCFA", Formats.montant(new BigDecimal("12500.00")));
        assertEquals("1 250 000 FCFA", Formats.montant(new BigDecimal("1250000")));
        assertEquals("21,75 FCFA", Formats.montant(new BigDecimal("21.75")));
        assertEquals("09/12/2026", Formats.date(LocalDate.of(2026, 12, 9)));
        assertEquals(LocalDate.of(2026, 12, 1), Formats.parseDate("01/12/2026"));
        assertThrows(DateTimeParseException.class, () -> Formats.parseDate("2026-12-01"));
    }

    @Test
    void releveVendeurMisEnFormePourLImpression() {
        LigneReleve l = new LigneReleve(LocalDateTime.of(2026, 12, 3, 10, 0), 42, "Sneaker rouge", 2,
                new BigDecimal("50000"), new BigDecimal("5000.00"));
        ReleveVendeur r = new ReleveVendeur("Boutique Teranga", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), 1,
                new BigDecimal("50000"), new BigDecimal("5000.00"), new BigDecimal("45000.00"), List.of(l));
        Document d = DocumentService.documentReleve(r);
        assertEquals("RELEVÉ VENDEUR", d.titre());
        assertEquals("REL-20261201-20261231", d.numero());
        assertEquals(7, d.entetes().size());
        assertEquals("45 000 FCFA", d.totaux().get(2)[1]);
        assertEquals("03/12/2026", d.lignes().get(0).get(0));
    }

    @Test
    void paginationEtRenduDuDocument() {
        PageFormat pf = a4();
        Imprimeur court = new Imprimeur(document(3));
        assertEquals(1, court.nombrePages(pf));

        Imprimeur long_ = new Imprimeur(document(200));
        int pages = long_.nombrePages(pf);
        assertTrue(pages > 1, "200 lignes doivent tenir sur plusieurs pages");

        BufferedImage image = new BufferedImage(595, 842, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            for (int p = 0; p < pages; p++) assertEquals(Printable.PAGE_EXISTS, long_.print(g, pf, p));
            assertEquals(Printable.NO_SUCH_PAGE, long_.print(g, pf, pages));
        } finally {
            g.dispose();
        }
    }

    private static Document document(int lignes) {
        List<List<String>> rows = new ArrayList<>();
        for (int i = 1; i <= lignes; i++)
            rows.add(List.of("Boutique " + (i % 5), "Produit numéro " + i, String.valueOf(1 + i % 3), "10 000 FCFA", (10_000 * (1 + i % 3)) + " FCFA"));
        return new Document("FACTURE", "FAC-2026-000001", LocalDate.of(2026, 12, 9), List.of("Client : Awa Diop", "Livraison : Dakar"),
                List.of("Vendeur", "Produit", "Qté", "Prix unitaire", "Total"), rows,
                List.<String[]>of(new String[]{"TOTAL", "123 000 FCFA"}));
    }

    private static PageFormat a4() {
        Paper p = new Paper();
        p.setSize(595, 842);
        p.setImageableArea(36, 36, 523, 770);
        PageFormat pf = new PageFormat();
        pf.setPaper(p);
        return pf;
    }
}
