package com.mgxarnab.pulsedial.util;

import android.provider.CallLog;

import com.mgxarnab.pulsedial.data.CallingCard;
import com.mgxarnab.pulsedial.data.RecentCallItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class CallInsightsCalculator {

    public static class TopContactStat {
        public final String label;
        public final int callCount;
        public final long totalDurationSec;

        public TopContactStat(String label, int callCount, long totalDurationSec) {
            this.label = label;
            this.callCount = callCount;
            this.totalDurationSec = totalDurationSec;
        }
    }

    public static class InsightsSummary {
        public final int totalCalls;
        public final int incomingCalls;
        public final int outgoingCalls;
        public final int missedCalls;
        public final long totalTalkSeconds;
        public final long longestCallSeconds;
        public final String longestCaller;
        public final List<TopContactStat> topContacts;

        public InsightsSummary(int totalCalls, int incomingCalls, int outgoingCalls, int missedCalls,
                               long totalTalkSeconds, long longestCallSeconds, String longestCaller,
                               List<TopContactStat> topContacts) {
            this.totalCalls = totalCalls;
            this.incomingCalls = incomingCalls;
            this.outgoingCalls = outgoingCalls;
            this.missedCalls = missedCalls;
            this.totalTalkSeconds = totalTalkSeconds;
            this.longestCallSeconds = longestCallSeconds;
            this.longestCaller = longestCaller;
            this.topContacts = topContacts;
        }
    }

    private CallInsightsCalculator() {}

    public static InsightsSummary compute(List<RecentCallItem> recents) {
        if (recents == null || recents.isEmpty()) {
            return new InsightsSummary(0, 0, 0, 0, 0L, 0L, "—", Collections.emptyList());
        }
        int total = 0, inc = 0, out = 0, missed = 0;
        long talkSec = 0L;
        long longestSec = 0L;
        String longestName = "—";

        Map<String, TopContactStat> byKey = new HashMap<>();
        for (RecentCallItem item : recents) {
            int count = Math.max(1, item.groupCount);
            total += count;
            if (item.type == CallLog.Calls.MISSED_TYPE || item.type == CallLog.Calls.REJECTED_TYPE) {
                missed += count;
            } else if (item.type == CallLog.Calls.OUTGOING_TYPE) {
                out += count;
            } else {
                inc += count;
            }
            talkSec += Math.max(0L, item.durationSec);
            String cleanLabel = (item.name != null && !item.name.trim().isEmpty())
                    ? item.name.trim()
                    : (item.number != null && !item.number.trim().isEmpty() ? item.number.trim() : "Unknown");
            if (item.maxSingleDurationSec > longestSec) {
                longestSec = item.maxSingleDurationSec;
                longestName = cleanLabel;
            }
            String key = CallingCard.normalizePhoneKey(item.number);
            if (!CallingCard.DEFAULT_KEY.equals(key)) {
                TopContactStat prev = byKey.get(key);
                if (prev == null) {
                    byKey.put(key, new TopContactStat(cleanLabel, count, Math.max(0L, item.durationSec)));
                } else {
                    byKey.put(key, new TopContactStat(
                            prev.label,
                            prev.callCount + count,
                            prev.totalDurationSec + Math.max(0L, item.durationSec)
                    ));
                }
            }
        }

        List<TopContactStat> ranked = new ArrayList<>(byKey.values());
        Collections.sort(ranked, (a, b) -> {
            int cmp = Integer.compare(b.callCount, a.callCount);
            return cmp != 0 ? cmp : Long.compare(b.totalDurationSec, a.totalDurationSec);
        });
        if (ranked.size() > 5) {
            ranked = new ArrayList<>(ranked.subList(0, 5));
        }

        return new InsightsSummary(total, inc, out, missed, talkSec, longestSec, longestName, ranked);
    }

    public static String formatTalkTime(long sec) {
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        if (h > 0) return String.format(Locale.US, "%dh %dm", h, m);
        if (m > 0) return String.format(Locale.US, "%dm %ds", m, s);
        return s + "s";
    }
}
