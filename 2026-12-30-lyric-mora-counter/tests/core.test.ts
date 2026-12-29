import { describe, expect, it } from 'vitest';
import { englishSyllables, splitMora, toHiragana } from '../src/core/kana';
import { analyze, analyzeLine, parseTarget, segmentLine, setReading } from '../src/core/analyze';
import { decodeShare, encodeShare } from '../src/core/share';
import { checkChar, isValidKey } from '../src/core/license';
import { FREE_LIMIT, loadSaves, upsert, writeSaves } from '../src/core/saves';
import { findRhymes, WORDS } from '../src/core/words';
import { toCSV, toText } from '../src/core/export';
import { nodeTokenizer } from './helpers';

const count = (s: string) => splitMora(s).length;
const vowels = (s: string) => splitMora(s).map((m) => m.vowel).join('');

describe('モーラの数え方', () => {
  it('拗音は1拍、ん・っ・ーも1拍', () => {
    expect(count('きゃ')).toBe(1);
    expect(count('しゅっぱつ')).toBe(4); // しゅ・っ・ぱ・つ
    expect(count('とうきょう')).toBe(4); // と・う・きょ・う
    expect(count('コーヒー')).toBe(4);
    expect(count('がんばって')).toBe(5);
    expect(count('ありがとう')).toBe(5);
  });
  it('カタカナ・外来音(ファ・ティ・ヴ)', () => {
    expect(toHiragana('ヴァイオリン')).toBe('ゔぁいおりん');
    expect(count('ファンタジー')).toBe(5); // ふぁ・ん・た・じ・ー
    expect(count('パーティー')).toBe(4);
    expect(count('ウィンター')).toBe(4);
  });
  it('母音: ー は直前の母音、ん=n、っ=q', () => {
    expect(vowels('みらい')).toBe('iai');
    expect(vowels('コーヒー')).toBe('ooii');
    expect(vowels('しゅっぱつ')).toBe('uqau');
    expect(vowels('きゃんでぃ')).toBe('ani');
  });
  it('音節モードは ん・っ・ー を前とまとめる', () => {
    expect(analyzeLine('とうきょう', 0, 0, undefined, 'syllable').count).toBe(4);
    expect(analyzeLine('がんばって', 0, 0, undefined, 'syllable').count).toBe(3);
    expect(analyzeLine('コーヒー', 0, 0, undefined, 'syllable').count).toBe(2);
  });
  it('英語はおおよその音節数', () => {
    expect(englishSyllables('fly')).toBe(1);
    expect(englishSyllables('away')).toBe(2);
    expect(englishSyllables('baby')).toBe(2);
    expect(englishSyllables('love')).toBe(1);
    expect(englishSyllables('forever')).toBe(3);
    expect(englishSyllables('little')).toBe(2);
    expect(englishSyllables('dreamed')).toBe(1);
    expect(englishSyllables('wanted')).toBe(2);
  });
});

describe('辞書なしの解析', () => {
  it('かなだけの行は数えられる', () => {
    const l = analyzeLine('きみのこえが きこえる', 0, 0, undefined, 'mora');
    expect(l.count).toBe(10);
    expect(l.unknown).toBe(0);
  });
  it('漢字は「?」で、手入力の読みは使う', () => {
    const l = analyzeLine('夜明けの駅', 0, 0, undefined, 'mora');
    expect(l.unknown).toBe(2);
    const m = analyzeLine('夜明け{よあけ}の駅《えき》', 0, 0, undefined, 'mora');
    expect(m.unknown).toBe(0);
    expect(m.count).toBe(6);
  });
  it('|で始めると送りがなごと読みを指定できる', () => {
    const l = analyzeLine('|見つめる《みつめて》いた', 0, 0, undefined, 'mora');
    expect(l.count).toBe(6);
    expect(l.segments[0].surface).toBe('見つめる');
  });
  it('見出し・空行は数えない', () => {
    const a = analyze('[Aメロ]\nあいうえお\n\n【サビ】\nかきくけこ\n# メモ');
    expect(a.lyricLines).toBe(2);
    expect(a.totalCount).toBe(10);
    expect(a.lines.map((l) => l.type)).toEqual(['header', 'lyric', 'blank', 'header', 'lyric', 'header']);
  });
});

