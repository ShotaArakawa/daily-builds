import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { PAGES, SITE } from '../src/data/pages';
import { INSTRUMENTS } from '../src/music/tunings';

describe('サイト', () => {
  it('public/sitemap.xml に全ページが載っている', () => {
    const xml = readFileSync(new URL('../public/sitemap.xml', import.meta.url), 'utf8');
    for (const p of PAGES) expect(xml).toContain(`<loc>${SITE}${p.path}</loc>`);
    expect(xml.match(/<loc>/g)).toHaveLength(PAGES.length);
  });
  it('ページのパスは重複せず、タイトルと説明文の長さが検索結果向き', () => {
    expect(new Set(PAGES.map((p) => p.path)).size).toBe(PAGES.length);
    for (const p of PAGES) {
      expect(p.title.length).toBeLessThanOrEqual(60);
      expect(p.desc.length).toBeGreaterThan(60);
      expect(p.desc.length).toBeLessThanOrEqual(140);
      expect(INSTRUMENTS.some((i) => i.id === p.instrument)).toBe(true);
    }
  });
  it('index.html に差し込み口と楽器タブがある', () => {
    const html = readFileSync(new URL('../index.html', import.meta.url), 'utf8');
    for (const k of ['head', 'hero', 'seo']) expect(html).toContain(`<!--@${k}-->`);
    for (const i of INSTRUMENTS) expect(html).toContain(`data-inst="${i.id}"`);
  });
  it('deploy.json は pages + portfolio', () => {
    const d = JSON.parse(readFileSync(new URL('../deploy.json', import.meta.url), 'utf8'));
    expect(d.type).toBe('pages');
    expect(d.name).toBe('tunetto');
    expect(d.portfolio.slug).toBe('tunetto');
    expect(d.portfolio.category).toBe('tool');
  });
});
