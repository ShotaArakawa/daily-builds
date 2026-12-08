import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { GUIDES } from '../src/data/guides';
import { fitRows } from '../src/image';
import { saveSetlist, listSaved, repertoire, removeSaved, saveDraft, loadDraft } from '../src/library';
import { buildPrintSheet, printScale } from '../src/print';
import { checkChar, isValidKey } from '../src/pro';
import {
  type Setlist,
  checkWarnings,
  clockAt,
  computeTimeline,
  emptySetlist,
  formatDuration,
  makeItem,
  parseClock,
  parseDuration,
  sampleSetlist,
  toChapters,
  toText,
} from '../src/setlist';
import { decodeSetlist, encodeSetlist } from '../src/state';

const base = (): Setlist => ({
  ...emptySetlist(),
  title: 'テストライブ',
  artist: 'バンド',
  venue: '渋谷',
  date: '2026-12-24',
  start: '19:30',
  target: 15,
  items: [
    makeItem('song', 'A', 240, 'Key=E'),
    makeItem('mc', '挨拶', 60),
    makeItem('song', 'B', 200),
    makeItem('change', '', 30),
    makeItem('song', 'C', 300),
    makeItem('encore'),
    makeItem('song', 'D', 180),
  ],
});

describe('parseDuration', () => {
  it.each([
    ['4:30', 270],
    ['4', 240],
    ['4.5', 270],
    ['90s', 90],
    ['90秒', 90],
    ['3分', 180],
    ['４：０５', 245],
    ['1:02:03', 3723],
    ['', 0],
    ['0:59', 59],
  ])('%s → %d', (input, sec) => expect(parseDuration(input)).toBe(sec));
  it.each(['abc', '4:75', '-1', '1:2:3'])('%s は読めない', (input) => expect(parseDuration(input)).toBeNull());
});

describe('formatDuration / clock', () => {
  it('分秒と時間', () => {
    expect(formatDuration(0)).toBe('0:00');
    expect(formatDuration(65)).toBe('1:05');
    expect(formatDuration(3723)).toBe('1:02:03');
    expect(formatDuration(-5)).toBe('0:00');
  });
  it('時刻の読み取りと加算(日付またぎ)', () => {
    expect(parseClock('19:30')).toBe(1170);
    expect(parseClock('25:00')).toBe(1500);
    expect(parseClock('7:5')).toBeNull();
    expect(parseClock('')).toBeNull();
    expect(clockAt(1170, 59)).toBe('19:30');
    expect(clockAt(1170, 1800)).toBe('20:00');
    expect(clockAt(23 * 60 + 50, 1200)).toBe('00:10');
  });
});

describe('computeTimeline', () => {
  it('曲番号・開始位置・合計・持ち時間の差', () => {
    const tl = computeTimeline(base());
    expect(tl.rows.map((r) => r.no)).toEqual(['M1', '', 'M2', '', 'M3', '', 'EN1']);
    expect(tl.rows.map((r) => r.at)).toEqual([0, 240, 300, 500, 530, 830, 830]);
    expect(tl.rows[2].clock).toBe('19:35');
    expect(tl.totalSec).toBe(1010);
    expect(tl.songCount).toBe(4);
    expect(tl.songSec).toBe(920);
    expect(tl.talkSec).toBe(90);
    expect(tl.diffSec).toBe(1010 - 900);
    expect(tl.endClock).toBe('19:46');
  });
  it('開演時刻・持ち時間なし', () => {
    const sl = { ...base(), start: '', target: 0 };
    const tl = computeTimeline(sl);
    expect(tl.rows[0].clock).toBe('');
    expect(tl.diffSec).toBeNull();
    expect(tl.endClock).toBe('');
  });
  it('サンプルは30分枠に収まる', () => {
    const tl = computeTimeline(sampleSetlist());
    expect(tl.diffSec).not.toBeNull();
    expect(tl.diffSec!).toBeLessThanOrEqual(0);
  });
});

describe('テキスト・チャプター', () => {
  it('SNS 用テキスト', () => {
    expect(toText(base())).toBe('テストライブ\n2026/12/24 渋谷\nバンド\n\nM1. A\nM2. B\nM3. C\n-- ENCORE --\nEN1. D');
    const t = toText(base(), { mc: true, memo: true });
    expect(t).toContain('M1. A (Key=E)');
    expect(t).toContain('  MC:挨拶');
    expect(t).toContain('  転換');
  });
  it('YouTube チャプターは 0:00 から始まる', () => {
    expect(toChapters(base())).toBe('0:00 M1. A\n5:00 M2. B\n8:50 M3. C\n13:50 EN1. D');
    const off = toChapters(base(), { offsetSec: 200 }).split('\n');
    expect(off[0]).toBe('0:00 オープニング');
    expect(off[1]).toBe('3:20 M1. A');
    expect(toChapters(base(), { mc: true })).toContain('4:00 MC:挨拶');
    expect(toChapters(emptySetlist())).toBe('');
  });
});

describe('警告', () => {
  it('オーバー・重複・長さ未入力', () => {
    const sl = base();
    sl.items.push(makeItem('song', 'A', 0));
    const w = checkWarnings(sl);
    expect(w.some((x) => x.includes('オーバー'))).toBe(true);
    expect(w.some((x) => x.includes('同じ曲') && x.includes('A'))).toBe(true);
    expect(w.some((x) => x.includes('未入力の曲が 1 曲'))).toBe(true);
    expect(checkWarnings({ ...base(), target: 60 })).toEqual([]);
  });
});

