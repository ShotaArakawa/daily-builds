package com.shotaarakawa.merchregi.core;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/** 売上の集計(取消した会計は除く)。 */
public final class Summary {
    public static final class ItemRow {
        public final String name;
        public int qty;
        public long amount;
        ItemRow(String name) { this.name = name; }
    }

    public int saleCount;
    public int itemCount;
    /** 値引き後の合計 */
    public long total;
    public long discount;
    public long cash;
    public long cashless;
    public int voidedCount;
    /** 売上の多い順 */
    public final List<ItemRow> items = new ArrayList<>();
    /** 時(0〜23)ごとの会計数 */
    public final int[] salesByHour = new int[24];

    public long average() { return saleCount == 0 ? 0 : Math.round((double) total / saleCount); }

    public static Summary of(Collection<Sale> sales, TimeZone tz) {
        Summary s = new Summary();
        Map<String, ItemRow> rows = new LinkedHashMap<>();
        Calendar cal = Calendar.getInstance(tz);
        for (Sale sale : sales) {
            if (sale.voided) { s.voidedCount++; continue; }
            s.saleCount++;
            s.itemCount += sale.itemCount();
            s.total += sale.total();
            s.discount += sale.discount;
            if (sale.method == Sale.Method.CASH) s.cash += sale.total(); else s.cashless += sale.total();
            cal.setTimeInMillis(sale.timeMillis);
            s.salesByHour[cal.get(Calendar.HOUR_OF_DAY)]++;
            for (Sale.Line l : sale.lines) {
                // 同じ商品でも途中で値段を変えたら別の行にする(「Tシャツ ¥3,000」「Tシャツ ¥2,500」)
                String key = l.itemId + "|" + l.unitPrice;
                ItemRow r = rows.get(key);
                if (r == null) { r = new ItemRow(l.name); rows.put(key, r); }
                r.qty += l.qty;
                r.amount += l.amount();
            }
        }
        s.items.addAll(rows.values());
        s.items.sort((a, b) -> a.amount != b.amount ? Long.compare(b.amount, a.amount) : Integer.compare(b.qty, a.qty));
        return s;
    }

    /** いちばん会計が多かった時(0〜23)。会計が無ければ -1。 */
    public int peakHour() {
        int best = -1, n = 0;
        for (int h = 0; h < 24; h++) if (salesByHour[h] > n) { n = salesByHour[h]; best = h; }
        return best;
    }
}
