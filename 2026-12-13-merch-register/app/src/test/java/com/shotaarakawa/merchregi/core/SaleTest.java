package com.shotaarakawa.merchregi.core;

import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class SaleTest {
    static Cart cart() {
        Cart c = new Cart();
        c.add(CartTest.TEE); c.add(CartTest.CD); c.add(CartTest.CD);
        c.setDiscount(500);
        return c;
    }

    @Test public void cashSaleRecordsChange() {
        Sale s = Sale.fromCart(cart(), 7, 1000L, Sale.Method.CASH, 10000);
        assertEquals(6000, s.subtotal());
        assertEquals(5500, s.total());
        assertEquals(4500, s.change());
        assertEquals(3, s.itemCount());
        assertEquals(7, s.eventId);
        assertEquals("Tシャツ", s.lines.get(0).name);
        assertFalse(s.voided);
    }

    @Test(expected = IllegalArgumentException.class)
    public void cashShortfallIsRejected() { Sale.fromCart(cart(), 1, 0, Sale.Method.CASH, 5000); }

    @Test(expected = IllegalStateException.class)
    public void emptyCartIsRejected() { Sale.fromCart(new Cart(), 1, 0, Sale.Method.CASH, 0); }

    @Test public void cashlessReceivesExactTotal() {
        Sale s = Sale.fromCart(cart(), 1, 0, Sale.Method.CASHLESS, 0);
        assertEquals(s.total(), s.received);
        assertEquals(0, s.change());
    }

    @Test public void saleKeepsPriceAtTimeOfSale() {
        Cart c = new Cart();
        Item tee = new Item(1, "Tシャツ", 3000, 5, 0);
        c.add(tee);
        Sale s = Sale.fromCart(c, 1, 0, Sale.Method.CASH, 3000);
        c.refresh(Arrays.asList(new Item(1, "Tシャツ(新色)", 2000, 5, 0)));
        assertEquals(3000, s.total());
        assertEquals("Tシャツ", s.lines.get(0).name);
    }

    @Test public void inventoryMovesOnSellAndVoid() {
        List<Item> items = Arrays.asList(CartTest.TEE, CartTest.CD, CartTest.BADGE);
        Sale s = Sale.fromCart(cart(), 1, 0, Sale.Method.CASH, 10000);
        List<Item> after = Inventory.sell(items, s);
        assertEquals(1, after.get(0).stock);              // Tシャツ 2 → 1
        assertEquals(Item.UNLIMITED, after.get(1).stock); // CD は数えない
        assertEquals(10, after.get(2).stock);             // 売れていない
        assertTrue(Inventory.isLow(after.get(0), 2));
        assertFalse(Inventory.isLow(after.get(1), 2));
        List<Item> back = Inventory.restore(after, s.asVoided());
        assertEquals(2, back.get(0).stock);
    }

    @Test public void stockNeverGoesNegative() {
        Item one = new Item(1, "ラス1", 1000, 1, 0);
        Sale s = new Sale(1, 1, 0, Sale.Method.CASH,
                Arrays.asList(new Sale.Line(1, "ラス1", 1000, 3)), 0, 3000, false);
        assertEquals(0, Inventory.sell(Arrays.asList(one), s).get(0).stock);
    }

    @Test(expected = IllegalArgumentException.class)
    public void itemNeedsName() { new Item(1, "  ", 100, 1, 0); }

    @Test(expected = IllegalArgumentException.class)
    public void itemPriceNotNegative() { new Item(1, "x", -1, 1, 0); }
}