describe('辞書(kuromoji)で漢字の読み', () => {
  it('漢字かな交じりの行', async () => {
    const tok = await nodeTokenizer();
    const l = analyzeLine('夜明けの駅で君を待ってる', 0, 0, tok, 'mora');
    expect(l.unknown).toBe(0);
    expect(l.count).toBe(14); // よあけの えきで きみを まってる
    expect(l.segments.filter((s) => s.kind === 'kanji').map((s) => s.reading)).toEqual(['よあけ', 'えき', 'きみ', 'まっ']);
  });
  it('東京は4拍、今日は2拍', async () => {
    const tok = await nodeTokenizer();
    expect(analyzeLine('東京', 0, 0, tok, 'mora').count).toBe(4);
    expect(analyzeLine('今日', 0, 0, tok, 'mora').count).toBe(2);
  });
  it('手入力の読みは辞書より優先', async () => {
    const tok = await nodeTokenizer();
    const l = analyzeLine('明日{あす}へ', 0, 0, tok, 'mora');
    expect(l.count).toBe(3);
  });
  it('英語まじりは「約」', async () => {
    const tok = await nodeTokenizer();
    const l = analyzeLine('明日へ Fly away', 0, 0, tok, 'mora');
    expect(l.approx).toBe(true);
    expect(l.count).toBe(4 + 3);
    expect(l.rhymeKey).toBe('');
  });
  it('数字は読めないので手入力をうながす', async () => {
    const tok = await nodeTokenizer();
    const l = analyzeLine('2026年', 0, 0, tok, 'mora');
    expect(l.unknown).toBe(1);
    const m = analyzeLine('2026{にせんにじゅうろく}年', 0, 0, tok, 'mora');
    expect(m.unknown).toBe(0);
    expect(m.count).toBe(10);
    expect(m.segments.find((s) => s.surface === '年')?.reading).toBe('ねん');
    expect(analyzeLine('2026{にせんにじゅうろく}年の夏', 0, 0, tok, 'mora').segments.find((s) => s.surface === '年')?.reading).toBe('ねん');
  });
});

describe('メロの音数・韻', () => {
  it('数字・足し算・元の歌詞のどれでも比べられる', () => {
    expect(parseTarget('7', undefined, 'mora')).toBe(7);
    expect(parseTarget('５＋７', undefined, 'mora')).toBe(12);
    expect(parseTarget('8音', undefined, 'mora')).toBe(8);
    expect(parseTarget('かきくけこ', undefined, 'mora')).toBe(5);
    expect(parseTarget('[サビ]', undefined, 'mora')).toBeUndefined();
  });
  it('空行・見出しを飛ばして順番に対応', () => {
    const a = analyze('[A]\nあいうえお\n\nかきくけこさ', { melody: '5\n[B]\n5' });
    const ly = a.lines.filter((l) => l.type === 'lyric');
    expect(ly.map((l) => l.diff)).toEqual([0, 1]);
    expect(a.matched).toBe(1);
    expect(a.compared).toBe(2);
  });
  it('行末の母音2つが同じ行に同じ記号', () => {
    const a = analyze('みらいへ むかい\nせかいの はじまり\nあなたに あいたい\nしらない まちの');
    // むかい(a-i) / はじまり(a-i) / あいたい(a-i) / まちの(i-o)
    expect(a.lines.map((l) => l.rhyme)).toEqual(['A', 'A', 'A', undefined]);
    expect(a.rhymeGroups).toEqual([{ letter: 'A', key: 'a-i', lines: [0, 1, 2] }]);
  });
  it('韻の候補: 行末の母音がそろう言葉', () => {
    const r = findRhymes(['i', 'a', 'i']);
    expect(r.length).toBeGreaterThan(5);
    expect(r[0].match).toBeGreaterThanOrEqual(3);
    expect(r.every((x) => x.word.vowels.slice(-2).join('') === 'ai')).toBe(true);
    expect(findRhymes(['a', 'i'], ['未来']).some((x) => x.word.text === '未来')).toBe(false);
    expect(findRhymes(['a'])).toEqual([]);
  });
  it('単語リストの読みは全部かなとして数えられる', () => {
    expect(WORDS.length).toBeGreaterThan(250);
    for (const w of WORDS) expect(splitMora(w.reading).length, w.text).toBeGreaterThan(0);
  });
});

