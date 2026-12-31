package com.mgxarnab.pulsedial.util;

public final class NumberClassifier {

    private NumberClassifier() {}

    public static String classify(String rawNumber) {
        if (rawNumber == null || rawNumber.trim().isEmpty()) {
            return "Private";
        }
        String trimmed = rawNumber.trim();
        String digits = trimmed.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return "Private";

        String local = digits;
        if (trimmed.startsWith("+91") && digits.length() > 2) {
            local = digits.substring(2);
        } else if (digits.startsWith("91") && digits.length() == 12) {
            local = digits.substring(2);
        } else if (digits.startsWith("0") && digits.length() == 11) {
            local = digits.substring(1);
        }

        if (local.startsWith("140") && local.length() >= 7) {
            return "Telemarketer";
        }
        if (local.startsWith("160") && local.length() >= 7) {
            return "Service Call";
        }
        if (local.startsWith("1800") || local.startsWith("1860")) {
            return "Toll-Free";
        }
        if (digits.length() <= 6) {
            return "Shortcode";
        }
        if (trimmed.startsWith("+") && !trimmed.startsWith("+91")) {
            return "International";
        }
        return "";
    }

    public static boolean isLikelySpamOrPromo(String rawNumber) {
        return "Telemarketer".equals(classify(rawNumber));
    }
}
