package com.mgxarnab.pulsedial.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RecentCallItem {
    public final String id;
    public final String name;
    public final String number;
    public final int type;
    public final long dateMillis;
    public final long durationSec;
    public final long maxSingleDurationSec;
    public final int groupCount;
    public final List<String> groupedCallIds;

    public RecentCallItem(String id, String name, String number, int type, long dateMillis, long durationSec, int groupCount) {
        this(id, name, number, type, dateMillis, durationSec, Math.max(0L, durationSec), groupCount,
                id == null ? Collections.emptyList() : Collections.singletonList(id));
    }

    public RecentCallItem(String id, String name, String number, int type, long dateMillis,
                          long durationSec, long maxSingleDurationSec, int groupCount, List<String> groupedCallIds) {
        this.id = id == null ? "" : id;
        this.name = name;
        this.number = number == null ? "" : number;
        this.type = type;
        this.dateMillis = dateMillis;
        this.durationSec = Math.max(0L, durationSec);
        this.maxSingleDurationSec = Math.max(0L, maxSingleDurationSec);
        this.groupCount = Math.max(1, groupCount);
        this.groupedCallIds = groupedCallIds == null
                ? Collections.singletonList(this.id)
                : Collections.unmodifiableList(new ArrayList<>(groupedCallIds));
    }

    public String getDisplayTitle() {
        String base;
        if (name != null && !name.trim().isEmpty()) base = name;
        else if (number != null && !number.trim().isEmpty()) base = number;
        else base = "Unknown Caller";
        return groupCount > 1 ? (base + " (" + groupCount + ")") : base;
    }
}
