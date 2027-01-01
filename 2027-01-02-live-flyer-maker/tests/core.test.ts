import { execFileSync } from 'node:child_process';
import { mkdtempSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { describe, expect, it } from 'vitest';
import { dateBig, dateJa, dateParts, normTime, parseActs, priceJa, priceLines, sampleEvent, sanitize, timeLine, venueLine, emptyEvent } from '../src/core/event';
import { activate, checkChar, isValidKey } from '../src/core/license';
import { fileName, parseSaved, sanitizeDesign, DEFAULT_DESIGN } from '../src/core/store';
import { buildPost, hashtags, xWeight } from '../src/core/text';
import { parseTour, tourEvents, TOUR_MAX } from '../src/core/tour';
import { clipLine, wrapLines } from '../src/core/wrap';
import { crc32, makeZip } from '../src/core/zip';
import { contrastOn } from '../src/render';

const base = () => ({ ...sampleEvent(new Date(2027, 0, 2)), date: '2027-01-24' });

describe('日付・時刻', () => {
  it('曜日と表記', () => {
    expect(dateParts('2027-01-24')).toMatchObject({ y: 2027, m: 1, d: 24, dowJa: '日', dowEn: 'SUN' });
    expect(dateJa('2027-01-24')).toBe('1/24(日)');
    expect(dateBig('2027-12-05')).toEqual({ main: '2027.12.5', year: '2027', md: '12.5', dow: 'SUN' });
    expect(dateParts('2027-02-30')).toBeNull();
    expect(dateJa('')).toBe('日程未定');
    expect(dateBig('').md).toBe('TBA');
  });
  it('例の日付は3週間以上先の土曜', () => {
    const e = sampleEvent(new Date(2027, 0, 2));
    const p = dateParts(e.date)!;
    expect(p.dowJa).toBe('土');
    expect(new Date(p.y, p.m - 1, p.d).getTime() - new Date(2027, 0, 2).getTime()).toBeGreaterThanOrEqual(21 * 86400_000);
  });
  it('時刻の正規化(深夜 25:00 可・全角コロン)', () => {
    expect(normTime('9:05')).toBe('09:05');
    expect(normTime('25:30')).toBe('25:30');
    expect(normTime('19：00')).toBe('19:00');
    expect(normTime('31:00')).toBe('');
    expect(normTime('7時')).toBe('');
  });
});

describe('出演者', () => {
  it('行頭・行末の時刻、記号、自分の強調', () => {
    const a = parseActs('19:00 ハルカゼ\n・the sleepwalkers 19:40\n20:20〜20:50 ミナモ\n\n● NEON TAPE (21:00)', 'みなも'.replace('みなも', 'ミナモ'));
    expect(a).toEqual([
      { time: '19:00', name: 'ハルカゼ', mine: false },
      { time: '19:40', name: 'the sleepwalkers', mine: false },
      { time: '20:20', name: 'ミナモ', mine: true },
      { time: '21:00', name: 'NEON TAPE', mine: false },
    ]);
  });
  it('全角・大文字小文字を無視して一致、なければ部分一致', () => {
    expect(parseActs('ＮＥＯＮ　ＴＡＰＥ', 'neon tape')[0].mine).toBe(true);
    expect(parseActs('A\nミナモ(弾き語り)', 'ミナモ')[1].mine).toBe(true);
    expect(parseActs('A\nB', '').some((x) => x.mine)).toBe(false);
  });
  it('16組まで', () => {
    expect(parseActs(Array.from({ length: 30 }, (_, i) => `band${i}`).join('\n'), '')).toHaveLength(16);
  });
});

describe('料金・会場', () => {
  it('画像用と告知文用', () => {
    const e = base();
    expect(priceLines(e)).toEqual({ main: 'ADV ¥2,500 / DOOR ¥3,000', drink: '+1D ¥600' });
    expect(priceJa(e)).toBe('前売 ¥2,500 / 当日 ¥3,000(+1D ¥600)');
    expect(priceLines({ ...e, adv: 0, door: null, drink: null })).toEqual({ main: 'FREE', drink: '' });
    expect(priceJa({ ...e, adv: 0, door: null, drink: null })).toBe('前売 無料');
    expect(priceLines({ ...e, adv: null, door: null, drink: null }).main).toBe('');
    expect(timeLine({ ...e, open: '09:30', start: '' })).toBe('OPEN 9:30');
    expect(venueLine(e)).toBe('下北沢 LIVE HOUSE BASEMENT');
    expect(venueLine({ ...e, venue: '下北沢SHELTER' })).toBe('下北沢SHELTER');
  });
  it('壊れた値をそろえる', () => {
    const e = sanitize({ title: 'x'.repeat(200), date: '2027-13-01', open: '7:5', start: '19:00', adv: '2,500円', door: -1, drink: 'abc', ticketUrl: 'javascript:alert(1)', acts: 3 });
    expect(e.title).toHaveLength(60);
    expect(e.date).toBe('');
    expect(e.open).toBe('');
    expect(e.start).toBe('19:00');
    expect(e.adv).toBe(2500);
    expect(e.door).toBeNull();
    expect(e.drink).toBeNull();
    expect(e.ticketUrl).toBe('');
    expect(e.acts).toBe('');
    expect(sanitize(null)).toEqual(emptyEvent());
  });
});

describe('告知文', () => {
  it('X: 必要な行がそろい、280 以内', () => {
    const t = buildPost(base(), 'x');
    expect(t.split('\n')).toEqual([
      '【ライブ告知】',
      '1/24(日) 下北沢 LIVE HOUSE BASEMENT',
      '「NIGHT CIRCUIT vol.7」',
      'OPEN 18:30 / START 19:00',
      '前売 ¥2,500 / 当日 ¥3,000(+1D ¥600)',
      '出演: ハルカゼ / the sleepwalkers / ミナモ / NEON TAPE',
      'ミナモ は 20:20〜 の出番です',
      'ご予約 → https://example.com/ticket',
    ]);
    expect(xWeight(t)).toBeLessThanOrEqual(280);
  });
  it('空の項目は出さない・URL がなければ予約のひとこと', () => {
    const t = buildPost({ ...emptyEvent(), venue: '会場', ticketNote: 'DMで取り置き' }, 'x');
    expect(t).toBe('【ライブ告知】\n日程未定 会場\nDMで取り置き');
  });
  it('Instagram: リンクはプロフィールへ・ハッシュタグ', () => {
    const t = buildPost(base(), 'insta');
    expect(t).toContain('ご予約はプロフィールのリンクから');
    expect(t).not.toContain('https://');
    expect(t).toContain('#下北沢');
    expect(t).toContain('#LIVEHOUSEBASEMENT');
    expect(t).toContain('#ミナモ');
  });
  it('LINE: 日時・場所・予約', () => {
    const t = buildPost(base(), 'line');
    expect(t).toContain('日時: 1/24(日) OPEN 18:30 / START 19:00');
    expect(t).toContain('予約: https://example.com/ticket');
    expect(t).toContain('取り置きは DM でも受付中');
  });
  it('ハッシュタグは重複なし・記号を除く', () => {
    const h = hashtags({ ...emptyEvent(), area: '渋谷', venue: 'Spotify O-Crest', me: 'ライブ' });
    expect(h).toEqual(['#ライブ', '#ライブ告知', '#渋谷', '#SpotifyOCrest', '#バンド', '#ライブハウス']);
  });
  it('X の文字数: 半角1・全角2・URL 23・絵文字2', () => {
    expect(xWeight('abc')).toBe(3);
    expect(xWeight('あいう')).toBe(6);
    expect(xWeight('予約 https://example.com/a/very/long/path?x=1')).toBe(4 + 1 + 23);
    expect(xWeight('🎸')).toBe(2);
    expect(xWeight('❤️')).toBe(2);
  });
});

describe('ツアー', () => {
  const ref = new Date(2027, 0, 2);
  it('いろいろな書き方と年またぎ', () => {
    const { rows, errors } = parseTour('2/7 名古屋 CLUB QUATTRO 17:30/18:00\n2027.2.8(月) 大阪 ROCKTOWN 17:30 18:00\n\n# メモ\n12/24 渋谷 WWW OPEN 18:00 START 18:30\n1/5 仙台 darwin', ref);
    expect(errors).toEqual([]);
    expect(rows.map((r) => [r.date, r.venue, r.open, r.start])).toEqual([
      ['2027-02-07', '名古屋 CLUB QUATTRO', '17:30', '18:00'],
      ['2027-02-08', '大阪 ROCKTOWN', '17:30', '18:00'],
      ['2027-12-24', '渋谷 WWW', '18:00', '18:30'],
      ['2028-01-05', '仙台 darwin', '', ''],
    ]);
  });
  it('カンマ・タブ区切り、全角数字', () => {
    const { rows } = parseTour('２/１４,福岡 BEAT STATION,18:00,18:30\n2/15\t熊本 B.9\t17:00\t17:30', ref);
    expect(rows.map((r) => [r.date, r.venue, r.open, r.start])).toEqual([
      ['2027-02-14', '福岡 BEAT STATION', '18:00', '18:30'],
      ['2027-02-15', '熊本 B.9', '17:00', '17:30'],
    ]);
  });
  it('少し前の日付(2か月以内)は今年のまま', () => {
    expect(parseTour('12/20 札幌', new Date(2027, 0, 2)).rows[0].date).toBe('2027-12-20');
    expect(parseTour('12/20 札幌', new Date(2026, 11, 30)).rows[0].date).toBe('2026-12-20');
  });
  it('読めない行は行番号つきで返す・上限', () => {
    const { rows, errors } = parseTour('名古屋\n2/30 大阪\n3/1', ref);
    expect(rows).toEqual([]);
    expect(errors.map((e) => e.line)).toEqual([1, 2, 3]);
    const many = parseTour(Array.from({ length: 35 }, (_, i) => `3/${(i % 28) + 1} 会場${i}`).join('\n'), ref);
    expect(many.rows).toHaveLength(TOUR_MAX);
    expect(many.errors).toHaveLength(5);
  });
  it('出演者・料金は引き継ぎ、時刻が無ければ元の時刻', () => {
    const e = base();
    const [a, b] = tourEvents(e, parseTour('2/7 名古屋 17:30/18:00\n2/8 大阪', ref).rows);
    expect(a).toMatchObject({ date: '2027-02-07', venue: '名古屋', area: '', open: '17:30', start: '18:00', acts: e.acts, adv: 2500 });
    expect(b).toMatchObject({ venue: '大阪', open: '18:30', start: '19:00' });
  });
});

describe('ZIP', () => {
  it('CRC32', () => {
    expect(crc32(new TextEncoder().encode('123456789'))).toBe(0xcbf43926);
  });
  it('unzip で展開でき、日本語名・重複名も扱える', () => {
    const enc = new TextEncoder();
    const z = makeZip([
      { name: 'a.png', data: enc.encode('hello') },
      { name: 'a.png', data: enc.encode('world') },
      { name: '告知.txt', data: enc.encode('ライブ') },
    ]);
    const dir = mkdtempSync(join(tmpdir(), 'kz-'));
    const f = join(dir, 't.zip');
    writeFileSync(f, z);
    const py = `import zipfile,sys\nz=zipfile.ZipFile(sys.argv[1])\nassert z.testzip() is None\nprint('|'.join(n+'='+z.read(n).decode() for n in z.namelist()))`;
    const out = execFileSync('python3', ['-I', '-c', py, f]).toString().trim();
    expect(out).toBe('a.png=hello|a-2.png=world|告知.txt=ライブ');
  });
});

describe('折り返し', () => {
  const m = (s: string) => [...s].length * 10; // 1文字 10px
  it('日本語は文字で折り、禁則を守る', () => {
    expect(wrapLines(m, 'あいうえお、かきくけこ', 50)).toEqual(['あいうえお、', 'かきくけこ']);
    expect(wrapLines(m, 'あいうえ「かきくけこ」', 50)).toEqual(['あいうえ', '「かきくけ', 'こ」']);
  });
  it('英単語は途中で切らない・長すぎる単語は割る', () => {
    expect(wrapLines(m, 'NIGHT CIRCUIT vol.7', 100)).toEqual(['NIGHT', 'CIRCUIT', 'vol.7']);
    expect(wrapLines(m, 'ABCDEFGHIJKLMNO', 50)).toEqual(['ABCDE', 'FGHIJ', 'KLMNO']);
  });
  it('行数の上限で「…」', () => {
    const l = wrapLines(m, 'あいうえおかきくけこさしすせそ', 50, 2);
    expect(l).toEqual(['あいうえお', 'かきくけ…']);
    expect(clipLine(m, 'あいうえおか', 40)).toBe('あいう…');
    expect(clipLine(m, 'あい', 40)).toBe('あい');
  });
});

describe('保存・ファイル名・配色', () => {
  it('保存データの復元と壊れたデータ', () => {
    const s = parseSaved(JSON.stringify({ event: base(), design: { size: 'story', template: 'neon', accent: '#ABCDEF', photoDim: 5 }, tour: '2/7 名古屋' }))!;
    expect(s.design).toEqual({ size: 'story', template: 'neon', accent: '#abcdef', photoDim: 0.9 });
    expect(s.event.title).toBe('NIGHT CIRCUIT vol.7');
    expect(parseSaved('{oops')).toBeNull();
    expect(sanitizeDesign({ size: 'huge', template: 'x', accent: 'red' })).toEqual(DEFAULT_DESIGN);
  });
  it('ファイル名', () => {
    expect(fileName('2027-01-24', 'square')).toBe('kokuchi-20270124-square.png');
    expect(fileName('', 'wide', 'nagoya club!')).toBe('kokuchi-tba-wide-nagoyaclub.png');
  });
  it('アクセント色の上の文字色', () => {
    expect(contrastOn('#ffffff')).toBe('#111111');
    expect(contrastOn('#ffb703')).toBe('#111111');
    expect(contrastOn('#9b5de5')).toBe('#ffffff');
    expect(contrastOn('#1a1a1a')).toBe('#ffffff');
  });
});

describe('ライセンスキー', () => {
  it('チェック文字つきの形式だけ通す', () => {
    const body = 'ABCD2345XYZ';
    const key = `KK-${body.slice(0, 4)}-${body.slice(4, 8)}-${body.slice(8)}${checkChar(body)}`;
    expect(isValidKey(key)).toBe(true);
    expect(isValidKey(key.toLowerCase())).toBe(true);
    expect(isValidKey(key.replace('KK-', 'NC-'))).toBe(false);
    expect(isValidKey('KK-AAAA-AAAA-AAAA')).toBe(isValidKey('KK-AAAA-AAAA-AAAA') && checkChar('AAAAAAAAAAA') === 'A');
    expect(activate('nope')).toBe(false);
  });
  it('keygen の出力が通る', () => {
    const keys = execFileSync('node', ['scripts/keygen.mjs', '20']).toString().trim().split('\n');
    expect(keys).toHaveLength(20);
    expect(keys.every(isValidKey)).toBe(true);
  });
});
