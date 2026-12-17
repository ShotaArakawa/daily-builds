import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { resolve } from 'node:path';
import type { Plugin } from 'vite';
import { defineConfig } from 'vitest/config';
import { PAGES, SITE, type PageDef } from './src/data/pages';

const esc = (s: string) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]!);

export function renderHead(p: PageDef): string {
  return `<title>${esc(p.title)}</title>
    <meta name="description" content="${esc(p.desc)}" />
    <link rel="canonical" href="${SITE}${p.path}" />
    <meta property="og:title" content="${esc(p.title)}" />
    <meta property="og:description" content="${esc(p.desc)}" />
    <meta property="og:url" content="${SITE}${p.path}" />`;
}

export function renderHero(p: PageDef): string {
  return `<h1 id="page-h1" data-instrument="${p.instrument}">${p.h1}</h1>
        <p class="lead">${p.lead}</p>`;
}

const wrap = (key: string, html: string) => `<!--v:${key}-->${html}<!--/v:${key}-->`;
const swap = (src: string, key: string, html: string) =>
  src.replace(new RegExp(`<!--v:${key}-->[\\s\\S]*?<!--/v:${key}-->`), () => wrap(key, html));

/** index.html の差し込み口を埋め、ビルド後に楽器ごとのページを書き出す */
function instrumentPages(): Plugin {
  let outDir = 'dist';
  const root = PAGES[0];
  return {
    name: 'tunetto-pages',
    configResolved(c) {
      outDir = resolve(c.root, c.build.outDir);
    },
    transformIndexHtml: {
      order: 'pre',
      handler: (html) =>
        html
          .replace('<!--@head-->', wrap('head', renderHead(root)))
          .replace('<!--@hero-->', wrap('hero', renderHero(root)))
          .replace('<!--@seo-->', wrap('seo', root.body)),
    },
    writeBundle() {
      const base = readFileSync(resolve(outDir, 'index.html'), 'utf8');
      for (const p of PAGES.slice(1)) {
        let html = swap(base, 'head', renderHead(p));
        html = swap(html, 'hero', renderHero(p));
        html = swap(html, 'seo', p.body);
        const dir = resolve(outDir, `.${p.path}`);
        mkdirSync(dir, { recursive: true });
        writeFileSync(resolve(dir, 'index.html'), html);
      }
    },
  };
}

export default defineConfig({
  plugins: [instrumentPages()],
  build: { outDir: 'dist' },
  test: { environment: 'node' },
});
