// かな → モーラ(拍)への分解と、各モーラの母音。
// 歌詞の「音数」はモーラで数えるのが基本: 「きゃ」=1、「ー」「ん」「っ」もそれぞれ1。

export type Vowel = 'a' | 'i' | 'u' | 'e' | 'o' | 'n' | 'q';

export interface Mora {
  /** 表示するかな(ひらがな) */
  kana: string;
  /** a/i/u/e/o、ん = n、っ = q。「ー」は直前の母音 */
  vowel: Vowel;
  /** 「ー」「ん」「っ」のように前の音にくっつく拍(音節モードでは前とまとめる) */
  special: boolean;
}

const SMALL = 'ぁぃぅぇぉゃゅょゎゕゖ';
const SMALL_VOWEL: Record<string, Vowel> = { ぁ: 'a', ぃ: 'i', ぅ: 'u', ぇ: 'e', ぉ: 'o', ゃ: 'a', ゅ: 'u', ょ: 'o', ゎ: 'a', ゕ: 'a', ゖ: 'e' };

const ROWS: Record<Exclude<Vowel, 'n' | 'q'>, string> = {
  a: 'あかがさざただなはばぱまやらわゔぁ',
  i: 'いきぎしじちぢにひびぴみりゐ',
  u: 'うくぐすずつづぬふぶぷむゆるゔ',
  e: 'えけげせぜてでねへべぺめれゑ',
  o: 'おこごそぞとどのほぼぽもよろを',
};
const VOWEL_OF = new Map<string, Vowel>();
for (const [v, chars] of Object.entries(ROWS)) for (const c of chars) if (!VOWEL_OF.has(c)) VOWEL_OF.set(c, v as Vowel);
VOWEL_OF.set('ゔ', 'u');

/** カタカナ → ひらがな(ー はそのまま) */
export function toHiragana(s: string): string {
  return s.replace(/[\u30a1-\u30f6]/g, (c) => String.fromCharCode(c.charCodeAt(0) - 0x60)).replace(/ヷ/g, 'ゔぁ').replace(/ヺ/g, 'ゔぉ');
}

/** 1文字がかな(ひらがな・カタカナ・長音)か */
export function isKanaChar(c: string): boolean {
  return /[\u3041-\u3096\u30a1-\u30fa\u30fc\u309d\u309e\u30fd\u30fe]/.test(c);
}

export function isKana(s: string): boolean {
  return s.length > 0 && [...s].every(isKanaChar);
}

/** かな文字列をモーラに分ける。かな以外の文字は無視する */
export function splitMora(input: string): Mora[] {
  const s = toHiragana(input).replace(/[ゝゞヽヾ]/g, '');
  const out: Mora[] = [];
  for (const c of s) {
    if (SMALL.includes(c)) {
      const prev = out[out.length - 1];
      if (prev && !prev.special) {
        prev.kana += c;
        prev.vowel = SMALL_VOWEL[c];
        continue;
      }
      // 先頭の小書き文字は1拍として数える(「ぁ」など)
      out.push({ kana: c, vowel: SMALL_VOWEL[c], special: false });
      continue;
    }
    if (c === 'ー') {
      const prev = out[out.length - 1];
      const v: Vowel = prev && prev.vowel !== 'q' ? prev.vowel : 'a';
      out.push({ kana: c, vowel: v === 'n' ? 'n' : v, special: true });
      continue;
    }
    if (c === 'ん') {
      out.push({ kana: c, vowel: 'n', special: true });
      continue;
    }
    if (c === 'っ') {
      out.push({ kana: c, vowel: 'q', special: true });
      continue;
    }
    const v = VOWEL_OF.get(c);
    if (v) out.push({ kana: c, vowel: v, special: false });
  }
  return out;
}

/** 英単語のおおよその音節数(歌うときの音数の目安。正確ではないので「約」で表示する) */
export function englishSyllables(word: string): number {
  const w = word.toLowerCase().replace(/[^a-z]/g, '');
  if (!w) return 0;
  if (w.length <= 3) return 1;
  let groups = (w.match(/[aeiouy]+/g) ?? []).length;
  if (/[^aeiouy]e$/.test(w) && !/[^aeiouy]le$/.test(w) && groups > 1) groups--;
  if (/[^aeiouy]es$|[^aeiouy]ed$/.test(w) && !/(t|d)ed$/.test(w) && !/(s|x|z|ch|sh)es$/.test(w) && groups > 1) groups--;
  return Math.max(1, groups);
}

/** 母音の表示用ラベル */
export const VOWEL_LABEL: Record<Vowel, string> = { a: 'a', i: 'i', u: 'u', e: 'e', o: 'o', n: 'n', q: 'っ' };
