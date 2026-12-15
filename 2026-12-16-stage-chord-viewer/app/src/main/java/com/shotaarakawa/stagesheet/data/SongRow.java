package com.shotaarakawa.stagesheet.data;

/** 保存している1曲(本文は ChordPro/テキストのまま。ステージでの表示設定も曲ごとに持つ)。 */
public final class SongRow {
    public long id;
    public String title = "";
    public String artist = "";
    public String body = "";
    /** 移調(半音) */
    public int transpose;
    /** ステージでつけるカポ。-1 = 譜面の {capo:} のまま */
    public int capo = -1;
    /** 歌詞の文字サイズ(sp) */
    public int fontSp = 26;
    /** 自動スクロールの倍率 */
    public float speed = 1f;
}
