package com.shotaarakawa.voxrange.core;

/** X などに貼る共有文。画像カードと一緒に送る。 */
public final class ShareText {
    public static final String STORE_URL = "https://play.google.com/store/apps/details?id=com.shotaarakawa.voxrange";

    private ShareText() {}

    public static String rangeJa(int low, int high) {
        int[] s = Notes.span(low, high);
        String width = s[0] > 0
                ? (s[1] > 0 ? s[0] + "オクターブと" + s[1] + "音" : s[0] + "オクターブ")
                : s[1] + "音";
        return "私の音域は " + Notes.karaoke(low) + "〜" + Notes.karaoke(high)
                + "(" + width + ")でした🎤\n#音域チェッカー #VoxRange\n" + STORE_URL;
    }

    public static String rangeEn(int low, int high) {
        int[] s = Notes.span(low, high);
        String width = s[0] + " oct + " + s[1] + " st";
        return "My vocal range: " + Notes.scientific(low) + "–" + Notes.scientific(high)
                + " (" + width + ") 🎤\n#VocalRange #VoxRange\n" + STORE_URL;
    }
}
