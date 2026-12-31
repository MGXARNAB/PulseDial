package com.mgxarnab.pulsedial.util;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

public final class WhatsAppHelper {

    private WhatsAppHelper() {}

    public static void openChat(Context context, String rawNumber) {
        if (context == null || rawNumber == null || rawNumber.trim().isEmpty()) return;
        String cleaned = normalizeForWhatsApp(rawNumber);
        if (cleaned.isEmpty()) {
            Toast.makeText(context, "Invalid phone number", Toast.LENGTH_SHORT).show();
            return;
        }
        Uri waUri = Uri.parse("https://wa.me/" + cleaned);
        try {
            Intent direct = new Intent(Intent.ACTION_VIEW, waUri);
            direct.setPackage("com.whatsapp");
            direct.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(direct);
            return;
        } catch (Exception ignored) {
        }
        try {
            Intent biz = new Intent(Intent.ACTION_VIEW, waUri);
            biz.setPackage("com.whatsapp.w4b");
            biz.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(biz);
            return;
        } catch (Exception ignored) {
        }
        try {
            Intent fallback = new Intent(Intent.ACTION_VIEW, waUri);
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(fallback);
        } catch (Exception e) {
            Toast.makeText(context, "WhatsApp is not installed", Toast.LENGTH_SHORT).show();
        }
    }

    private static String normalizeForWhatsApp(String raw) {
        String trimmed = raw.trim();
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (Character.isDigit(c)) digits.append(c);
        }
        String d = digits.toString();
        if (d.startsWith("00") && d.length() > 2) d = d.substring(2);
        else if (d.startsWith("0") && d.length() == 11) d = "91" + d.substring(1);
        else if (d.length() == 10 && !trimmed.startsWith("+")) d = "91" + d;
        return d;
    }
}
