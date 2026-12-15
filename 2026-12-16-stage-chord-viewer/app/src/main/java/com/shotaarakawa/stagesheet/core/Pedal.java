package com.shotaarakawa.stagesheet.core;

/**
 * Bluetooth ページめくりペダル(キーボードとして接続されるもの)とキー操作。
 * 多くのペダルは PageDown/PageUp か矢印キー、一部はスペース/Enter やメディアキーを送る。
 * キーコードは android.view.KeyEvent と同じ値(core を Android 非依存に保つため定数を写している)。
 */
public final class Pedal {
    private Pedal() {}

    public static final int KEYCODE_DPAD_UP = 19;
    public static final int KEYCODE_DPAD_DOWN = 20;
    public static final int KEYCODE_DPAD_LEFT = 21;
    public static final int KEYCODE_DPAD_RIGHT = 22;
    public static final int KEYCODE_VOLUME_UP = 24;
    public static final int KEYCODE_VOLUME_DOWN = 25;
    public static final int KEYCODE_SPACE = 62;
    public static final int KEYCODE_ENTER = 66;
    public static final int KEYCODE_MEDIA_PLAY_PAUSE = 85;
    public static final int KEYCODE_MEDIA_NEXT = 87;
    public static final int KEYCODE_MEDIA_PREVIOUS = 88;
    public static final int KEYCODE_PAGE_UP = 92;
    public static final int KEYCODE_PAGE_DOWN = 93;
    public static final int KEYCODE_MEDIA_PLAY = 126;
    public static final int KEYCODE_MEDIA_PAUSE = 127;

    public enum Action { NEXT_PAGE, PREV_PAGE, TOGGLE_SCROLL, NEXT_SONG, PREV_SONG, NONE }

    /** volumeKeys: 音量ボタンでもめくる(設定で ON のときだけ。OFF なら音量操作のまま) */
    public static Action forKey(int keyCode, boolean volumeKeys) {
        switch (keyCode) {
            case KEYCODE_PAGE_DOWN: case KEYCODE_DPAD_DOWN: case KEYCODE_DPAD_RIGHT: case KEYCODE_SPACE: case KEYCODE_ENTER:
                return Action.NEXT_PAGE;
            case KEYCODE_PAGE_UP: case KEYCODE_DPAD_UP: case KEYCODE_DPAD_LEFT:
                return Action.PREV_PAGE;
            case KEYCODE_MEDIA_PLAY_PAUSE: case KEYCODE_MEDIA_PLAY: case KEYCODE_MEDIA_PAUSE:
                return Action.TOGGLE_SCROLL;
            case KEYCODE_MEDIA_NEXT: return Action.NEXT_SONG;
            case KEYCODE_MEDIA_PREVIOUS: return Action.PREV_SONG;
            case KEYCODE_VOLUME_DOWN: return volumeKeys ? Action.NEXT_PAGE : Action.NONE;
            case KEYCODE_VOLUME_UP: return volumeKeys ? Action.PREV_PAGE : Action.NONE;
            default: return Action.NONE;
        }
    }

    /** 1ページの送り量: 画面の高さから少し重ね(overlap 割合)て、前のページの最後の行が残るように */
    public static int pageStep(int viewportPx, float overlap) {
        return Math.max(1, Math.round(viewportPx * (1f - Math.max(0f, Math.min(0.5f, overlap)))));
    }

    public static int maxScroll(int viewportPx, int contentPx) {
        return Math.max(0, contentPx - viewportPx);
    }

    /** ページ送り後のスクロール位置(0〜最大でクランプ) */
    public static int pageTarget(int scrollY, int viewportPx, int contentPx, boolean forward, float overlap) {
        int step = pageStep(viewportPx, overlap);
        int y = forward ? scrollY + step : scrollY - step;
        return Math.max(0, Math.min(maxScroll(viewportPx, contentPx), y));
    }

    /** 最後まで表示しきっているか(もう一度「次」で次の曲へ) */
    public static boolean atEnd(int scrollY, int viewportPx, int contentPx) {
        return scrollY >= maxScroll(viewportPx, contentPx) - 2;
    }
}
