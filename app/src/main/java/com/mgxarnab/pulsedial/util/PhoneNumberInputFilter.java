package com.mgxarnab.pulsedial.util;

import android.text.InputFilter;
import android.text.Spanned;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

// Caps subscriber numbers to 10 digits while allowing an optional '+' E.164 country code (1-3 digits).
public final class PhoneNumberInputFilter implements InputFilter {

    public static final String DEFAULT_FAKE_NUMBER = "0000000000";
    private static final int MAX_SUBSCRIBER_DIGITS = 10;
    private static final int MAX_USSD_LENGTH = 32;

    private static final Set<String> TWO_DIGIT_COUNTRY_CODES = new HashSet<>(Arrays.asList(
            "20", "27", "30", "31", "32", "33", "34", "36", "39", "40", "41", "43", "44", "45",
            "46", "47", "48", "49", "51", "52", "53", "54", "55", "56", "57", "58", "60", "61",
            "62", "63", "64", "65", "66", "81", "82", "84", "86", "90", "91", "92", "93", "94",
            "95", "98"
    ));

    @Override
    public CharSequence filter(CharSequence source, int start, int end,
                               Spanned dest, int dstart, int dend) {
        StringBuilder next = new StringBuilder(dest.length() + (end - start));
        next.append(dest, 0, dstart);
        next.append(source, start, end);
        next.append(dest, dend, dest.length());

        String candidate = next.toString();
        if (candidate.isEmpty()) return null;

        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < candidate.length(); i++) {
            char c = candidate.charAt(i);
            if (c == '+') {
                if (i != 0) return "";
            } else if (Character.isDigit(c)) {
                digits.append(c);
            } else if (c != ' ' && c != '-') {
                return "";
            }
        }

        int maxDigits = maxAllowedDigits(candidate.startsWith("+"), digits.toString());
        return digits.length() <= maxDigits ? null : "";
    }

    public static boolean canAppendDialpadChar(CharSequence current, char nextChar) {
        String cur = current == null ? "" : current.toString();
        if (nextChar == '+') {
            return cur.isEmpty();
        }
        String candidate = cur + nextChar;
        if (candidate.indexOf('*') >= 0 || candidate.indexOf('#') >= 0) {
            return candidate.length() <= MAX_USSD_LENGTH;
        }
        String digits = extractDigits(candidate);
        int maxDigits = maxAllowedDigits(candidate.startsWith("+"), digits);
        return digits.length() <= maxDigits;
    }

    public static String sanitizeDialpadInput(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return "";
        if (trimmed.indexOf('*') >= 0 || trimmed.indexOf('#') >= 0) {
            StringBuilder ussd = new StringBuilder();
            for (int i = 0; i < trimmed.length() && ussd.length() < MAX_USSD_LENGTH; i++) {
                char c = trimmed.charAt(i);
                if (Character.isDigit(c) || c == '*' || c == '#' || (c == '+' && ussd.length() == 0)) {
                    ussd.append(c);
                }
            }
            return ussd.toString();
        }
        boolean hasPlus = trimmed.startsWith("+");
        String digits = extractDigits(trimmed);
        int maxDigits = maxAllowedDigits(hasPlus, digits);
        if (digits.length() > maxDigits) {
            digits = digits.substring(0, maxDigits);
        }
        return hasPlus ? ("+" + digits) : digits;
    }

    public static String normalizeOrDefault(String raw) {
        if (raw == null || raw.trim().isEmpty()) return DEFAULT_FAKE_NUMBER;
        String trimmed = raw.trim();
        boolean hasPlus = trimmed.startsWith("+");
        String digits = extractDigits(trimmed);
        if (digits.isEmpty()) return DEFAULT_FAKE_NUMBER;
        int maxDigits = maxAllowedDigits(hasPlus, digits);
        if (digits.length() > maxDigits) {
            digits = digits.substring(0, maxDigits);
        }
        return hasPlus ? ("+" + digits) : digits;
    }

    private static int maxAllowedDigits(boolean hasPlus, String digits) {
        if (!hasPlus) return MAX_SUBSCRIBER_DIGITS;
        return resolveCountryCodeLength(digits) + MAX_SUBSCRIBER_DIGITS;
    }

    private static int resolveCountryCodeLength(String digits) {
        if (digits == null || digits.isEmpty()) return 3;
        char first = digits.charAt(0);
        if (first == '1' || first == '7') return 1;
        if (digits.length() >= 2 && TWO_DIGIT_COUNTRY_CODES.contains(digits.substring(0, 2))) {
            return 2;
        }
        return 3;
    }

    private static String extractDigits(String s) {
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isDigit(c)) out.append(c);
        }
        return out.toString();
    }
}
