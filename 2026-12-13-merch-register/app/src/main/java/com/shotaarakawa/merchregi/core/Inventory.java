package com.shotaarakawa.merchregi.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 会計・取消に合わせて在庫を動かす(在庫を数えない商品はそのまま)。 */
public final class Inventory {
    private Inventory() {}

    /** 売れた分を減らす。sign=+1 で取消(戻す)。 */
    public static List<Item> apply(List<Item> items, Sale sale, int sign) {
        Map<Long, Integer> delta = new HashMap<>();
        for (Sale.Line l : sale.lines) delta.merge(l.itemId, l.qty, Integer::sum);
        List<Item> out = new ArrayList<>(items.size());
        for (Item it : items) {
            Integer d = delta.get(it.id);
            if (d == null || !it.tracksStock()) out.add(it);
            else out.add(it.withStock(it.stock + sign * d));
        }
        return out;
    }

    /** 売る: 在庫を減らす */
    public static List<Item> sell(List<Item> items, Sale sale) { return apply(items, sale, -1); }

    /** 取り消す: 在庫を戻す */
    public static List<Item> restore(List<Item> items, Sale sale) { return apply(items, sale, +1); }

    /** 残りわずか(在庫を数える商品で、残り threshold 個以下) */
    public static boolean isLow(Item it, int threshold) { return it.tracksStock() && it.stock <= threshold; }
}
