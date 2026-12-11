// キーの表記(英語・日本語・Camelot)と移調。DOM 非依存。
export type Mode = 'major' | 'minor';

export interface Key {
  /** 主音のピッチクラス(C=0 … B=11) */
  tonic: number;
  mode: Mode;
}

// 実際の楽譜でよく使う綴りに寄せる
const MAJOR_NAMES = ['C', 'D♭', 'D', 'E♭', 'E', 'F', 'F♯', 'G', 'A♭', 'A', 'B♭', 'B'];
const MINOR_NAMES = ['C', 'C♯', 'D', 'E♭', 'E', 'F', 'F♯', 'G', 'G♯', 'A', 'B♭', 'B'];
const MAJOR_JA = ['ハ', '変ニ', 'ニ', '変ホ', 'ホ', 'ヘ', '嬰ヘ', 'ト', '変イ', 'イ', '変ロ', 'ロ'];
const MINOR_JA = ['ハ', '嬰ハ', 'ニ', '変ホ', 'ホ', 'ヘ', '嬰ヘ', 'ト', '嬰ト', 'イ', '変ロ', 'ロ'];

const pc = (n: number) => ((n % 12) + 12) % 12;

/** 例: "E♭" / "C♯m" */
export function keyShort(k: Key): string {
  return k.mode === 'major' ? MAJOR_NAMES[pc(k.tonic)] : `${MINOR_NAMES[pc(k.tonic)]}m`;
}

/** 例: "E♭メジャー" / "C♯マイナー" */
export function keyName(k: Key): string {
  return k.mode === 'major' ? `${MAJOR_NAMES[pc(k.tonic)]}メジャー` : `${MINOR_NAMES[pc(k.tonic)]}マイナー`;
}

/** 例: "変ホ長調" / "嬰ハ短調" */
export function keyJa(k: Key): string {
  return k.mode === 'major' ? `${MAJOR_JA[pc(k.tonic)]}長調` : `${MINOR_JA[pc(k.tonic)]}短調`;
}

/** DJ 向けの Camelot 表記(C メジャー = 8B、A マイナー = 8A) */
export function camelot(k: Key): string {
  const majorPc = k.mode === 'major' ? pc(k.tonic) : pc(k.tonic + 3);
  const num = ((majorPc * 7) % 12 + 7) % 12 + 1;
  return `${num}${k.mode === 'major' ? 'B' : 'A'}`;
}

/** 平行調(C メジャー ⇔ A マイナー) */
export function relative(k: Key): Key {
  return k.mode === 'major' ? { tonic: pc(k.tonic - 3), mode: 'minor' } : { tonic: pc(k.tonic + 3), mode: 'major' };
}

export function transpose(k: Key, semitones: number): Key {
  return { tonic: pc(k.tonic + semitones), mode: k.mode };
}

/** Camelot で隣り合う(ミックスしやすい)キー: 同じ数字の A/B、±1 の同じ文字 */
export function compatibleKeys(k: Key): Key[] {
  return [relative(k), transpose(k, 7), transpose(k, 5)];
}

/** "+2" / "−3" / "±0" */
export function signed(n: number): string {
  if (n === 0) return '±0';
  return n > 0 ? `+${n}` : `−${-n}`;
}

/** カラオケのキー変更(−6〜+6)後のキーの表 */
export function transposeTable(k: Key): { shift: number; key: Key }[] {
  const rows = [];
  for (let s = -6; s <= 6; s++) rows.push({ shift: s, key: transpose(k, s) });
  return rows;
}
