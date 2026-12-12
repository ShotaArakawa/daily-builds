package com.shotaarakawa.merchregi.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** おつりの計算と、よく受け取る金額の候補。 */
public final class Change {
    private Change() {}

    /** 日本の現金の種類(大きい順) */
    public static final int[] DENOMINATIONS = {10000, 5000, 1000, 500, 100, 50, 10, 5, 1};

    /** おつり。足りないときは負の値(あと何円足りないか = -戻り値)。 */
    public static long of(long total, long received) { return received - total; }

    /**
     * 受け取りの候補ボタン: 「ちょうど」→ 1,000 / 5,000 / 10,000 円単位で切り上げた額。
     * 重複を除き最大 4 つ。合計 0 円なら「ちょうど」だけ。
     */
    public static List<Long> quickAmounts(long total) {
        List<Long> out = new ArrayList<>();
        out.add(total);
        if (total <= 0) return out;
        long[] steps = {1000, 5000, 10000};
        for (long step : steps) {
            long v = ((total + step - 1) / step) * step; // step 単位で切り上げ
            if (v != total && !out.contains(v)) out.add(v);
        }
        while (out.size() > 4) out.remove(out.size() - 1);
        return out;
    }

    /**
     * おつりを渡しやすいお札・硬貨の内訳にする(例: 3,500 → 1000×3, 500×1)。
     * 戻り値は 額面 → 枚数(大きい順、0枚は含めない)。
     */
    public static Map<Integer, Integer> breakdown(long change) {
        Map<Integer, Integer> m = new LinkedHashMap<>();
        long rest = Math.max(0, change);
        for (int d : DENOMINATIONS) {
            long n = rest / d;
            if (n > 0) { m.put(d, (int) n); rest -= n * d; }
        }
        return m;
    }

    /** 内訳を短い文字列に(例 "千円札×3 500円玉×1")。 */
    public static String describe(long change) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<Integer, Integer> e : breakdown(change).entrySet()) {
            if (b.length() > 0) b.append(' ');
            b.append(label(e.getKey())).append('×').append(e.getValue());
        }
        return b.toString();
    }

    static String label(int d) {
        switch (d) {
            case 10000: return "1万円札";
            case 5000: return "5千円札";
            case 1000: return "千円札";
            default: return d + "円玉";
        }
    }
}
