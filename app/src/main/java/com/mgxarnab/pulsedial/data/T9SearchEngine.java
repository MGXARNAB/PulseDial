package com.mgxarnab.pulsedial.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class T9SearchEngine {

    private T9SearchEngine() {}

    public static List<ContactItem> search(List<ContactItem> contacts, String queryDigits, int maxResults) {
        if (contacts == null || contacts.isEmpty() || queryDigits == null || queryDigits.isEmpty()) {
            return Collections.emptyList();
        }
        String cleanQuery = stripNonT9(queryDigits);
        if (cleanQuery.isEmpty()) return Collections.emptyList();

        List<ScoredContact> scored = new ArrayList<>();
        for (ContactItem c : contacts) {
            int score = computeMatchScore(c, cleanQuery);
            if (score > 0) {
                scored.add(new ScoredContact(c, score));
            }
        }
        Collections.sort(scored, new Comparator<ScoredContact>() {
            @Override
            public int compare(ScoredContact a, ScoredContact b) {
                return Integer.compare(b.score, a.score);
            }
        });

        List<ContactItem> out = new ArrayList<>();
        int limit = Math.min(maxResults, scored.size());
        for (int i = 0; i < limit; i++) {
            out.add(scored.get(i).contact);
        }
        return out;
    }

    private static int computeMatchScore(ContactItem contact, String q) {
        int score = 0;
        String t9Name = toT9Digits(contact.name);
        String t9Initials = toT9Initials(contact.name);
        String digitsOnlyNum = stripNonT9(contact.number);

        if (t9Name.startsWith(q)) {
            score = Math.max(score, 120);
        } else if (t9Initials.startsWith(q)) {
            score = Math.max(score, 110);
        } else if (t9Name.contains(q)) {
            score = Math.max(score, 85);
        }

        if (digitsOnlyNum.startsWith(q)) {
            score = Math.max(score, 100);
        } else if (digitsOnlyNum.contains(q)) {
            score = Math.max(score, 75);
        }

        if (score > 0 && contact.starred) {
            score += 15;
        }
        return score;
    }

    private static String toT9Digits(String text) {
        if (text == null) return "";
        String lower = text.toLowerCase(Locale.US);
        StringBuilder sb = new StringBuilder(lower.length());
        for (int i = 0; i < lower.length(); i++) {
            char ch = lower.charAt(i);
            char mapped = mapChar(ch);
            if (mapped != 0) sb.append(mapped);
        }
        return sb.toString();
    }

    private static String toT9Initials(String text) {
        if (text == null) return "";
        String[] parts = text.trim().toLowerCase(Locale.US).split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (!p.isEmpty()) {
                char m = mapChar(p.charAt(0));
                if (m != 0) sb.append(m);
            }
        }
        return sb.toString();
    }

    private static String stripNonT9(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= '0' && c <= '9') || c == '*' || c == '#') {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static char mapChar(char ch) {
        if (ch >= '0' && ch <= '9') return ch;
        switch (ch) {
            case 'a': case 'b': case 'c': return '2';
            case 'd': case 'e': case 'f': return '3';
            case 'g': case 'h': case 'i': return '4';
            case 'j': case 'k': case 'l': return '5';
            case 'm': case 'n': case 'o': return '6';
            case 'p': case 'q': case 'r': case 's': return '7';
            case 't': case 'u': case 'v': return '8';
            case 'w': case 'x': case 'y': case 'z': return '9';
            default: return 0;
        }
    }

    private static class ScoredContact {
        final ContactItem contact;
        final int score;

        ScoredContact(ContactItem contact, int score) {
            this.contact = contact;
            this.score = score;
        }
    }
}
