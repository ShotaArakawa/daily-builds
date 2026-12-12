package com.shotaarakawa.merchregi.core;

import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** 売上の CSV 書き出し。Excel で文字化けしないよう UTF-8 BOM 付き・CRLF。 */
public final class Csv {
    private Csv() {}

    public static final String BOM = "﻿";

    /** 明細 CSV: 1行 = 会計の中の1商品 */
    public static String sales(Collection<Sale> sales, Map<Long, EventInfo> events, TimeZone tz) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        f.setTimeZone(tz);
        StringBuilder b = new StringBuilder(BOM);
        row(b, "日時", "イベント", "会計番号", "支払方法", "商品", "単価", "数量", "小計", "会計の値引き", "会計の合計", "取消");
        for (Sale s : sales) {
            EventInfo ev = events.get(s.eventId);
            for (int i = 0; i < s.lines.size(); i++) {
                Sale.Line l = s.lines.get(i);
                boolean first = i == 0;
                row(b, f.format(new Date(s.timeMillis)), ev == null ? "" : ev.label(), Long.toString(s.id),
                        s.method == Sale.Method.CASH ? "現金" : "キャッシュレス",
                        l.name, Long.toString(l.unitPrice), Integer.toString(l.qty), Long.toString(l.amount()),
                        first ? Long.toString(s.discount) : "", first ? Long.toString(s.total()) : "",
                        s.voided ? "取消" : "");
            }
        }
        return b.toString();
    }

    /** 商品別の集計 CSV(バンド内の精算・委託先への報告用) */
    public static String summary(Summary sum, String title) {
        StringBuilder b = new StringBuilder(BOM);
        row(b, title);
        row(b, "商品", "数量", "売上");
        for (Summary.ItemRow r : sum.items) row(b, r.name, Integer.toString(r.qty), Long.toString(r.amount));
        row(b, "値引き", "", Long.toString(-sum.discount));
        row(b, "合計", Integer.toString(sum.itemCount), Long.toString(sum.total));
        row(b, "うち現金", "", Long.toString(sum.cash));
        row(b, "うちキャッシュレス", "", Long.toString(sum.cashless));
        row(b, "会計数", Integer.toString(sum.saleCount), "");
        return b.toString();
    }

    static void row(StringBuilder b, String... cells) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) b.append(',');
            b.append(escape(cells[i]));
        }
        b.append("\r\n");
    }

    /** カンマ・改行・ダブルクォートを含むときは "" で囲む。先頭が = + - @ のときは数式にならないよう ' を付ける。 */
    public static String escape(String v) {
        if (v == null) return "";
        String s = v;
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0 && !isNumber(s)) s = "'" + s;
        if (s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) {
            return '"' + s.replace("\"", "\"\"") + '"';
        }
        return s;
    }

    private static boolean isNumber(String s) { return s.matches("-?\\d+"); }

    /** 共有用の短い文(LINE でメンバーに送る想定) */
    public static String shareText(Summary sum, String title, List<String> lowStock) {
        StringBuilder b = new StringBuilder();
        b.append("【物販売上】").append(title).append('\n');
        b.append("合計 ").append(Yen.format(sum.total)).append("(").append(sum.saleCount).append("会計・").append(sum.itemCount).append("点)\n");
        b.append("現金 ").append(Yen.format(sum.cash)).append(" / キャッシュレス ").append(Yen.format(sum.cashless)).append('\n');
        for (Summary.ItemRow r : sum.items) b.append("・").append(r.name).append(" ×").append(r.qty).append(" ").append(Yen.format(r.amount)).append('\n');
        if (sum.discount > 0) b.append("値引き -").append(Yen.format(sum.discount)).append('\n');
        if (lowStock != null && !lowStock.isEmpty()) b.append("残りわずか: ").append(String.join("、", lowStock)).append('\n');
        return b.toString().trim();
    }
}
