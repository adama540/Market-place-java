package sn.isep.marche.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/** Hachage PBKDF2 avec sel (RG-15). */
public final class PasswordHasher {
    private static final int ITERATIONS = 120_000;
    private static final int LONGUEUR_BITS = 256;
    private static final SecureRandom RNG = new SecureRandom();

    private PasswordHasher() {}

    public static String genererSel() {
        byte[] sel = new byte[16];
        RNG.nextBytes(sel);
        return Base64.getEncoder().encodeToString(sel);
    }

    public static String hacher(String motDePasse, String selBase64) {
        try {
            PBEKeySpec spec = new PBEKeySpec(motDePasse.toCharArray(),
                    Base64.getDecoder().decode(selBase64), ITERATIONS, LONGUEUR_BITS);
            byte[] h = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(h);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 indisponible", e);
        }
    }

    public static boolean verifier(String motDePasse, String selBase64, String hashAttendu) {
        byte[] a = hacher(motDePasse, selBase64).getBytes();
        byte[] b = hashAttendu.getBytes();
        return MessageDigest.isEqual(a, b); // comparaison à temps constant
    }
}
