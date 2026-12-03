package com.shotaarakawa.tempolog.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.shotaarakawa.tempolog.core.PracticeSession;

import java.util.ArrayList;
import java.util.List;

/** 練習記録の保存先(端末内 SQLite。サーバー不要=運用コスト0)。 */
public final class PracticeDb extends SQLiteOpenHelper {

    private static final String NAME = "tempolog.db";
    private static final int VERSION = 1;

    public PracticeDb(Context ctx) {
        super(ctx.getApplicationContext(), NAME, null, VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE sessions (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "start_ms INTEGER NOT NULL," +
                "duration_sec INTEGER NOT NULL," +
                "bpm INTEGER NOT NULL DEFAULT 0," +
                "item TEXT NOT NULL DEFAULT '')");
        db.execSQL("CREATE INDEX idx_sessions_start ON sessions(start_ms)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        // v1 のみ。スキーマ変更時はここに ALTER TABLE を追加(記録は消さない)。
    }

    public long insert(PracticeSession s) {
        ContentValues v = new ContentValues();
        v.put("start_ms", s.startEpochMs);
        v.put("duration_sec", s.durationSec);
        v.put("bpm", s.bpm);
        v.put("item", s.item);
        return getWritableDatabase().insert("sessions", null, v);
    }

    public void delete(long id) {
        getWritableDatabase().delete("sessions", "id = ?", new String[]{String.valueOf(id)});
    }

    /** 新しい順の全記録。 */
    public List<PracticeSession> all() {
        List<PracticeSession> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, start_ms, duration_sec, bpm, item FROM sessions ORDER BY start_ms DESC", null)) {
            while (c.moveToNext()) {
                out.add(new PracticeSession(c.getLong(0), c.getLong(1), c.getInt(2), c.getInt(3), c.getString(4)));
            }
        }
        return out;
    }

    /** 入力候補用: 最近使った練習項目。 */
    public List<String> recentItems(int limit) {
        List<String> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT item FROM sessions WHERE item <> '' GROUP BY item ORDER BY MAX(start_ms) DESC LIMIT ?",
                new String[]{String.valueOf(limit)})) {
            while (c.moveToNext()) out.add(c.getString(0));
        }
        return out;
    }
}
