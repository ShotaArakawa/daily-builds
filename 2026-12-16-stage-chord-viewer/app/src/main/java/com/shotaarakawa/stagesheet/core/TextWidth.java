package com.shotaarakawa.stagesheet.core;

/** 等幅エディタでの表示幅(全角=2、半角=1)。「コード行+歌詞行」のテキストを位置合わせするのに使う。 */
public final class TextWidth {
    private TextWidth() {}

    public static int of(int cp) {
        if (cp == '\t') return 4;
        if (cp < 0x20) return 0;
        if ((cp >= 0x1100 && cp <= 0x115F)
                || (cp >= 0x2E80 && cp <= 0xA4CF && cp != 0x303F)
                || (cp >= 0xAC00 && cp <= 0xD7A3)
                || (cp >= 0xF900 && cp <= 0xFAFF)
                || (cp >= 0xFE30 && cp <= 0xFE4F)
                || (cp >= 0xFF00 && cp <= 0xFF60)
                || (cp >= 0xFFE0 && cp <= 0xFFE6)
                || (cp >= 0x1F300 && cp <= 0x1FAFF)
                || (cp >= 0x20000 && cp <= 0x3FFFD)) return 2;
        return 1;
    }

    public static int of(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            w += of(cp);
            i += Character.charCount(cp);
        }
        return w;
    }

    /**
     * 表示幅 col の位置にあたる文字の添字。全角文字の途中にあたるときはその文字の前。
     * 文字列より右なら -1。
     */
    public static int indexAtColumn(String s, int col) {
        int w = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            int cw = of(cp);
            if (w + cw > col) return i;
            w += cw;
            i += Character.charCount(cp);
        }
        return -1;
    }
}
