// TAB譜のデータ構造と編集操作(DOM に依存しない純粋な関数だけ)

/** 奏法: h=ハンマリング p=プリング /=スライドアップ \=スライドダウン b=チョーキング ~=ビブラート */
export type Tech = '' | 'h' | 'p' | '/' | '\\' | 'b' | '~';
export const TECHS: Tech[] = ['h', 'p', '/', '\\', 'b', '~'];

/** f: フレット(0〜24)、-1 はミュート(×) */
export interface Cell {
  f: number;
  t?: Tech;
}

/** d: 長さ(16分音符いくつ分)。16=全 8=2分 4=4分 2=8分 1=16分。付点は 12/6/3 */
export interface Col {
  d: number;
  n: (Cell | null)[];
}

export interface Measure {
  cols: Col[];
}

export type InstId = 'guitar' | 'bass4' | 'bass5' | 'ukulele';

export interface Score {
  title: string;
  artist: string;
  bpm: number;
  inst: InstId;
  /** 各弦の開放の MIDI ノート番号。0 番目が TAB の一番上の線(1弦) */
  tuning: number[];
  /** 1小節の拍数(4分音符) */
  beats: number;
  measures: Measure[];
}

export const DURS = [16, 8, 4, 2, 1] as const;
export const DOTTED = [12, 6, 3] as const;
export const VALID_DURS = new Set<number>([...DURS, ...DOTTED]);
export const MAX_FRET = 24;
export const FREE_MAX_MEASURES = 16;
export const MAX_MEASURES = 400;

export interface Tuning {
  id: string;
  label: string;
  notes: number[];
}

export interface Instrument {
  id: InstId;
  label: string;
  program: number; // General MIDI(0始まり)
  tunings: Tuning[];
}

export const INSTRUMENTS: Record<InstId, Instrument> = {
  guitar: {
    id: 'guitar',
    label: 'ギター(6弦)',
    program: 25,
    tunings: [
      { id: 'std', label: 'レギュラー(EADGBE)', notes: [64, 59, 55, 50, 45, 40] },
      { id: 'dropd', label: 'ドロップD(DADGBE)', notes: [64, 59, 55, 50, 45, 38] },
      { id: 'half', label: '半音下げ(E♭)', notes: [63, 58, 54, 49, 44, 39] },
      { id: 'dadgad', label: 'DADGAD', notes: [62, 57, 55, 50, 45, 38] },
      { id: 'openg', label: 'オープンG(DGDGBD)', notes: [62, 59, 55, 50, 43, 38] },
    ],
  },
  bass4: {
    id: 'bass4',
    label: 'ベース(4弦)',
    program: 33,
    tunings: [
      { id: 'std', label: 'レギュラー(EADG)', notes: [43, 38, 33, 28] },
      { id: 'dropd', label: 'ドロップD(DADG)', notes: [43, 38, 33, 26] },
      { id: 'half', label: '半音下げ(E♭)', notes: [42, 37, 32, 27] },
    ],
  },
  bass5: {
    id: 'bass5',
    label: 'ベース(5弦)',
    program: 33,
    tunings: [{ id: 'std', label: 'レギュラー(BEADG)', notes: [43, 38, 33, 28, 23] }],
  },
  ukulele: {
    id: 'ukulele',
    label: 'ウクレレ',
    program: 24,
    tunings: [
      { id: 'std', label: 'レギュラー(GCEA・High-G)', notes: [69, 64, 60, 67] },
      { id: 'lowg', label: 'Low-G(GCEA)', notes: [69, 64, 60, 55] },
    ],
  },
};

const NAMES = ['C', 'C#', 'D', 'E♭', 'E', 'F', 'F#', 'G', 'A♭', 'A', 'B♭', 'B'];
export const noteName = (midi: number) => NAMES[((midi % 12) + 12) % 12];

/** TAB の左端に書く弦の名前。ギターのように同じ名前があれば上の弦を小文字にする */
export function stringNames(tuning: number[]): string[] {
  const names = tuning.map(noteName);
  return names.map((n, i) => (names.indexOf(n, i + 1) > i ? n.toLowerCase() : n));
}