describe('共有URL', () => {
  it('往復で同じ内容(日本語・絵文字も)', () => {
    const sl = base();
    sl.items[0].title = '夜明けのうた 🌅';
    const back = decodeSetlist('#' + encodeSetlist(sl))!;
    expect(back).not.toBeNull();
    const strip = (s: Setlist) => ({ ...s, items: s.items.map(({ id: _id, ...r }) => r) });
    expect(strip(back)).toEqual(strip(sl));
  });
  it('壊れた入力は null', () => {
    expect(decodeSetlist('')).toBeNull();
    expect(decodeSetlist('#s1.!!!')).toBeNull();
    expect(decodeSetlist('#s1.' + btoa('{"v":2}'))).toBeNull();
    expect(decodeSetlist('#abc')).toBeNull();
  });
  it('不正な値は丸める', () => {
    const json = JSON.stringify({ v: 1, d: 'x', s: '99:99:99', g: -5, i: [[9, 123, 'x'], [0, 'ok', 99999999]] });
    const sl = decodeSetlist('#s1.' + btoa(json))!;
    expect(sl.date).toBe('');
    expect(sl.start).toBe('');
    expect(sl.target).toBe(0);
    expect(sl.items[0].kind).toBe('encore');
    expect(sl.items[0].title).toBe('');
    expect(sl.items[1].sec).toBe(4 * 3600);
  });
});

function memoryKV() {
  const m = new Map<string, string>();
  return { getItem: (k: string) => m.get(k) ?? null, setItem: (k: string, v: string) => void m.set(k, v) };
}

describe('保存', () => {
  it('上限・上書き・削除・持ち曲リスト・下書き', () => {
    const kv = memoryKV();
    expect(saveSetlist('a', base(), 2, kv)).toBe('ok');
    expect(saveSetlist('b', sampleSetlist(), 2, kv)).toBe('ok');
    expect(saveSetlist('c', base(), 2, kv)).toBe('limit');
    expect(saveSetlist('a', { ...base(), title: '更新' }, 2, kv)).toBe('ok');
    expect(listSaved(kv)).toHaveLength(2);
    expect(listSaved(kv).find((s) => s.id === 'a')!.data.title).toBe('更新');
    const rep = repertoire(kv);
    expect(rep.find((s) => s.title === 'A')).toEqual({ title: 'A', sec: 240, memo: 'Key=E' });
    expect(new Set(rep.map((s) => s.title)).size).toBe(rep.length);
    removeSaved('a', kv);
    expect(listSaved(kv).map((s) => s.id)).toEqual(['b']);
    saveDraft('x', base(), kv);
    expect(loadDraft(kv)!.data.title).toBe('テストライブ');
  });
  it('壊れたデータでも落ちない', () => {
    const kv = memoryKV();
    kv.setItem('setori.library', '{oops');
    kv.setItem('setori.draft', '"str"');
    expect(listSaved(kv)).toEqual([]);
    expect(loadDraft(kv)).toBeNull();
  });
});

describe('足元セトリ・画像レイアウト', () => {
  it('行が少ないほど大きく、上限あり', () => {
    expect(printScale([1, 1], 100, 30)).toBe(30);
    expect(printScale([1, 1, 1, 1, 1, 1, 1, 1, 1, 1], 260, 34)).toBe(26);
    expect(printScale([], 100, 30)).toBe(30);
    expect(fitRows(5, 800).lineH).toBe(84);
    expect(fitRows(20, 800).lineH).toBe(40);
    expect(fitRows(200, 800).font).toBe(18);
  });
  it('印刷用 HTML: エスケープ・MC の出し分け・メモ', () => {
    const sl = base();
    sl.items[0].title = '<script>';
    const html = buildPrintSheet(sl, { memo: true, mc: false, time: true }, 'print');
    expect(html).toContain('&lt;script&gt;');
    expect(html).not.toContain('挨拶');
    expect(html).toContain('Key=E');
    expect(html).toContain('19:30');
    expect(html).toContain('mm');
    const pv = buildPrintSheet(sl, { memo: false, mc: true, time: false }, 'preview');
    expect(pv).toContain('MC 挨拶');
    expect(pv).not.toContain('Key=E');
    expect(pv).toContain('cqh');
  });
});

describe('Pro キー', () => {
  it('チェック文字の検証', () => {
    const body = 'ABCDEFGHJKL';
    const key = `ST-ABCD-EFGH-JKL${checkChar(body)}`;
    expect(isValidKey(key)).toBe(true);
    expect(isValidKey(key.toLowerCase())).toBe(true);
    expect(isValidKey(key.replace('ST-', 'CR-'))).toBe(false);
    expect(isValidKey('ST-ABCD-EFGH-JKLM'.replace(/.$/, checkChar(body) === 'A' ? 'B' : 'A'))).toBe(false);
  });
});

describe('sitemap', () => {
  it('public/sitemap.xml にトップ・ガイド全ページが載っている', () => {
    const xml = readFileSync(new URL('../public/sitemap.xml', import.meta.url), 'utf8');
    for (const p of ['/', '/guide/', ...GUIDES.map((g) => `/guide/${g.slug}/`)]) {
      expect(xml).toContain(`<loc>https://setori.pages.dev${p}</loc>`);
    }
  });
});
