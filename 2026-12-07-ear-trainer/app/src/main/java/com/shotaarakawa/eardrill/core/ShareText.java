package com.shotaarakawa.eardrill.core;

/** 結果の共有文(X などに投稿しやすい短文+ハッシュタグ)。 */
public final class ShareText {
    /** 公開後に Play ストアの URL に差し替える。 */
    public static final String STORE_URL = "https://play.google.com/store/apps/details?id=com.shotaarakawa.eardrill";

    private ShareText() {}

    public static String build(boolean japanese, String courseName, int correct, int total, int streak) {
        StringBuilder sb = new StringBuilder();
        if (japanese) {
            sb.append("EarDrill 音感トレーニング「").append(courseName).append("」 ")
              .append(correct).append('/').append(total).append("問正解");
            if (streak >= 2) sb.append(" 🔥").append(streak).append("日連続");
            sb.append("\n#音感トレーニング #耳コピ練習 #EarDrill\n");
        } else {
            sb.append("EarDrill ear training \"").append(courseName).append("\": ")
              .append(correct).append('/').append(total).append(" correct");
            if (streak >= 2) sb.append(" 🔥").append(streak).append("-day streak");
            sb.append("\n#eartraining #musictheory #EarDrill\n");
        }
        sb.append(STORE_URL);
        return sb.toString();
    }
}
