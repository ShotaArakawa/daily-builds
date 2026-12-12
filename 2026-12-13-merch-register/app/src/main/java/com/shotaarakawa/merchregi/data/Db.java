package com.shotaarakawa.merchregi.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.shotaarakawa.merchregi.core.EventInfo;
import com.shotaarakawa.merchregi.core.Inventory;
import com.shotaarakawa.merchregi.core.Item;
import com.shotaarakawa.merchregi.core.Sale;

import java.util.ArrayList;
import java.util.List;

/** 商品・イベント・会計を端末内の SQLite に保存する(通信なし)。 */
public final class Db extends SQLiteOpenHelper {
    public static final String NAME = "merchregi.db";
    private static final int VERSION = 1;
    private static Db instance;

    public static synchronized Db get(Context c) {
        if (instance == null) instance = new Db(c.getApplicationContext());
        return instance;
    }

    private Db(Context c) { super(c, NAME, null, VERSION); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE items(_id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, price INTEGER NOT NULL,"
                + " stock INTEGER NOT NULL, color INTEGER NOT NULL, sort INTEGER NOT NULL, archived INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE events(_id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, date TEXT NOT NULL)");
        db.execSQL("CREATE TABLE sales(_id INTEGER PRIMARY KEY AUTOINCREMENT, event_id INTEGER NOT NULL, time INTEGER NOT NULL,"
                + " method INTEGER NOT NULL, discount INTEGER NOT NULL, received INTEGER NOT NULL, voided INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE sale_lines(sale_id INTEGER NOT NULL, item_id INTEGER NOT NULL, name TEXT NOT NULL,"
                + " price INTEGER NOT NULL, qty INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX sales_event ON sales(event_id)");
        db.execSQL("CREATE INDEX lines_sale ON sale_lines(sale_id)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldV, int newV) { /* v1 のみ */ }

    // ---- 商品 ----

    public List<Item> items() {
        List<Item> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,name,price,stock,color FROM items WHERE archived=0 ORDER BY sort,_id", null)) {
            while (c.moveToNext()) out.add(new Item(c.getLong(0), c.getString(1), c.getLong(2), c.getInt(3), c.getInt(4)));
        }
        return out;
    }

    public long saveItem(Item it) {
        ContentValues v = new ContentValues();
        v.put("name", it.name);
        v.put("price", it.price);
        v.put("stock", it.stock);
        v.put("color", it.color);
        SQLiteDatabase db = getWritableDatabase();
        if (it.id > 0) {
            db.update("items", v, "_id=?", new String[]{Long.toString(it.id)});
            return it.id;
        }
        v.put("sort", items().size());
        return db.insert("items", null, v);
    }

    /** 売上の記録は残したいので、削除は「非表示」にする。 */
    public void archiveItem(long id) {
        ContentValues v = new ContentValues();
        v.put("archived", 1);
        getWritableDatabase().update("items", v, "_id=?", new String[]{Long.toString(id)});
    }

    /** 並び順を入れ替える(上へ/下へ)。 */
    public void moveItem(long id, int dir) {
        List<Item> list = items();
        int i = -1;
        for (int k = 0; k < list.size(); k++) if (list.get(k).id == id) i = k;
        int j = i + dir;
        if (i < 0 || j < 0 || j >= list.size()) return;
        Item a = list.get(i);
        list.set(i, list.get(j));
        list.set(j, a);
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (int k = 0; k < list.size(); k++) {
                ContentValues v = new ContentValues();
                v.put("sort", k);
                db.update("items", v, "_id=?", new String[]{Long.toString(list.get(k).id)});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // ---- イベント ----

    public List<EventInfo> events() {
        List<EventInfo> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT _id,name,date FROM events ORDER BY date DESC,_id DESC", null)) {
            while (c.moveToNext()) out.add(new EventInfo(c.getLong(0), c.getString(1), c.getString(2)));
        }
        return out;
    }

    public EventInfo event(long id) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT _id,name,date FROM events WHERE _id=?", new String[]{Long.toString(id)})) {
            return c.moveToFirst() ? new EventInfo(c.getLong(0), c.getString(1), c.getString(2)) : null;
        }
    }

    public long saveEvent(EventInfo e) {
        ContentValues v = new ContentValues();
        v.put("name", e.name);
        v.put("date", e.date);
        SQLiteDatabase db = getWritableDatabase();
        if (e.id > 0) {
            db.update("events", v, "_id=?", new String[]{Long.toString(e.id)});
            return e.id;
        }
        return db.insert("events", null, v);
    }

    /** イベントの売上合計(取消を除く)。一覧表示用。 */
    public long eventTotal(long eventId) {
        long total = 0;
        for (Sale s : sales(eventId)) if (!s.voided) total += s.total();
        return total;
    }

    // ---- 会計 ----

    /** 会計を記録し、在庫を減らす(1トランザクション)。保存した会計(ID付き)を返す。 */
    public Sale recordSale(Sale s) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues v = new ContentValues();
            v.put("event_id", s.eventId);
            v.put("time", s.timeMillis);
            v.put("method", s.method.ordinal());
            v.put("discount", s.discount);
            v.put("received", s.received);
            long id = db.insert("sales", null, v);
            for (Sale.Line l : s.lines) {
                ContentValues lv = new ContentValues();
                lv.put("sale_id", id);
                lv.put("item_id", l.itemId);
                lv.put("name", l.name);
                lv.put("price", l.unitPrice);
                lv.put("qty", l.qty);
                db.insert("sale_lines", null, lv);
            }
            writeStocks(db, Inventory.sell(items(), s));
            db.setTransactionSuccessful();
            return s.withId(id);
        } finally {
            db.endTransaction();
        }
    }

    /** 会計を取り消す(記録は残して「取消」印を付け、在庫を戻す)。 */
    public void voidSale(Sale s) {
        if (s.voided) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues v = new ContentValues();
            v.put("voided", 1);
            db.update("sales", v, "_id=?", new String[]{Long.toString(s.id)});
            writeStocks(db, Inventory.restore(items(), s));
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private static void writeStocks(SQLiteDatabase db, List<Item> items) {
        for (Item it : items) {
            ContentValues v = new ContentValues();
            v.put("stock", it.stock);
            db.update("items", v, "_id=?", new String[]{Long.toString(it.id)});
        }
    }

    /** イベントの会計(新しい順)。eventId が 0 以下なら全イベント。 */
    public List<Sale> sales(long eventId) {
        List<Sale> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String where = eventId > 0 ? " WHERE event_id=" + eventId : "";
        try (Cursor c = db.rawQuery("SELECT _id,event_id,time,method,discount,received,voided FROM sales" + where
                + " ORDER BY time DESC,_id DESC", null)) {
            while (c.moveToNext()) {
                long id = c.getLong(0);
                List<Sale.Line> lines = new ArrayList<>();
                try (Cursor lc = db.rawQuery("SELECT item_id,name,price,qty FROM sale_lines WHERE sale_id=?",
                        new String[]{Long.toString(id)})) {
                    while (lc.moveToNext()) lines.add(new Sale.Line(lc.getLong(0), lc.getString(1), lc.getLong(2), lc.getInt(3)));
                }
                Sale.Method m = c.getInt(3) == 1 ? Sale.Method.CASHLESS : Sale.Method.CASH;
                out.add(new Sale(id, c.getLong(1), c.getLong(2), m, lines, c.getLong(4), c.getLong(5), c.getInt(6) != 0));
            }
        }
        return out;
    }
}
