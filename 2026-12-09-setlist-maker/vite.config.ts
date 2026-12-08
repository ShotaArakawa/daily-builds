import type { Plugin } from 'vite';
import { defineConfig } from 'vitest/config';
import { GUIDES, type Guide } from './src/data/guides';

const SITE = 'https://setori.pages.dev';

const esc = (s: string) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]!);

const CSS = `body{margin:0;background:#121018;color:#f4f0fc;font-family:'Hiragino Sans','Noto Sans JP','Yu Gothic',system-ui,sans-serif;line-height:1.8}
a{color:#ff5d8f}main{max-width:760px;margin:0 auto;padding:16px}header{padding:12px 16px;border-bottom:1px solid #322b44}
header a{color:#f4f0fc;text-decoration:none;font-weight:900}h1{font-size:1.4rem;line-height:1.5}h2{font-size:1.1rem;margin-top:28px}
code{background:#1c1826;padding:1px 6px;border-radius:4px}ul{padding-left:1.2em}
.cta{display:inline-block;background:#ff5d8f;color:#1a0a12;font-weight:800;padding:12px 18px;border-radius:12px;text-decoration:none;margin:16px 0}
footer{text-align:center;color:#a59cc0;font-size:.8rem;padding:32px 16px}`;

function page(title: string, desc: string, path: string, body: string): string {
  return `<!doctype html>
<html lang="ja"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>${esc(title)}</title><meta name="description" content="${esc(desc)}">
<link rel="canonical" href="${SITE}${path}"><meta property="og:title" content="${esc(title)}">
<meta property="og:description" content="${esc(desc)}"><meta property="og:image" content="${SITE}/ogp.png">
<meta name="twitter:card" content="summary_large_image"><link rel="icon" href="/favicon.svg" type="image/svg+xml">
<style>${CSS}</style></head><body><header><a href="/">♪ Setori</a> セトリメーカー</header><main>${body}</main>
<footer>© Setori · <a href="/">セトリを作る</a> · <a href="/guide/">ガイド一覧</a></footer></body></html>`;
}

function guidePage(g: Guide): string {
  const others = GUIDES.filter((x) => x.slug !== g.slug)
    .map((x) => `<li><a href="/guide/${x.slug}/">${esc(x.title)}</a></li>`)
    .join('');
  return page(
    `${g.title}|Setori`,
    g.desc,
    `/guide/${g.slug}/`,
    `<h1>${esc(g.title)}</h1>${g.body}<a class="cta" href="/">▶ 無料でセトリを作る</a><h2>ほかのガイド</h2><ul>${others}</ul>`,
  );
}

/** 読みものページをビルド時に生成する(sitemap.xml は public/ に置き、テストで一致を確認) */
function seoPages(): Plugin {
  return {
    name: 'setori-seo-pages',
    apply: 'build',
    generateBundle() {
      const emit = (fileName: string, source: string) => this.emitFile({ type: 'asset', fileName, source });
      for (const g of GUIDES) emit(`guide/${g.slug}/index.html`, guidePage(g));
      emit(
        'guide/index.html',
        page(
          'ライブ準備のガイド|セトリの決め方・足元セトリ・配信チャプター|Setori',
          'ライブのセトリの決め方、ステージ足元用セトリの作り方、ライブ配信アーカイブのチャプターのつけ方など、ライブ準備のガイド一覧。',
          '/guide/',
          `<h1>ライブ準備のガイド</h1><ul>${GUIDES.map((g) => `<li><a href="/guide/${g.slug}/">${esc(g.title)}</a><br><small>${esc(g.desc)}</small></li>`).join('')}</ul><a class="cta" href="/">▶ セトリを作る</a>`,
        ),
      );
    },
  };
}

export default defineConfig({
  plugins: [seoPages()],
  build: { outDir: 'dist' },
  test: { environment: 'node' },
});
