import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { fallbackInfo, sitePosts, xLength } from '../src/copy';
import { loadServices, loadServicesFromFiles, pickService, type Override } from '../src/select';

const real = loadServicesFromFiles(new URL('../../deployed.json', import.meta.url).pathname, new URL('../services.json', import.meta.url).pathname);

function dates(from: string, days: number): string[] {
  const t0 = Date.parse(from + 'T00:00:00Z');
  return Array.from({ length: days }, (_, i) => new Date(t0 + i * 86_400_000).toISOString().slice(0, 10));
}

describe('サービスの選び方', () => {
  it('deployed.json の Web サービスが候補になる', () => {
    expect(real.length).toBeGreaterThanOrEqual(2);
    expect(real.some((s) => s.kind === 'chordroll')).toBe(true);
    expect(real.every((s) => /^https:\/\//.test(s.url))).toBe(true);
  });
  it('N日で全サービスに1回ずつ順番が回る', () => {
    const picked = dates('2026-12-07', real.length).map((d) => pickService(real, d).key);
    expect(new Set(picked).size).toBe(real.length);
  });
  it('SERVICE 指定と不正な指定', () => {
    expect(pickService(real, '2026-12-07', 'ext-it-quiz').key).toBe('ext-it-quiz');
    expect(pickService(real, '2026-12-07', 'it-quiz').key).toBe('ext-it-quiz');
    expect(() => pickService(real, '2026-12-07', 'nope')).toThrow();
  });
  it('VST や URL なし、skip は除外', () => {
    const s = loadServices(
      {
        a: { kind: 'web', url: 'https://a.pages.dev' },
        b: { kind: 'vst' },
        c: { kind: 'web' },
        d: { kind: 'web', url: 'https://d.pages.dev' },
      },
      { d: { skip: true } as Override },
    );
    expect(s.map((x) => x.key)).toEqual(['a']);
  });
});

describe('投稿文', () => {
  const overrides = JSON.parse(readFileSync(new URL('../services.json', import.meta.url), 'utf8'));
  it('全サービスで X 280字以内・YouTube タイトル100字以内', () => {
    for (const s of real.filter((x) => x.kind === 'site')) {
      const base = fallbackInfo({ title: s.title, description: s.description, url: s.url, pageTitle: 'テスト用のとても長いページタイトル|サブタイトル', pageDescription: 'あ'.repeat(200) });
      const o = overrides[s.key] ?? {};
      const info = { ...base, hook: o.hook ?? base.hook, points: o.points ?? base.points, hashtags: o.hashtags ?? base.hashtags };
      const p = sitePosts(info);
      expect(xLength(p.x)).toBeLessThanOrEqual(280);
      expect(p.x).toContain(s.url);
      expect(p.youtubeTitle.length).toBeLessThanOrEqual(100);
      expect(p.youtubeDescription).toContain(s.url);
    }
  });
  it('タイトルが無いときはページの title から作る', () => {
    const i = fallbackInfo({ url: 'https://shift-image.pages.dev', pageTitle: 'シフト表メーカー | 無料' });
    expect(i.title).toBe('シフト表メーカー');
    expect(fallbackInfo({ url: 'https://shift-image.pages.dev' }).title).toBe('shift-image');
  });
});