export const emptyCol = (strings: number, d = 4): Col => ({ d, n: Array(strings).fill(null) });
export const emptyMeasure = (strings: number): Measure => ({ cols: [emptyCol(strings)] });

export function newScore(inst: InstId = 'guitar'): Score {
  const t = INSTRUMENTS[inst].tunings[0].notes;
  return { title: '', artist: '', bpm: 100, inst, tuning: [...t], beats: 4, measures: [emptyMeasure(t.length)] };
}

export const clone = <T>(v: T): T => JSON.parse(JSON.stringify(v)) as T;

export interface Pos {
  m: number;
  c: number;
  s: number;
}

export const colAt = (sc: Score, p: Pos): Col => sc.measures[p.m].cols[p.c];

/** 小節に入っている長さ(16分いくつ分)と、拍子から見た定員 */
export function measureFill(sc: Score, m: number): { used: number; cap: number } {
  return { used: sc.measures[m].cols.reduce((a, c) => a + c.d, 0), cap: sc.beats * 4 };
}

export function setFret(sc: Score, p: Pos, f: number): void {
  const col = colAt(sc, p);
  const cur = col.n[p.s];
  const ff = Math.max(-1, Math.min(MAX_FRET, Math.round(f)));
  col.n[p.s] = { f: ff, ...(cur?.t && ff >= 0 ? { t: cur.t } : {}) };
}

export function clearCell(sc: Score, p: Pos): void {
  colAt(sc, p).n[p.s] = null;
}

/** 奏法を付ける/外す(同じものなら外す)。音が無い場所には付けない */
export function toggleTech(sc: Score, p: Pos, t: Tech): boolean {
  const cell = colAt(sc, p).n[p.s];
  if (!cell || cell.f < 0) return false;
  if (cell.t === t || !t) delete cell.t;
  else cell.t = t;
  return true;
}

export function setDur(sc: Score, p: Pos, d: number): void {
  if (VALID_DURS.has(d)) colAt(sc, p).d = d;
}

/** 付点を付ける/外す */
export function toggleDot(sc: Score, p: Pos): void {
  const col = colAt(sc, p);
  const map: Record<number, number> = { 8: 12, 12: 8, 4: 6, 6: 4, 2: 3, 3: 2 };
  if (map[col.d]) col.d = map[col.d];
}

/**
 * 次の列へ進む。最後の列なら、小節に空きがあれば同じ長さの列を足し、
 * 埋まっていれば次の小節へ(無ければ作る)。戻り値は新しい位置。null は小節の上限
 */
export function advance(sc: Score, p: Pos, maxMeasures = MAX_MEASURES): Pos | null {
  const meas = sc.measures[p.m];
  if (p.c < meas.cols.length - 1) return { ...p, c: p.c + 1 };
  const { used, cap } = measureFill(sc, p.m);
  const d = meas.cols[p.c].d;
  if (used < cap) {
    meas.cols.push(emptyCol(sc.tuning.length, Math.min(d, cap - used)));
    return { ...p, c: p.c + 1 };
  }
  if (p.m < sc.measures.length - 1) return { m: p.m + 1, c: 0, s: p.s };
  if (sc.measures.length >= maxMeasures) return null;
  sc.measures.push({ cols: [emptyCol(sc.tuning.length, d)] });
  return { m: p.m + 1, c: 0, s: p.s };
}

export function retreat(sc: Score, p: Pos): Pos {
  if (p.c > 0) return { ...p, c: p.c - 1 };
  if (p.m > 0) return { m: p.m - 1, c: sc.measures[p.m - 1].cols.length - 1, s: p.s };
  return p;
}

/** 現在の小節の後ろに空の小節を入れる。null は上限 */
export function insertMeasureAfter(sc: Score, m: number, maxMeasures = MAX_MEASURES): Pos | null {
  if (sc.measures.length >= maxMeasures) return null;
  sc.measures.splice(m + 1, 0, emptyMeasure(sc.tuning.length));
  return { m: m + 1, c: 0, s: 0 };
}

