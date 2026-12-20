import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { estimate, extraMinutes, MARKET, marketRange, parseDuration, type Job } from '../src/core/estimate';
import { buildRequestText, defaultForm, type Mixer } from '../src/core/request';
import { buildHash, decodeForm, decodeMixer, encodeForm, encodeMixer, parseHash } from '../src/core/share';
import { checkChar, isValidKey } from '../src/pro';

const job = (o: Partial<Job> = {}): Job => ({
  lengthSec: 240, mainTracks: 1, harmonyTracks: 0, pitch: 'none', timing: false, inst: '2mix', short: false, deadline: 'normal', ...o,
});

describe('estimate', () => {
  it('最小構成は基本料金だけ', () => {
    const e = estimate(job(), MARKET[1]);
    expect(e.lines).toHaveLength(1);
    expect(e.total).toBe(8000);
  });

  it('ハモり・メイン追加は本数分', () => {
    const e = estimate(job({ mainTracks: 2, harmonyTracks: 3 }), MARKET[1]);
    expect(e.total).toBe(8000 + 3000 + 3000);
  });

  it('ピッチ補正はメイン1+ハモり0.5の単位で増える', () => {
    const e = estimate(job({ harmonyTracks: 2, pitch: 'light' }), MARKET[1]);
    const pitch = e.lines.find((l) => l.label.startsWith('ピッチ'))!;
    expect(pitch.amount).toBe(2000 * 2); // 1 + 2*0.5 = 2 単位
    expect(estimate(job({ pitch: 'full' }), MARKET[1]).total).toBe(13000);
  });

  it('5分超は始まった1分ごとに割増', () => {
    expect(extraMinutes(300)).toBe(0);
    expect(extraMinutes(301)).toBe(1);
    expect(extraMinutes(420)).toBe(2);
    const e = estimate(job({ lengthSec: 330 }), MARKET[1]);
    expect(e.lines.at(-1)!.amount).toBe(800);
    expect(e.total).toBe(9000); // 8800 を 500 円単位で切り上げ
  });

  it('納期の割増は小計に掛かる', () => {
    expect(estimate(job({ deadline: 'rush' }), MARKET[1]).total).toBe(10500); // 8000*1.3=10400 → 10500
    expect(estimate(job({ deadline: 'express' }), MARKET[1]).total).toBe(12000);
  });

  it('相場は3段階で単調に高くなる', () => {
    const r = marketRange(job({ harmonyTracks: 4, pitch: 'full', timing: true, inst: 'stems', short: true, deadline: 'rush', lengthSec: 400 }));
    expect(r).toHaveLength(3);
    expect(r[0].total).toBeLessThan(r[1].total);
    expect(r[1].total).toBeLessThan(r[2].total);
    // 3段階とも同じ明細の並び(表にするため)
    expect(r.map((e) => e.lines.map((l) => l.label))).toEqual([r[0].lines.map((l) => l.label), r[0].lines.map((l) => l.label), r[0].lines.map((l) => l.label)]);
  });

  it('おかしな本数は範囲に丸める', () => {
    const e = estimate(job({ mainTracks: 0, harmonyTracks: -3 }), MARKET[0]);
    expect(e.total).toBe(3000);
    expect(estimate(job({ harmonyTracks: 999 }), MARKET[0]).lines[1].label).toContain('×40');
  });
});

describe('parseDuration', () => {
  it.each([
    ['3:45', 225],
    ['3：45', 225],
    ['０4:10', 250],
    ['4分', 240],
    ['4分30秒', 270],
    ['200', 200],
  ])('%s → %d', (s, v) => expect(parseDuration(s)).toBe(v));
  it('読めないものは NaN', () => {
    expect(parseDuration('3:75')).toBeNaN();
    expect(parseDuration('abc')).toBeNaN();
  });
});

