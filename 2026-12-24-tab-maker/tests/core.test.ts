import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import {
  FREE_MAX_MEASURES,
  INSTRUMENTS,
  advance,
  changeTuning,
  combineFret,
  deleteCol,
  insertColBefore,
  insertMeasureAfter,
  measureFill,
  newScore,
  noteCount,
  retreat,
  sampleScore,
  setDur,
  setFret,
  stringNames,
  toggleDot,
  toggleTech,
} from '../src/core/model';
import { toAscii } from '../src/core/ascii';
import { fromHash, pack, parseBody, serializeBody, shareHash, unpack } from '../src/core/share';
import { schedule, toMidi } from '../src/core/timing';
import { hitTest, packRows, renderSvg } from '../src/core/render';
import { checkChar, isValidKey } from '../src/core/license';

const root = resolve(__dirname, '..');

describe('model', () => {
  it('弦名: ギターは1弦を小文字の e にする', () => {
    expect(stringNames(INSTRUMENTS.guitar.tunings[0].notes)).toEqual(['e', 'B', 'G', 'D', 'A', 'E']);
    expect(stringNames(INSTRUMENTS.bass4.tunings[0].notes)).toEqual(['G', 'D', 'A', 'E']);
    expect(stringNames(INSTRUMENTS.bass5.tunings[0].notes)).toEqual(['G', 'D', 'A', 'E', 'B']);
  });

  it('フレットは 0〜24 とミュート(-1)に収める', () => {
    const sc = newScore();
    setFret(sc, { m: 0, c: 0, s: 0 }, 30);
    expect(sc.measures[0].cols[0].n[0]).toEqual({ f: 24 });
    setFret(sc, { m: 0, c: 0, s: 0 }, -5);
    expect(sc.measures[0].cols[0].n[0]).toEqual({ f: -1 });
  });

  it('2桁入力: 1→2 で 12、2→4 で 24、2→5 は 5、3→4 は 4', () => {
    expect(combineFret(1, 2)).toBe(12);
    expect(combineFret(2, 4)).toBe(24);
    expect(combineFret(2, 5)).toBe(5);
    expect(combineFret(3, 4)).toBe(4);
    expect(combineFret(null, 7)).toBe(7);
  });

  it('奏法は音がある所だけ付き、同じものでもう一度押すと外れる', () => {
    const sc = newScore();
    const p = { m: 0, c: 0, s: 2 };
    expect(toggleTech(sc, p, 'h')).toBe(false);
    setFret(sc, p, 5);
    expect(toggleTech(sc, p, 'h')).toBe(true);
    expect(sc.measures[0].cols[0].n[2]).toEqual({ f: 5, t: 'h' });
    setFret(sc, p, 7); // フレットを打ち直しても奏法は残る
    expect(sc.measures[0].cols[0].n[2]).toEqual({ f: 7, t: 'h' });
    toggleTech(sc, p, 'h');
    expect(sc.measures[0].cols[0].n[2]).toEqual({ f: 7 });
    setFret(sc, p, -1);
    expect(toggleTech(sc, p, 'b')).toBe(false);
  });

  it('advance: 小節に空きがあれば列を足し、埋まったら次の小節を作る', () => {
    const sc = newScore(); // 4/4、最初の列は4分
    let p = { m: 0, c: 0, s: 0 };
    for (let i = 0; i < 3; i++) p = advance(sc, p)!;
    expect(p).toEqual({ m: 0, c: 3, s: 0 });
    expect(measureFill(sc, 0)).toEqual({ used: 16, cap: 16 });
    p = advance(sc, p)!;
    expect(p).toEqual({ m: 1, c: 0, s: 0 });
    expect(sc.measures).toHaveLength(2);
    expect(retreat(sc, p)).toEqual({ m: 0, c: 3, s: 0 });
  });

  it('advance: 残りが短いときは残りに合わせた長さの列にする', () => {
    const sc = newScore();
    setDur(sc, { m: 0, c: 0, s: 0 }, 12); // 付点2分
    const p = advance(sc, { m: 0, c: 0, s: 0 })!;
    expect(sc.measures[0].cols[p.c].d).toBe(4);
  });

  it('無料版の上限では advance・小節追加が null を返す', () => {
    const sc = newScore();
    for (let i = 1; i < FREE_MAX_MEASURES; i++) insertMeasureAfter(sc, i - 1, FREE_MAX_MEASURES);
    expect(sc.measures).toHaveLength(FREE_MAX_MEASURES);
    expect(insertMeasureAfter(sc, 0, FREE_MAX_MEASURES)).toBeNull();
    const last = { m: FREE_MAX_MEASURES - 1, c: 0, s: 0 };
    setDur(sc, last, 16);
    expect(advance(sc, last, FREE_MAX_MEASURES)).toBeNull();
  });

  it('列の挿入・削除。最後の1列なら小節ごと消す', () => {
    const sc = newScore();
    insertMeasureAfter(sc, 0);
    insertColBefore(sc, { m: 0, c: 0, s: 0 });
    expect(sc.measures[0].cols).toHaveLength(2);
    deleteCol(sc, { m: 0, c: 0, s: 0 });
    expect(sc.measures[0].cols).toHaveLength(1);
    const p = deleteCol(sc, { m: 1, c: 0, s: 0 });
    expect(sc.measures).toHaveLength(1);
    expect(p.m).toBe(0);
    deleteCol(sc, { m: 0, c: 0, s: 0 });
    expect(sc.measures).toHaveLength(1);
  });

  it('付点の切り替え', () => {
    const sc = newScore();
    const p = { m: 0, c: 0, s: 0 };
    toggleDot(sc, p);
    expect(sc.measures[0].cols[0].d).toBe(6);
    toggleDot(sc, p);
    expect(sc.measures[0].cols[0].d).toBe(4);
    setDur(sc, p, 16);
    toggleDot(sc, p); // 全音符に付点は付けない
    expect(sc.measures[0].cols[0].d).toBe(16);
    setDur(sc, p, 5); // 不正な長さは無視
    expect(sc.measures[0].cols[0].d).toBe(16);
  });

  it('ギター→ベース: 同じ音程で弾ける弦へ移し、無理な音は捨てる', () => {
    const sc = newScore('guitar');
    setFret(sc, { m: 0, c: 0, s: 5 }, 3); // 6弦3F = G2(43)
    setFret(sc, { m: 0, c: 0, s: 0 }, 22); // 1弦22F = D6(86) ベースでは無理
    const lost = changeTuning(sc, 'bass4', INSTRUMENTS.bass4.tunings[0].notes);
    expect(lost).toBe(1);
    expect(sc.tuning).toHaveLength(4);
    const col = sc.measures[0].cols[0];
    const notes = col.n.map((c, i) => (c ? sc.tuning[i] + c.f : null)).filter((x) => x !== null);
    expect(notes).toEqual([43]);
  });

  it('サンプル譜面は4小節すべて拍が合っている', () => {
    const sc = sampleScore();
    expect(sc.measures).toHaveLength(4);
    sc.measures.forEach((_, m) => expect(measureFill(sc, m)).toEqual({ used: 16, cap: 16 }));
    expect(noteCount(sc)).toBe(32);
  });
});

