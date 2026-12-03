package com.gulfshore.pms.util;

import java.security.SecureRandom;

public final class ConfirmationCodes {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private ConfirmationCodes() {
    }

    public static String next() {
        StringBuilder code = new StringBuilder("GS");
        for (int i = 0; i < 8; i++) {
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }
}
