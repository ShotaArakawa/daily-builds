import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { GUIDES } from '../src/data/guides';
import { isValidKey } from '../src/pro';

describe('sitemap', () => {
  it('public/sitemap.xml にトップ・ガイド全ページが載っている', () => {
    const xml = readFileSync(new URL('../public/sitemap.xml', import.meta.url), 'utf8');
    for (const p of ['/', '/guide/', ...GUIDES.map((g) => `/guide/${g.slug}/`)]) {
      expect(xml).toContain(`<loc>https://keytempo.pages.dev${p}</loc>`);
    }
  });

  it('キャメロット表に 24 キーが並ぶ', () => {
    const body = GUIDES.find((g) => g.slug === 'camelot')!.body;
    expect(body.match(/<tr><td>/g)).toHaveLength(12);
    expect(body).toContain('<b>8A</b></td><td>Aマイナー');
    expect(body).toContain('<b>8B</b></td><td>Cメジャー');
  });
});

describe('Pro ライセンス', () => {
  it('形式とチェック文字を確認する', () => {
    expect(isValidKey('KT-AAAA-AAAA-AAAA')).toBe(false);
    expect(isValidKey('ST-AAAA-AAAA-AAAA')).toBe(false);
    expect(isValidKey('nonsense')).toBe(false);
    expect(isValidKey('KT-5CZP-HATM-QQSD')).toBe(true);
    expect(isValidKey(' kt-6sa5-wwdp-cpj9 ')).toBe(true);
  });
});
