package com.shotaarakawa.stagesheet.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** 曲とセトリを端末内の SQLite に保存する(通信なし)。 */
public final class Db extends SQLiteOpenHelper {
    public static final String NAME = "stagesheet.db";
    private static final int VERSION = 1;
    private static Db instance;

    public static synchronized Db get(Context c) {
        if (instance == null) instance = new Db(c.getApplicationContext());
        return instance;
    }

    private Db(Context c) { super(c, NAME, null, VERSION); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE songs(_id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, artist TEXT NOT NULL,"
                + " body TEXT NOT NULL, transpose INTEGER NOT NULL DEFAULT 0, capo INTEGER NOT NULL DEFAULT -1,"
                + " font INTEGER NOT NULL DEFAULT 26, speed REAL NOT NULL DEFAULT 1, updated INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE setlists(_id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL)");
        db.execSQL("CREATE TABLE setlist_songs(setlist_id INTEGER NOT NULL, song_id INTEGER NOT NULL, pos INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX setlist_songs_list ON setlist_songs(setlist_id, pos)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldV, int newV) { /* v1 のみ */ }

    // ---- 曲 ----

    private static final String COLS = "_id,title,artist,body,transpose,capo,font,speed";

    private static SongRow row(Cursor c) {
        SongRow r = new SongRow();
        r.id = c.getLong(0);
        r.title = c.getString(1);
        r.artist = c.getString(2);
        r.body = c.getString(3);
        r.transpose = c.getInt(4);
        r.capo = c.getInt(5);
        r.fontSp = c.getInt(6);
        r.speed = c.getFloat(7);
        return r;
    }

    /** 全曲(タイトル順) */
    public List<SongRow> songs() {
        List<SongRow> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT " + COLS + " FROM songs ORDER BY title COLLATE NOCASE, _id", null)) {
            while (c.moveToNext()) out.add(row(c));
        }
        return out;
    }

    public int songCount() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM songs", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    public SongRow song(long id) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT " + COLS + " FROM songs WHERE _id=?", new String[]{Long.toString(id)})) {
            return c.moveToFirst() ? row(c) : null;
        }
    }

    public long saveSong(SongRow s) {
        ContentValues v = new ContentValues();
        v.put("title", s.title);
        v.put("artist", s.artist);
        v.put("body", s.body);
        v.put("transpose", s.transpose);
        v.put("capo", s.capo);
        v.put("font", s.fontSp);
        v.put("speed", s.speed);
        v.put("updated", System.currentTimeMillis());
        SQLiteDatabase db = getWritableDatabase();
        if (s.id > 0) {
            db.update("songs", v, "_id=?", new String[]{Long.toString(s.id)});
            return s.id;
        }
        s.id = db.insert("songs", null, v);
        return s.id;
    }

    /** ステージ画面で変えた移調・カポ・文字サイズ・速さだけを保存 */
    public void saveStage(SongRow s) {
        ContentValues v = new ContentValues();
        v.put("transpose", s.transpose);
        v.put("capo", s.capo);
        v.put("font", s.fontSp);
        v.put("speed", s.speed);
        getWritableDatabase().update("songs", v, "_id=?", new String[]{Long.toString(s.id)});
    }

    public void deleteSong(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("setlist_songs", "song_id=?", new String[]{Long.toString(id)});
            db.delete("songs", "_id=?", new String[]{Long.toString(id)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // ---- セトリ ----

    public static final class SetlistInfo {
        public final long id;
        public final String name;
        public final int count;
        SetlistInfo(long id, String name, int count) { this.id = id; this.name = name; this.count = count; }
    }

    public List<SetlistInfo> setlists() {
        List<SetlistInfo> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT s._id, s.name, (SELECT COUNT(*) FROM setlist_songs x WHERE x.setlist_id=s._id) FROM setlists s ORDER BY s._id", null)) {
            while (c.moveToNext()) out.add(new SetlistInfo(c.getLong(0), c.getString(1), c.getInt(2)));
        }
        return out;
    }

    public long createSetlist(String name) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        return getWritableDatabase().insert("setlists", null, v);
    }

    public void renameSetlist(long id, String name) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        getWritableDatabase().update("setlists", v, "_id=?", new String[]{Long.toString(id)});
    }

    public void deleteSetlist(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("setlist_songs", "setlist_id=?", new String[]{Long.toString(id)});
            db.delete("setlists", "_id=?", new String[]{Long.toString(id)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** セトリの曲(順番どおり。同じ曲を2回入れても良い) */
    public List<SongRow> setlistSongs(long setlistId) {
        List<SongRow> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT s._id,s.title,s.artist,s.body,s.transpose,s.capo,s.font,s.speed FROM setlist_songs x JOIN songs s ON s._id=x.song_id"
                        + " WHERE x.setlist_id=? ORDER BY x.pos", new String[]{Long.toString(setlistId)})) {
            while (c.moveToNext()) out.add(row(c));
        }
        return out;
    }

    /** セトリの中身を丸ごと置き換える */
    public void setSetlistSongs(long setlistId, List<Long> songIds) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("setlist_songs", "setlist_id=?", new String[]{Long.toString(setlistId)});
            int pos = 0;
            for (Long id : songIds) {
                ContentValues v = new ContentValues();
                v.put("setlist_id", setlistId);
                v.put("song_id", id);
                v.put("pos", pos++);
                db.insert("setlist_songs", null, v);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
}