describe('request text', () => {
  const f = { ...defaultForm(), title: '夜に駆ける', original: 'YOASOBI', singer: 'みお', bpm: '130', key: '+2', notes: 'サビはリバーブ深め\n・ハモり控えめ', materials: ['dry'] };

  it('必要な項目が全部入る', () => {
    const t = buildRequestText(f);
    for (const s of ['【MIX 依頼書】夜に駆ける', '原曲: YOASOBI', 'BPM: 130', 'キー: +2', 'みおと申します', 'ハモり・コーラス: 2本', '・サビはリバーブ深め', '・ハモり控えめ', '☑ ボーカルはエフェクトなし', '☐ 全トラック', '予算の目安(相場)']) {
      expect(t).toContain(s);
    }
  });

  it('MIX 師の料金表があればその金額', () => {
    const m: Mixer = { name: 'リン', contact: '', message: '', logo: '', table: { ...MARKET[0], base: 5000 }, pro: true };
    const t = buildRequestText(f, m);
    expect(t).toContain('リン 様');
    expect(t).toMatch(/リンさんの料金表で計算\): ¥[\d,]+/);
  });
});

describe('share URL', () => {
  it('依頼書は往復できる', () => {
    const f = { ...defaultForm(), title: 'テスト🎤', notes: '改行\nあり', refUrl: 'https://example.com/a?b=1', materials: ['dry', 'peak'] };
    expect(decodeForm(encodeForm(f))).toEqual(f);
  });

  it('外から来た値は検証される', () => {
    const bad = btoa(JSON.stringify({ title: 1, refUrl: 'javascript:alert(1)', mainTracks: 99, pitch: 'x', materials: ['dry', 'evil'], dueDate: '2026/1/1' }));
    const f = decodeForm(bad)!;
    expect(f.title).toBe('');
    expect(f.refUrl).toBe('');
    expect(f.mainTracks).toBe(8);
    expect(f.pitch).toBe('light');
    expect(f.materials).toEqual(['dry']);
    expect(f.dueDate).toBe('');
    expect(decodeForm('!!!')).toBeNull();
  });

  it('無料版の MIX 師フォームには料金表・ロゴが入らない', () => {
    const m: Mixer = { name: 'リン', contact: '@rin', message: 'よろしく', logo: 'https://x/y.png', table: MARKET[2], pro: false };
    const d = decodeMixer(encodeMixer(m))!;
    expect(d.table).toBeNull();
    expect(d.logo).toBe('');
    expect(d.name).toBe('リン');
  });

  it('Pro の MIX 師フォームは料金表ごと往復', () => {
    const m: Mixer = { name: 'リン', contact: '@rin', message: '', logo: 'https://x.example/y.png', table: { ...MARKET[1], base: 12345 }, pro: true };
    const { mixer, form } = parseHash(buildHash(m, defaultForm()));
    expect(mixer).toEqual(m);
    expect(form).toEqual(defaultForm());
  });
});

describe('license', () => {
  it('チェック文字が合うキーだけ通る', () => {
    const body = 'ABCDEFGHJKL';
    const s = body + checkChar(body);
    const key = `MR-${s.slice(0, 4)}-${s.slice(4, 8)}-${s.slice(8)}`;
    expect(isValidKey(key)).toBe(true);
    expect(isValidKey(key.toLowerCase())).toBe(true);
    expect(isValidKey(key.replace(/.$/, s.at(-1) === 'A' ? 'B' : 'A'))).toBe(false);
    expect(isValidKey(key.replace('MR-', 'TN-'))).toBe(false);
  });
});

describe('site', () => {
  it('robots と sitemap が公開URLを指している', () => {
    expect(readFileSync('public/robots.txt', 'utf8')).toContain('https://mixirai.pages.dev/sitemap.xml');
    const sm = readFileSync('public/sitemap.xml', 'utf8');
    for (const p of ['/', '/souba/', '/kakikata/', '/sozai/']) expect(sm).toContain(`https://mixirai.pages.dev${p}<`);
  });
});
