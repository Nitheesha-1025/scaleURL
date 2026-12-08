package com.scaleurl.url;

import java.security.SecureRandom;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

@Component
public class ShortCodeGenerator {

    static final int LENGTH = 6;
    private static final Pattern CODE = Pattern.compile("^[0-9A-Za-z]{6}$");
    private static final char[] ALPHABET =
            "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz".toCharArray();

    private final SecureRandom random = new SecureRandom();

    public static boolean isWellFormed(String shortCode) {
        return shortCode != null && CODE.matcher(shortCode).matches();
    }

    public String generate() {
        char[] code = new char[LENGTH];
        for (int index = 0; index < LENGTH; index++) {
            code[index] = ALPHABET[random.nextInt(ALPHABET.length)];
        }
        return new String(code);
    }
}
