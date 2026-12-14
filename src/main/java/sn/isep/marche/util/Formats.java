package sn.isep.marche.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formats d'affichage : montants « 12 500 FCFA », dates « jj/mm/aaaa ». */
public final class Formats {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Formats() {}

    public static String montant(BigDecimal m) {
        if (m == null) return "";
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.FRANCE);
        sym.setGroupingSeparator(' ');                       // espace simple : s'imprime partout
        boolean entier = m.stripTrailingZeros().scale() <= 0;
        DecimalFormat df = new DecimalFormat(entier ? "#,##0" : "#,##0.00", sym);
        return df.format(entier ? m.setScale(0, RoundingMode.HALF_UP) : m) + " FCFA";
    }

    public static String date(LocalDate d) { return d == null ? "" : DATE.format(d); }
    public static String dateHeure(LocalDateTime d) { return d == null ? "" : DATE_HEURE.format(d); }

    /** Lit « jj/mm/aaaa » ; lève DateTimeParseException si le format est incorrect. */
    public static LocalDate parseDate(String texte) { return LocalDate.parse(texte.trim(), DATE); }
}
