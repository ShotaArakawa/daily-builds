package com.shotaarakawa.merchregi.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** いま会計中のかご。タップした順に並ぶ。 */
public final class Cart {
    public enum AddResult { ADDED, OUT_OF_STOCK }

    public static final class Line {
        public final Item item;
        public final int qty;
        Line(Item item, int qty) { this.item = item; this.qty = qty; }
        public long amount() { return item.price * qty; }
    }

    private final LinkedHashMap<Long, Line> lines = new LinkedHashMap<>();
    private long discount;

    /** 1つ追加。在庫を数える商品は、かごの数が在庫を超えないようにする。 */
    public AddResult add(Item item) {
        Line cur = lines.get(item.id);
        int q = cur == null ? 0 : cur.qty;
        if (item.tracksStock() && q + 1 > item.stock) return AddResult.OUT_OF_STOCK;
        lines.put(item.id, new Line(item, q + 1));
        clampDiscount();
        return AddResult.ADDED;
    }

    /** 1つ減らす。0になったら行ごと消える。 */
    public void removeOne(long itemId) {
        Line cur = lines.get(itemId);
        if (cur == null) return;
        if (cur.qty <= 1) lines.remove(itemId);
        else lines.put(itemId, new Line(cur.item, cur.qty - 1));
        clampDiscount();
    }

    /** 商品の情報(価格・在庫)が変わったときに差し替える。消えた商品は外す。在庫を超えた分は減らす。 */
    public void refresh(List<Item> catalog) {
        Map<Long, Item> byId = new LinkedHashMap<>();
        for (Item it : catalog) byId.put(it.id, it);
        List<Long> ids = new ArrayList<>(lines.keySet());
        for (Long id : ids) {
            Item fresh = byId.get(id);
            Line cur = lines.get(id);
            if (fresh == null) { lines.remove(id); continue; }
            int q = fresh.tracksStock() ? Math.min(cur.qty, fresh.stock) : cur.qty;
            if (q <= 0) lines.remove(id);
            else lines.put(id, new Line(fresh, q));
        }
        clampDiscount();
    }

    public void clear() { lines.clear(); discount = 0; }

    public boolean isEmpty() { return lines.isEmpty(); }

    public int qtyOf(long itemId) { Line l = lines.get(itemId); return l == null ? 0 : l.qty; }

    public int itemCount() { int n = 0; for (Line l : lines.values()) n += l.qty; return n; }

    public List<Line> lines() { return Collections.unmodifiableList(new ArrayList<>(lines.values())); }

    public long subtotal() { long s = 0; for (Line l : lines.values()) s += l.amount(); return s; }

    /** 値引き(セット割など)。小計を超えないように丸める。 */
    public void setDiscount(long yen) { discount = Math.max(0, yen); clampDiscount(); }

    public long discount() { return discount; }

    public long total() { return subtotal() - discount; }

    private void clampDiscount() { discount = Math.min(discount, subtotal()); }
}
