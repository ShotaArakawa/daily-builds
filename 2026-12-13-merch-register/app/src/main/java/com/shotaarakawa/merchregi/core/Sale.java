package com.shotaarakawa.merchregi.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 確定した1回の会計。商品名と単価は会計時点のものを写して残す(後で商品を編集しても売上は変わらない)。 */
public final class Sale {
    public enum Method { CASH, CASHLESS }

    public static final class Line {
        public final long itemId;
        public final String name;
        public final long unitPrice;
        public final int qty;
        public Line(long itemId, String name, long unitPrice, int qty) {
            this.itemId = itemId; this.name = name; this.unitPrice = unitPrice; this.qty = qty;
        }
        public long amount() { return unitPrice * qty; }
    }

    public final long id;
    public final long eventId;
    public final long timeMillis;
    public final Method method;
    public final List<Line> lines;
    public final long discount;
    public final long received;
    public final boolean voided;

    public Sale(long id, long eventId, long timeMillis, Method method, List<Line> lines, long discount, long received, boolean voided) {
        this.id = id; this.eventId = eventId; this.timeMillis = timeMillis; this.method = method;
        this.lines = Collections.unmodifiableList(new ArrayList<>(lines));
        this.discount = discount; this.received = received; this.voided = voided;
    }

    /** かごから会計を作る。現金で受取額が足りなければ例外。キャッシュレスは受取額 = 合計。 */
    public static Sale fromCart(Cart cart, long eventId, long timeMillis, Method method, long received) {
        if (cart.isEmpty()) throw new IllegalStateException("empty cart");
        long total = cart.total();
        if (method == Method.CASHLESS) received = total;
        else if (received < total) throw new IllegalArgumentException("received < total");
        List<Line> ls = new ArrayList<>();
        for (Cart.Line l : cart.lines()) ls.add(new Line(l.item.id, l.item.name, l.item.price, l.qty));
        return new Sale(0, eventId, timeMillis, method, ls, cart.discount(), received, false);
    }

    public long subtotal() { long s = 0; for (Line l : lines) s += l.amount(); return s; }
    public long total() { return subtotal() - discount; }
    public long change() { return received - total(); }
    public int itemCount() { int n = 0; for (Line l : lines) n += l.qty; return n; }

    public Sale withId(long newId) { return new Sale(newId, eventId, timeMillis, method, lines, discount, received, voided); }
    public Sale asVoided() { return new Sale(id, eventId, timeMillis, method, lines, discount, received, true); }
}
