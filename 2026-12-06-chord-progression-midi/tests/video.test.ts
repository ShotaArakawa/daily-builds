import { describe, expect, it } from 'vitest';
import { loopCount, loopSeconds, planFor, postsFor } from '../src/video/plan';
import { SAMPLE_RATE, renderAudio, toWav } from '../src/video/synth';
import { parseProgression } from '../src/theory';

/** X の文字数(全角=2、URL=23 として概算) */
function xLength(text: string): number {
  const urls = text.match(/https?:\/\/\S+/g) ?? [];
  let rest = text;
  for (const u of urls) rest = rest.replace(u, '');
  return urls.length * 23 + [...rest].reduce((a, c) => a + (c.charCodeAt(0) > 0x10ff ? 2 : 1), 0);
}

function dates(from: string, days: number): string[] {
  const t0 = Date.parse(from + 'T00:00:00Z');
  return Array.from({ length: days }, (_, i) => new Date(t0 + i * 86_400_000).toISOString().slice(0, 10));
}

describe('毎日の動画プラン', () => {
  it('1年分すべて作れて、長さ・投稿文が制限内', () => {
    for (const d of dates('2026-12-07', 366)) {
      const p = planFor(d);
      expect(p.names.length).toBeGreaterThan(0);
      const sec = loopSeconds(p) * loopCount(p) + 2.6;
      expect(sec).toBeGreaterThanOrEqual(12);
      expect(sec).toBeLessThanOrEqual(35);
      const posts = postsFor(p);
      expect(xLength(posts.x)).toBeLessThanOrEqual(280);
      expect(posts.youtubeTitle.length).toBeLessThanOrEqual(100);
      expect(posts.tiktok.length).toBeLessThanOrEqual(2200);
      expect(posts.x).toContain(p.url);
    }
  });
  it('同じ日付なら同じ内容、連続した日は別の内容', () => {
    expect(planFor('2026-12-07')).toEqual(planFor('2026-12-07'));
    const week = dates('2026-12-07', 7).map((d) => planFor(d).names.join());
    expect(new Set(week).size).toBeGreaterThanOrEqual(6);
  });
  it('不正な日付は例外', () => {
    expect(() => planFor('2026/12/07')).toThrow();
  });
});

describe('音声', () => {
  it('長さとWAVヘッダ', () => {
    const steps = parseProgression('I V VIm IV');
    const a = renderAudio(steps, { key: 0, tempo: 120, loops: 2, tail: 2 });
    expect(a.length).toBe(Math.ceil((16 * 0.5 * 2 + 2) * SAMPLE_RATE));
    const peak = a.reduce((m, v) => Math.max(m, Math.abs(v)), 0);
    expect(peak).toBeGreaterThan(0.8);
    expect(peak).toBeLessThanOrEqual(0.9);
    const w = toWav(a);
    expect(String.fromCharCode(...w.slice(0, 4))).toBe('RIFF');
    expect(String.fromCharCode(...w.slice(8, 12))).toBe('WAVE');
    expect(w.length).toBe(44 + a.length * 2);
  });
});
