package com.mgxarnab.pulsedial.util;

import android.content.Context;
import android.net.Uri;
import android.provider.CallLog;

import com.mgxarnab.pulsedial.data.RecentCallItem;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class CallHistoryExporter {

    private CallHistoryExporter() {}

    public static boolean exportToUri(Context context, Uri destUri, List<RecentCallItem> calls, boolean asCsv) {
        if (destUri == null || calls == null) return false;
        try (OutputStream out = context.getContentResolver().openOutputStream(destUri)) {
            if (out == null) return false;
            String content = asCsv ? buildCsv(calls) : buildJson(calls);
            out.write(content.getBytes(StandardCharsets.UTF_8));
            out.flush();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static String buildJson(List<RecentCallItem> calls) throws Exception {
        JSONObject root = new JSONObject();
        root.put("app", "PulseDial");
        root.put("exportedAt", System.currentTimeMillis());
        root.put("count", calls.size());
        JSONArray arr = new JSONArray();
        for (RecentCallItem c : calls) {
            JSONObject o = new JSONObject();
            o.put("name", c.name == null ? "" : c.name);
            o.put("number", c.number == null ? "" : c.number);
            o.put("type", typeLabel(c.type));
            o.put("dateMillis", c.dateMillis);
            o.put("durationSec", c.durationSec);
            o.put("groupCount", c.groupCount);
            arr.put(o);
        }
        root.put("calls", arr);
        return root.toString(2);
    }

    private static String buildCsv(List<RecentCallItem> calls) {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        StringBuilder sb = new StringBuilder();
        sb.append("Name,Number,Type,Date,DurationSec\n");
        for (RecentCallItem c : calls) {
            sb.append(csvEscape(c.name)).append(',')
              .append(csvEscape(c.number)).append(',')
              .append(typeLabel(c.type)).append(',')
              .append(csvEscape(fmt.format(new Date(c.dateMillis)))).append(',')
              .append(c.durationSec).append('\n');
        }
        return sb.toString();
    }

    private static String typeLabel(int type) {
        if (type == CallLog.Calls.MISSED_TYPE || type == CallLog.Calls.REJECTED_TYPE) return "MISSED";
        if (type == CallLog.Calls.OUTGOING_TYPE) return "OUTGOING";
        return "INCOMING";
    }

    private static String csvEscape(String raw) {
        if (raw == null) return "\"\"";
        return "\"" + raw.replace("\"", "\"\"") + "\"";
    }
}
