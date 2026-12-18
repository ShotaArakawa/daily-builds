package com.shotaarakawa.mimicopi.core;

/**
 * A-B ループの状態。A だけ・B だけの途中状態も持てる(A を押してから B を押す操作のため)。
 * 不変オブジェクト。位置はすべてミリ秒。
 */
public final class Loop {
    /** これより短い区間はループにしない(誤タップで B を A の直後に打ったとき用) */
    public static final long MIN_LENGTH_MS = 300;
    /** 微調整ボタン 1 回分 */
    public static final long NUDGE_MS = 100;

    public static final long UNSET = -1;
    public static final Loop NONE = new Loop(UNSET, UNSET, false);

    public final long a;
    public final long b;
    public final boolean enabled;

    public Loop(long a, long b, boolean enabled) {
        this.a = a;
        this.b = b;
        this.enabled = enabled && a >= 0 && b >= 0;
    }

    public boolean hasA() { return a >= 0; }
    public boolean hasB() { return b >= 0; }
    public boolean isComplete() { return hasA() && hasB(); }
    public long length() { return isComplete() ? b - a : 0; }

    /**
     * A ボタン。B より後ろに打ったら B は消す(区間をやり直す操作として自然なので)。
     */
    public Loop setA(long pos) {
        long p = Math.max(0, pos);
        if (hasB() && p > b - MIN_LENGTH_MS) return new Loop(p, UNSET, false);
        return new Loop(p, b, hasB());
    }

    /**
     * B ボタン。A がなければ曲頭を A にする。A より前・近すぎるときは変更しない(null)。
     * B を打つとループ ON になる。
     */
    public Loop setB(long pos, long duration) {
        long p = clampToDuration(pos, duration);
        long start = hasA() ? a : 0;
        if (p - start < MIN_LENGTH_MS) return null;
        return new Loop(start, p, true);
    }

    /** ワンタップで「A を打つ → B を打つ → 解除」を順に回す(ボタン 1 つで操作したい人向け)。 */
    public Loop cycle(long pos, long duration) {
        if (!hasA() || isComplete()) {
            if (isComplete()) return NONE;
            return setA(pos);
        }
        Loop withB = setB(pos, duration);
        return withB == null ? this : withB;
    }

    public Loop toggle() {
        if (!isComplete()) return this;
        return new Loop(a, b, !enabled);
    }

    /** A を前後に動かす。B を越えない(最短長を保つ)。 */
    public Loop nudgeA(long deltaMs) {
        if (!hasA()) return this;
        long na = Math.max(0, a + deltaMs);
        if (hasB()) na = Math.min(na, b - MIN_LENGTH_MS);
        return new Loop(na, b, enabled);
    }

    /** B を前後に動かす。A より前に来ない・曲の長さを越えない。 */
    public Loop nudgeB(long deltaMs, long duration) {
        if (!hasB()) return this;
        long nb = clampToDuration(b + deltaMs, duration);
        if (hasA()) nb = Math.max(nb, a + MIN_LENGTH_MS);
        return new Loop(a, nb, enabled);
    }

    /** 今の位置で A に戻すべきか(ループ ON で B を越えた)。 */
    public boolean shouldJump(long pos) {
        return enabled && pos >= b;
    }

    /** 区間の外から再生を始めた/シークしたとき、区間の頭へ寄せるか。B より後ろなら A へ。 */
    public long clampStart(long pos) {
        if (!enabled) return pos;
        if (pos >= b || pos < a) return a;
        return pos;
    }

    private static long clampToDuration(long pos, long duration) {
        long p = Math.max(0, pos);
        if (duration > 0) p = Math.min(p, duration);
        return p;
    }

    @Override public boolean equals(Object o) {
        if (!(o instanceof Loop)) return false;
        Loop l = (Loop) o;
        return l.a == a && l.b == b && l.enabled == enabled;
    }

    @Override public int hashCode() { return (int) (a * 31 + b) * 2 + (enabled ? 1 : 0); }

    @Override public String toString() { return "Loop[" + a + "-" + b + (enabled ? " on" : " off") + "]"; }
}
