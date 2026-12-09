package com.shotaarakawa.voxrange.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.shotaarakawa.voxrange.core.RangeRecord;

import java.util.ArrayList;
import java.util.List;

/** 測定結果(最低音・最高音・日時)を端末内に保存する。音声そのものは保存しない。 */
public final class RangeDb extends SQLiteOpenHelper {
    public static final String NAME = "voxrange.db";

    public RangeDb(Context context) {
        super(context, NAME, null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE ranges (_id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER NOT NULL, "
                + "low INTEGER NOT NULL, high INTEGER NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // v1 のみ
    }

    public void add(RangeRecord r) {
        ContentValues v = new ContentValues();
        v.put("ts", r.timeMillis);
        v.put("low", r.low);
        v.put("high", r.high);
        getWritableDatabase().insert("ranges", null, v);
    }

    /** 古い順。 */
    public List<RangeRecord> loadAll() {
        List<RangeRecord> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT ts, low, high FROM ranges ORDER BY ts", null)) {
            while (c.moveToNext()) list.add(new RangeRecord(c.getLong(0), c.getInt(1), c.getInt(2)));
        }
        return list;
    }

    public void deleteAll() {
        getWritableDatabase().delete("ranges", null, null);
    }
}
