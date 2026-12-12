package com.shotaarakawa.merchregi.core;

import static org.junit.Assert.*;
import java.util.Arrays;
import org.junit.Test;

public class CartTest {
    static final Item TEE = new Item(1, "Tシャツ", 3000, 2, 0);
    static final Item CD = new Item(2, "CD", 1500, Item.UNLIMITED, 1);
    static final Item BADGE = new Item(3, "缶バッジ", 300, 10, 2);

    @Test public void addsAndTotals() {
        Cart c = new Cart();
        c.add(TEE); c.add(CD); c.add(CD); c.add(BADGE);
        assertEquals(4, c.itemCount());
        assertEquals(3000 + 3000 + 300, c.subtotal());
        assertEquals(c.subtotal(), c.total());
        assertEquals(2, c.qtyOf(2));
        // タップした順に並ぶ
        assertEquals("Tシャツ", c.lines().get(0).item.name);
        assertEquals("CD", c.lines().get(1).item.name);
    }

    @Test public void cannotExceedStock() {
        Cart c = new Cart();
        assertEquals(Cart.AddResult.ADDED, c.add(TEE));
        assertEquals(Cart.AddResult.ADDED, c.add(TEE));
        assertEquals(Cart.AddResult.OUT_OF_STOCK, c.add(TEE));
        assertEquals(2, c.qtyOf(1));
        Item soldOut = new Item(9, "完売品", 1000, 0, 0);
        assertEquals(Cart.AddResult.OUT_OF_STOCK, c.add(soldOut));
    }

    @Test public void unlimitedStockNeverBlocks() {
        Cart c = new Cart();
        for (int i = 0; i < 500; i++) assertEquals(Cart.AddResult.ADDED, c.add(CD));
        assertEquals(500 * 1500, c.total());
    }

    @Test public void removeOneDropsEmptyLine() {
        Cart c = new Cart();
        c.add(CD); c.add(CD);
        c.removeOne(2);
        assertEquals(1, c.qtyOf(2));
        c.removeOne(2);
        assertTrue(c.isEmpty());
        c.removeOne(2); // 無いものを消しても落ちない
        assertTrue(c.isEmpty());
    }

    @Test public void discountIsClampedToSubtotal() {
        Cart c = new Cart();
        c.add(TEE); c.add(CD);
        c.setDiscount(500);
        assertEquals(4000, c.total());
        c.setDiscount(99999);
        assertEquals(0, c.total());
        c.setDiscount(-10);
        assertEquals(0, c.discount());
        c.setDiscount(1000);
        c.removeOne(1); // 小計 1500 に下がっても値引きは 1000 のまま
        assertEquals(500, c.total());
        c.removeOne(2);
        assertEquals(0, c.discount());
    }

    @Test public void clearResetsDiscount() {
        Cart c = new Cart();
        c.add(CD); c.setDiscount(200); c.clear();
        assertTrue(c.isEmpty());
        assertEquals(0, c.discount());
    }

    @Test public void refreshFollowsCatalogChanges() {
        Cart c = new Cart();
        c.add(TEE); c.add(TEE); c.add(CD); c.add(BADGE);
        Item teeNow = new Item(1, "Tシャツ", 2500, 1, 0); // 値下げ+在庫1に修正
        c.refresh(Arrays.asList(teeNow, BADGE));         // CD は削除された
        assertEquals(1, c.qtyOf(1));
        assertEquals(0, c.qtyOf(2));
        assertEquals(2500 + 300, c.total());
    }
}