describe('テキスト TAB', () => {
  it('弦名・小節線・奏法・ミュートが入る', () => {
    const sc = newScore();
    sc.title = 'Test';
    setFret(sc, { m: 0, c: 0, s: 2 }, 5);
    toggleTech(sc, { m: 0, c: 0, s: 2 }, 'h');
    setFret(sc, { m: 0, c: 0, s: 5 }, -1);
    const txt = toAscii(sc, { credit: 'credit!' });
    const lines = txt.split('\n');
    expect(lines[0]).toBe('Test');
    expect(lines[1]).toContain('Tuning: E A D G B E');
    expect(lines[3].startsWith('e|')).toBe(true);
    expect(lines[5]).toContain('5h');
    expect(lines[8]).toContain('x');
    // 全部の弦の行が同じ長さ
    const tabLines = lines.slice(3, 9);
    expect(new Set(tabLines.map((l) => l.length)).size).toBe(1);
    expect(txt.trim().endsWith('credit!')).toBe(true);
  });

  it('4小節ごとに改行する', () => {
    const sc = sampleScore();
    insertMeasureAfter(sc, 3);
    const blocks = toAscii(sc).split('\n\n');
    expect(blocks.length).toBe(3); // ヘッダ + 2段
  });
});

describe('共有URL・保存', () => {
  it('往復しても同じ譜面になる', () => {
    const sc = sampleScore();
    sc.artist = 'あいう & <tag>';
    toggleTech(sc, { m: 0, c: 1, s: 2 }, '\\');
    const back = fromHash(shareHash(sc))!;
    expect(back).toEqual(sc);
    expect(unpack(pack(sc))).toEqual(sc);
  });

  it('不正な値は捨てるか既定値にする', () => {
    expect(fromHash('#t=!!!')).toBeNull();
    expect(fromHash('#x=abc')).toBeNull();
    expect(unpack('{"v":2,"s":""}')).toBeNull();
    const sc = unpack(JSON.stringify({ v: 1, t: 5, b: 9999, i: 'banjo', u: [1, 2], m: 99, s: '7:99,x~,<b>|' }))!;
    expect(sc.title).toBe('');
    expect(sc.bpm).toBe(300);
    expect(sc.inst).toBe('guitar');
    expect(sc.tuning).toEqual(INSTRUMENTS.guitar.tunings[0].notes);
    expect(sc.beats).toBe(12);
    expect(sc.measures[0].cols[0]).toEqual({ d: 4, n: [null, { f: -1 }, null, null, null, null] }); // 99F は捨て、x~ はミュートだけ残す
    expect(sc.measures[1].cols).toHaveLength(1);
  });

  it('本文の書式', () => {
    const sc = newScore('bass4');
    setFret(sc, { m: 0, c: 0, s: 3 }, 3);
    toggleTech(sc, { m: 0, c: 0, s: 3 }, '/');
    expect(serializeBody(sc)).toBe('4:,,,3/');
    expect(parseBody('2:,,,3/ 2:,,x,', 4)[0].cols[1].n[2]).toEqual({ f: -1 });
  });
});