export function insertColBefore(sc: Score, p: Pos): Pos {
  const meas = sc.measures[p.m];
  meas.cols.splice(p.c, 0, emptyCol(sc.tuning.length, meas.cols[p.c].d));
  return p;
}

/** 列を消す。小節の最後の1列なら小節ごと消す(全体で最後の1小節は空にするだけ) */
export function deleteCol(sc: Score, p: Pos): Pos {
  const meas = sc.measures[p.m];
  if (meas.cols.length > 1) {
    meas.cols.splice(p.c, 1);
    return { ...p, c: Math.min(p.c, meas.cols.length - 1) };
  }
  if (sc.measures.length > 1) {
    sc.measures.splice(p.m, 1);
    const m = Math.min(p.m, sc.measures.length - 1);
    return { m, c: 0, s: p.s };
  }
  sc.measures[0] = emptyMeasure(sc.tuning.length);
  return { m: 0, c: 0, s: p.s };
}

/**
 * 楽器を変える。弦の数が変わるときは、各音を「同じ音程のまま押さえられる弦」へ移し、
 * どうしても無理な音は捨てる。戻り値は捨てた音の数
 */
export function changeTuning(sc: Score, inst: InstId, tuning: number[]): number {
  const old = sc.tuning;
  let lost = 0;
  for (const meas of sc.measures) {
    for (const col of meas.cols) {
      const next: (Cell | null)[] = Array(tuning.length).fill(null);
      // 低い音から順に置くと、和音で弦がぶつかりにくい
      const notes = col.n
        .map((cell, i) => ({ cell, i }))
        .filter((x) => x.cell)
        .sort((a, b) => old[b.i] - old[a.i]);
      for (const { cell, i } of notes) {
        const c = cell!;
        if (c.f < 0) {
          if (i < tuning.length && !next[i]) next[i] = { f: -1 };
          continue;
        }
        const pitch = old[i] + c.f;
        // 同じ番号の弦を優先し、だめなら近い弦を探す
        const order = tuning.map((_, j) => j).sort((a, b) => Math.abs(a - i) - Math.abs(b - i));
        const j = order.find((k) => !next[k] && pitch - tuning[k] >= 0 && pitch - tuning[k] <= MAX_FRET);
        if (j === undefined) lost++;
        else next[j] = { f: pitch - tuning[j], ...(c.t ? { t: c.t } : {}) };
      }
      col.n = next;
    }
  }
  sc.inst = inst;
  sc.tuning = [...tuning];
  return lost;
}

/** 2桁のフレット入力: 直前に 1 か 2 を打っていて、続けて打った数字と合わせて 24 以下なら合体 */
export function combineFret(prev: number | null, digit: number): number {
  if (prev !== null && (prev === 1 || prev === 2)) {
    const v = prev * 10 + digit;
    if (v <= MAX_FRET) return v;
  }
  return digit;
}

export const noteCount = (sc: Score) =>
  sc.measures.reduce((a, m) => a + m.cols.reduce((b, c) => b + c.n.filter((x) => x && x.f >= 0).length, 0), 0);

/** 初めて開いたときのサンプル(オリジナルの短いアルペジオ) */
export function sampleScore(): Score {
  const sc = newScore('guitar');
  sc.title = 'サンプル:アルペジオ練習';
  sc.bpm = 90;
  const shapes: [number, (number | null)[]][] = [
    // [ベースの弦, 1〜6弦のフレット]
    [4, [0, 1, 0, 2, 3, null]], // C
    [4, [0, 1, 2, 2, 0, null]], // Am
    [3, [1, 1, 2, 3, null, null]], // F(簡易)
    [5, [3, 0, 0, 0, 2, 3]], // G
  ];
  sc.measures = shapes.map(([root, fr]) => {
    const order = [root, 2, 1, 0, 1, 2, 1, 0];
    return {
      cols: order.map((s, k) => {
        const col = emptyCol(6, 2);
        const f = fr[s];
        if (f !== null && f !== undefined) col.n[s] = { f };
        if (k === 0) col.n[s] = { f: fr[root] ?? 0 };
        return col;
      }),
    };
  });
  sc.measures[3].cols[7].n[0] = { f: 3, t: '~' };
  return sc;
}
