package com.shotaarakawa.eardrill.core;

/** 出題・解答の単位(インターバル or コードの種類)。 */
public interface Item {
    /** 保存用の不変キー(例: "I:M3", "C:m7")。DB に保存するので変更しない。 */
    String key();

    /** 最低音からの半音数。先頭は必ず 0。 */
    int[] offsets();

    /** ボタン表示用の短い名前(言語別)。 */
    String label(boolean japanese);

    /** 最低音〜最高音の半音幅。 */
    default int span() {
        int[] o = offsets();
        return o[o.length - 1];
    }
}