describe('タイミング・MIDI', () => {
  it('BPM 120 の4分音符は 0.5 秒', () => {
    const sc = newScore();
    sc.bpm = 120;
    setFret(sc, { m: 0, c: 0, s: 1 }, 1);
    const p = advance(sc, { m: 0, c: 0, s: 1 })!;
    setFret(sc, p, 3);
    const s = schedule(sc);
    expect(s.notes).toEqual([
      { time: 0, dur: 0.5, midi: 60 },
      { time: 0.5, dur: 0.5, midi: 62 },
    ]);
    expect(s.total).toBeCloseTo(1);
  });

  it('ミュートは鳴らさない', () => {
    const sc = newScore();
    setFret(sc, { m: 0, c: 0, s: 0 }, -1);
    expect(schedule(sc).notes).toHaveLength(0);
  });

  it('MIDI: ヘッダ・テンポ・ノート数が正しい', () => {
    const sc = sampleScore();
    const bytes = toMidi(sc);
    const str = (a: number, b: number) => String.fromCharCode(...bytes.slice(a, b));
    expect(str(0, 4)).toBe('MThd');
    expect(str(14, 18)).toBe('MTrk');
    expect((bytes[12] << 8) | bytes[13]).toBe(480);
    const trackLen = (bytes[18] << 24) | (bytes[19] << 16) | (bytes[20] << 8) | bytes[21];
    expect(bytes.length).toBe(22 + trackLen);
    // テンポ 90 → 666667 μs
    const i = bytes.findIndex((b, k) => b === 0xff && bytes[k + 1] === 0x51);
    expect((bytes[i + 3] << 16) | (bytes[i + 4] << 8) | bytes[i + 5]).toBe(666667);
    let on = 0;
    for (let k = 22; k < bytes.length - 2; k++) if (bytes[k] === 0x90 && bytes[k + 2] === 96) on++;
    expect(on).toBe(noteCount(sc));
    expect(Array.from(bytes.slice(-3))).toEqual([0xff, 0x2f, 0x00]);
  });
});

describe('描画', () => {
  it('SVG にタイトル・フレット・クレジットが入り、文字はエスケープされる', () => {
    const sc = sampleScore();
    sc.title = '<script>';
    const r = renderSvg(sc, { width: 1000, credit: 'TabKaku で作成' });
    expect(r.svg.startsWith('<svg')).toBe(true);
    expect(r.svg).not.toContain('<script>');
    expect(r.svg).toContain('&#60;script&#62;');
    expect(r.svg).toContain('TabKaku で作成');
    expect(r.boxes).toHaveLength(32);
    expect(renderSvg(sc, { width: 1000 }).svg).not.toContain('TabKaku で作成');
  });

  it('狭い画面では1行の小節数が減る', () => {
    const sc = sampleScore();
    for (let i = 0; i < 4; i++) insertMeasureAfter(sc, 3);
    expect(packRows(sc, 1200).length).toBeLessThan(packRows(sc, 400).length);
    expect(packRows(sc, 400).flat()).toEqual([0, 1, 2, 3, 4, 5, 6, 7]);
  });

  it('拍が合わない小節には注意を出す', () => {
    const sc = newScore();
    expect(renderSvg(sc, { width: 800 }).svg).toContain('拍が足りません');
  });

  it('クリック位置から列と弦を求める', () => {
    const sc = sampleScore();
    const r = renderSvg(sc, { width: 1000 });
    const b = r.boxes[5];
    expect(hitTest(r.boxes, 6, b.x, b.top + 2 * b.gap + 1)).toEqual({ m: b.m, c: b.c, s: 2 });
    expect(hitTest(r.boxes, 6, -50, -50)).toBeNull();
  });
});

describe('ライセンス・公開ファイル', () => {
  it('キーの形式チェック', () => {
    const body = 'ABCDEFGHJKL';
    const key = `TK-${body.slice(0, 4)}-${body.slice(4, 8)}-${body.slice(8)}${checkChar(body)}`;
    expect(isValidKey(key)).toBe(true);
    expect(isValidKey(key.toLowerCase())).toBe(true);
    expect(isValidKey(key.replace('TK-', 'MR-'))).toBe(false);
    expect(isValidKey('TK-AAAA-AAAA-AAAA')).toBe(isValidKey('TK-AAAA-AAAA-AAAA') && checkChar('AAAAAAAAAAA') === 'A');
  });

  it('robots.txt / sitemap.xml が公開URLを指す', () => {
    const robots = readFileSync(resolve(root, 'public/robots.txt'), 'utf8');
    const sitemap = readFileSync(resolve(root, 'public/sitemap.xml'), 'utf8');
    expect(robots).toContain('Sitemap: https://tabkaku.pages.dev/sitemap.xml');
    for (const p of ['', 'kakikata/', 'kigou/', 'bass/']) expect(sitemap).toContain(`<loc>https://tabkaku.pages.dev/${p}</loc>`);
  });
});
