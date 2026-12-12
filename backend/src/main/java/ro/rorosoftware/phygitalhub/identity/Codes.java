package ro.rorosoftware.phygitalhub.identity;

import java.security.SecureRandom;

/** Coduri scurte, ușor de citit și tastat (fără 0/O, 1/I/L). */
public final class Codes {

    private static final char[] ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    private Codes() {
    }

    public static String random(int length) {
        char[] out = new char[length];
        for (int i = 0; i < length; i++) {
            out[i] = ALPHABET[RANDOM.nextInt(ALPHABET.length)];
        }
        return new String(out);
    }

    public static String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase().replace("-", "").replace(" ", "");
    }
}
