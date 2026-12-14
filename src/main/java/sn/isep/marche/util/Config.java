package sn.isep.marche.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Lecture de config.properties (un fichier externe ./config.properties a priorité, utile au déploiement). */
public final class Config {
    private static final Properties P = new Properties();

    static {
        try (InputStream in = Config.class.getResourceAsStream("/config.properties")) {
            if (in != null) P.load(in);
            Path externe = Path.of("config.properties");
            if (Files.exists(externe)) {
                try (InputStream ext = Files.newInputStream(externe)) { P.load(ext); }
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private Config() {}

    /** Une propriété système (-Dpool.taille=50) l'emporte sur config.properties : pratique pour les campagnes de mesure. */
    public static String get(String cle) {
        String v = System.getProperty(cle);
        return v != null ? v : P.getProperty(cle);
    }

    public static int getInt(String cle) { return Integer.parseInt(get(cle).trim()); }
}