describe('読みの差し込み', () => {
  it('漢字のあとに {よみ} を入れ、手入力済みは置き換える', () => {
    const text = 'あ\n夜明けの駅';
    let a = analyze(text);
    const line = a.lines[1];
    const seg = line.segments.find((s) => s.surface === '駅')!;
    const t2 = setReading(text, line, seg, 'えき');
    expect(t2).toBe('あ\n夜明けの駅{えき}');
    a = analyze(t2);
    const seg2 = a.lines[1].segments.find((s) => s.surface === '駅')!;
    expect(seg2.manual).toBe(true);
    expect(setReading(t2, a.lines[1], seg2, 'ほーむ')).toBe('あ\n夜明けの駅{ほーむ}');
    expect(setReading(t2, a.lines[1], seg2, '')).toBe('あ\n夜明けの駅');
  });
  it('送りがなつきは {よみ} だけ、範囲があいまいな語は | を付ける', () => {
    const l = analyzeLine('夜明け{よあけ}を待ってる{まってる}', 0, 0, undefined, 'mora');
    expect(l.unknown).toBe(0);
    expect(l.segments.filter((s) => s.manual).map((s) => s.surface)).toEqual(['夜明け', '待ってる']);
    const line = analyzeLine('見つめ合う', 0, 0, undefined, 'mora');
    const fake = { ...line.segments[0], surface: '見つめ合う', surfaceEnd: 5, end: 5, kind: 'kanji' as const, manual: false };
    const t = setReading('見つめ合う', line, fake, 'みつめあう');
    expect(t).toBe('|見つめ合う{みつめあう}');
    expect(analyzeLine(t, 0, 0, undefined, 'mora').count).toBe(5);
    // 直前が漢字なら | で区切る(君待つ → 君|待つ{まつ})
    const l2 = analyze('君待つ').lines[0];
    const seg = { ...l2.segments[0], surface: '待つ', start: 1, surfaceEnd: 3, end: 3 };
    expect(setReading('君待つ', l2, seg, 'まつ')).toBe('君|待つ{まつ}');
  });
  it('セグメントの位置が元の文字列と一致', async () => {
    const tok = await nodeTokenizer();
    const line = 'ポケットの中 切符{きっぷ}がひとつ Baby';
    for (const s of segmentLine(line, tok)) expect(line.slice(s.start, s.surfaceEnd)).toBe(s.surface);
  });
});

describe('共有URL・書き出し・保存・ライセンス', () => {
  it('共有URLの往復と壊れた値', async () => {
    const d = { title: '夜明け', lyrics: '夜明けの駅で\n君を待ってる'.repeat(20), melody: '7\n7', mode: 'syllable' as const };
    const s = await encodeShare(d);
    expect(s).toMatch(/^[A-Za-z0-9_-]+$/);
    expect(await decodeShare(s)).toEqual(d);
    expect(await decodeShare('!!broken')).toBeNull();
    expect(await decodeShare('AAAA')).toBeNull();
  });
  it('テキストと CSV', () => {
    const a = analyze('[サビ]\nあいうえお\nかきくけこさ', { melody: '5\n5' });
    const t = toText(a, '練習');
    expect(t).toContain('あいうえお　［5音 / メロ5 ✓］');
    expect(t).toContain('かきくけこさ　［6音 / メロ5 (+1)］');
    expect(t).toContain('合計 11 音 / 2 行');
    const c = toCSV(a);
    expect(c.startsWith('\ufeff行,歌詞')).toBe(true);
    expect(c).toContain('3,かきくけこさ,かきくけこさ,6,5,1,o-a,');
  });
  it('保存は無料3件まで、上書きは可', () => {
    let list: ReturnType<typeof loadSaves> = [];
    for (let i = 0; i < FREE_LIMIT; i++) list = upsert(list, { id: `x${i}`, title: `${i}`, lyrics: 'a', melody: '' }, false, i)!;
    expect(upsert(list, { id: 'new', title: '', lyrics: '', melody: '' }, false)).toBeNull();
    expect(upsert(list, { id: 'x0', title: '更新', lyrics: 'b', melody: '' }, false, 99)![0].title).toBe('更新');
    expect(upsert(list, { id: 'new', title: '', lyrics: '', melody: '' }, true)!.length).toBe(4);
    const mem = new Map<string, string>();
    const store = { getItem: (k: string) => mem.get(k) ?? null, setItem: (k: string, v: string) => void mem.set(k, v) };
    writeSaves(list, store);
    expect(loadSaves(store).map((s) => s.id)).toEqual(['x2', 'x1', 'x0']);
    mem.set('otokazu.saves', '{bad');
    expect(loadSaves(store)).toEqual([]);
  });
  it('ライセンスキーの形式チェック', () => {
    const body = 'ABCDEFGHJKL';
    const key = `OK-${body.slice(0, 4)}-${body.slice(4, 8)}-${body.slice(8)}${checkChar(body)}`;
    expect(isValidKey(key)).toBe(true);
    expect(isValidKey(key.toLowerCase())).toBe(true);
    expect(isValidKey(key.replace(/.$/, (c) => (c === 'A' ? 'B' : 'A')))).toBe(false);
    expect(isValidKey('NC-AAAA-AAAA-AAAA')).toBe(false);
  });
});
