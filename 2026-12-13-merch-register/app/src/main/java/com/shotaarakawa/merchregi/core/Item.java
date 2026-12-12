package com.shotaarakawa.merchregi.core;

/** 物販の商品。在庫は全イベント共通(会場をまたいで持ち歩く想定)。 */
public final class Item {
    public static final int UNLIMITED = -1;

    public final long id;
    public final String name;
    public final long price;
    /** 残り在庫。{@link #UNLIMITED} なら数えない(受注生産・DLカードなど)。 */
    public final int stock;
    /** ボタンの色(0〜{@link #COLOR_COUNT}-1) */
    public final int color;
    public static final int COLOR_COUNT = 6;

    public Item(long id, String name, long price, int stock, int color) {
        if (name == null || name.trim().isEmpty()) throw new IllegalArgumentException("name");
        if (price < 0) throw new IllegalArgumentException("price");
        if (stock < UNLIMITED) throw new IllegalArgumentException("stock");
        this.id = id;
        this.name = name.trim();
        this.price = price;
        this.stock = stock;
        this.color = Math.floorMod(color, COLOR_COUNT);
    }

    public boolean tracksStock() { return stock != UNLIMITED; }

    public Item withStock(int newStock) { return new Item(id, name, price, Math.max(newStock, tracksStock() ? 0 : UNLIMITED), color); }
}
