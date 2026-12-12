package com.shotaarakawa.merchregi.core;

import static org.junit.Assert.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import org.junit.Test;

public class SummaryCsvTest {
    static final TimeZone JST = TimeZone.getTimeZone("Asia/Tokyo");
    // 2026-12-13 19:05 JST
    static final long T0 = 1797156300000L;

    static Sale sale(long id, long time, Sale.Method m, long discount, boolean voided, Sale.Line... lines) {
        long sub = 0; for (Sale.Line l : lines) sub += l.amount();
        return new Sale(id, 1, time, m, Arrays.asList(lines), discount, sub - discount, voided);
    }

    static List<Sale> sample() {
        List<Sale> ss = new ArrayList<>();
        ss.add(sale(1, T0, Sale.Method.CASH, 0, false, new Sale.Line(1, "Tシャツ", 3000, 1), new Sale.Line(2, "CD", 1500, 2)));
        ss.add(sale(2, T0 + 60_000, Sale.Method.CASHLESS, 500, false, new Sale.Line(1, "Tシャツ", 3000, 1), new Sale.Line(3, "缶バッジ", 300, 1)));
        ss.add(sale(3, T0 + 3_600_000, Sale.Method.CASH, 0, true, new Sale.Line(2, "CD", 1500, 5)));      // 取消
        ss.add(sale(4, T0 + 3_700_000, Sale.Method.CASH, 0, false, new Sale.Line(1, "Tシャツ", 2500, 1))); // 途中で値下げ
        return ss;
    }

    @Test public void summarizesExcludingVoided() {
        Summary s = Summary.of(sample(), JST);
        assertEquals(3, s.saleCount);
        assertEquals(1, s.voidedCount);
        assertEquals(6000 + 2800 + 2500, s.total);
        assertEquals(6000 + 2500, s.cash);
        assertEquals(2800, s.cashless);
        assertEquals(500, s.discount);
        assertEquals(6, s.itemCount);
        assertEquals(Math.round(11300 / 3.0), s.average());
        // 売上順: Tシャツ¥3000×2=6000, CD×2=3000, Tシャツ¥2500×1, 缶バッジ
        assertEquals("Tシャツ", s.items.get(0).name);
        assertEquals(6000, s.items.get(0).amount);
        assertEquals("CD", s.items.get(1).name);
        assertEquals(2, s.items.get(1).qty);
        assertEquals(2500, s.items.get(2).amount);
        assertEquals(4, s.items.size());
        assertEquals(2, s.salesByHour[19]);
        assertEquals(1, s.salesByHour[20]);
        assertEquals(19, s.peakHour());
        // 品目別の合計 − 値引き = 総売上
        long sum = 0; for (Summary.ItemRow r : s.items) sum += r.amount;
        assertEquals(s.total, sum - s.discount);
    }

    @Test public void emptySummary() {
        Summary s = Summary.of(new ArrayList<>(), JST);
        assertEquals(0, s.total);
        assertEquals(0, s.average());
        assertEquals(-1, s.peakHour());
    }

    @Test public void escapesCells() {
        assertEquals("plain", Csv.escape("plain"));
        assertEquals("\"a,b\"", Csv.escape("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", Csv.escape("say \"hi\""));
        assertEquals("\"two\nlines\"", Csv.escape("two\nlines"));
        assertEquals("'=SUM(A1)", Csv.escape("=SUM(A1)"));
        assertEquals("'@cmd", Csv.escape("@cmd"));
        assertEquals("-500", Csv.escape("-500"));
        assertEquals("", Csv.escape(null));
    }

    @Test public void salesCsvHasBomHeaderAndRows() {
        Map<Long, EventInfo> ev = new HashMap<>();
        ev.put(1L, new EventInfo(1, "下北沢ワンマン", "2026-12-13"));
        String csv = Csv.sales(sample(), ev, JST);
        assertTrue(csv.startsWith(Csv.BOM + "日時,イベント,会計番号"));
        String[] rows = csv.substring(1).split("\r\n");
        assertEquals(1 + 2 + 2 + 1 + 1, rows.length);
        assertEquals("2026-12-13 19:05:00,2026-12-13 下北沢ワンマン,1,現金,Tシャツ,3000,1,3000,0,6000,", rows[1]);
        assertEquals("2026-12-13 19:05:00,2026-12-13 下北沢ワンマン,1,現金,CD,1500,2,3000,,,", rows[2]);
        assertTrue(rows[3].contains(",キャッシュレス,Tシャツ,3000,1,3000,500,2800,"));
        assertTrue(rows[5].endsWith(",取消"));
    }

    @Test public void summaryCsvAndShareText() {
        Summary s = Summary.of(sample(), JST);
        String csv = Csv.summary(s, "2026-12-13 下北沢ワンマン");
        assertTrue(csv.contains("\r\n合計,6,11300\r\n"));
        assertTrue(csv.contains("\r\nうちキャッシュレス,,2800\r\n"));
        assertTrue(csv.contains("\r\n値引き,,-500\r\n"));
        String t = Csv.shareText(s, "下北沢ワンマン", Arrays.asList("Tシャツ(残1)"));
        assertTrue(t.startsWith("【物販売上】下北沢ワンマン\n合計 ¥11,300(3会計・6点)"));
        assertTrue(t.contains("・CD ×2 ¥3,000"));
        assertTrue(t.endsWith("残りわずか: Tシャツ(残1)"));
    }
}
