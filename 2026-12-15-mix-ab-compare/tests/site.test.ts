import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { GUIDES } from '../src/data/guides';

describe('サイト', () => {
  it('public/sitemap.xml にトップ・ガイド全ページが載っている', () => {
    const xml = readFileSync(new URL('../public/sitemap.xml', import.meta.url), 'utf8');
    const pages = ['/', '/guide/', ...GUIDES.map((g) => `/guide/${g.slug}/`)];
    for (const p of pages) expect(xml).toContain(`<loc>https://kurabe.pages.dev${p}</loc>`);
    expect(xml.match(/<loc>/g)).toHaveLength(pages.length);
  });
  it('トップページからガイドへリンクしている', () => {
    const html = readFileSync(new URL('../index.html', import.meta.url), 'utf8');
    for (const g of GUIDES) expect(html).toContain(`href="/guide/${g.slug}/"`);
  });
  it('deploy.json は pages + portfolio', () => {
    const d = JSON.parse(readFileSync(new URL('../deploy.json', import.meta.url), 'utf8'));
    expect(d.type).toBe('pages');
    expect(d.name).toBe('kurabe');
    expect(d.portfolio.slug).toBe('kurabe');
  });
});
