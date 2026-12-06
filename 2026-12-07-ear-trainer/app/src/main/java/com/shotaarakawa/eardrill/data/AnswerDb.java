package com.shotaarakawa.eardrill.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.shotaarakawa.eardrill.core.AnswerRecord;

import java.util.ArrayList;
import java.util.List;

/** 解答記録(端末内 SQLite、サーバー不要)。 */
public final class AnswerDb extends SQLiteOpenHelper {
    private static final String NAME = "eardrill.db";
    private static final int VERSION = 1;

    public AnswerDb(Context context) {
        super(context.getApplicationContext(), NAME, null, VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE answers ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "ts INTEGER NOT NULL,"
                + "day INTEGER NOT NULL,"
                + "course TEXT NOT NULL,"
                + "item TEXT NOT NULL,"
                + "correct INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX answers_day ON answers(day)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // v1 のみ
    }

    public void insert(long timestampMillis, AnswerRecord r) {
        ContentValues v = new ContentValues();
        v.put("ts", timestampMillis);
        v.put("day", r.epochDay);
        v.put("course", r.courseId);
        v.put("item", r.itemKey);
        v.put("correct", r.correct ? 1 : 0);
        getWritableDatabase().insert("answers", null, v);
    }

    public List<AnswerRecord> loadAll() {
        List<AnswerRecord> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT day, course, item, correct FROM answers ORDER BY _id", null)) {
            while (c.moveToNext()) {
                out.add(new AnswerRecord(c.getLong(0), c.getString(1), c.getString(2), c.getInt(3) != 0));
            }
        }
        return out;
    }
}
