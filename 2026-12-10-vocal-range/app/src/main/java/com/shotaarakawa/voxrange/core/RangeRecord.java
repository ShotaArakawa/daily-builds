package com.shotaarakawa.voxrange.core;

import java.util.List;

/** 1回分の測定結果。 */
public final class RangeRecord {
    public final long timeMillis;
    public final int low;
    public final int high;

    public RangeRecord(long timeMillis, int low, int high) {
        if (low > high) throw new IllegalArgumentException("low > high");
        this.timeMillis = timeMillis;
        this.low = low;
        this.high = high;
    }

    public int width() { return high - low; }

    /** 履歴全体での自己ベスト(最も低い音と最も高い音)。空なら null。 */
    public static RangeRecord personalBest(List<RangeRecord> records) {
        if (records.isEmpty()) return null;
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        long last = 0;
        for (RangeRecord r : records) {
            lo = Math.min(lo, r.low);
            hi = Math.max(hi, r.high);
            last = Math.max(last, r.timeMillis);
        }
        return new RangeRecord(last, lo, hi);
    }

    /** 最初の記録から最高音が何半音伸びたか(記録 2 件未満は 0)。records は古い順。 */
    public static int highGain(List<RangeRecord> records) {
        if (records.size() < 2) return 0;
        int first = records.get(0).high;
        int best = first;
        for (RangeRecord r : records) best = Math.max(best, r.high);
        return best - first;
    }
}
