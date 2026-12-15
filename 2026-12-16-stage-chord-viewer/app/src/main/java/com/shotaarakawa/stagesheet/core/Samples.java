package com.shotaarakawa.stagesheet.core;

/** 初回起動時に入れる見本の曲(歌詞はこのアプリ用に書いたオリジナル)。 */
public final class Samples {
    private Samples() {}

    public static final String CHORDPRO =
            "{title: 見本の曲(ChordPro 形式)}\n"
            + "{artist: ステージ譜}\n"
            + "{key: G}\n"
            + "{tempo: 92}\n"
            + "{duration: 2:40}\n"
            + "{comment: [コード]歌詞 の形で書くと、コードが歌詞の真上に出ます}\n"
            + "\n"
            + "【Aメロ】\n"
            + "[G]窓をあけたら [D]朝の匂い\n"
            + "[Em]まだ眠そうな [C]ギターを抱いて\n"
            + "[G]昨日のメモを [D]ひらいたまま\n"
            + "[C]ひとつ深く [D]息を吸う\n"
            + "\n"
            + "{soc}\n"
            + "[G]歌えば [D/F#]今日が [Em]始まる\n"
            + "[C]小さな [G]部屋から [D]遠くまで\n"
            + "[G]届けよ [D/F#]この声 [Em]ゆっくり\n"
            + "[C]明日の [D]ほうへ [G]\n"
            + "{eoc}\n"
            + "\n"
            + "{comment: 間奏 [G] [D] [Em] [C] ×2}\n"
            + "{chorus}\n";

    public static final String PLAIN =
            "見本の曲(コード行+歌詞行)\n"
            + "\n"
            + "Aメロ\n"
            + "C           G\n"
            + "ネットからコピーした\n"
            + "Am          F\n"
            + "コード譜もそのまま貼れる\n"
            + "\n"
            + "サビ\n"
            + "F     G     C   Am\n"
            + "ペダルで めくって\n"
            + "F     G      C\n"
            + "最後の 行まで\n";
}
