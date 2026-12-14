import type { Plugin } from 'vite';
import { defineConfig } from 'vitest/config';
import { GUIDES, type Guide } from './src/data/guides';

const SITE = 'https://kurabe.pages.dev';

const esc = (s: string) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]!);

const CSS = `body{margin:0;background:#121019;color:#f1eef8;font-family:'Hiragino Sans','Noto Sans JP','Yu Gothic',system-ui,sans-serif;line-height:1.8}
a{color:#b18cff}main{max-width:760px;margin:0 auto;padding:16px}header{padding:12px 16px;border-bottom:1px solid #2e2a3d}
header a{color:#f1eef8;text-decoration:none;font-weight:900}h1{font-size:1.4rem;line-height:1.5}h2{font-size:1.1rem;margin-top:28px}
code{background:#201c2c;padding:1px 6px;border-radius:4px}ul{padding-left:1.2em}
.cta{display:inline-block;background:#b18cff;color:#1b0f33;font-weight:800;padding:12px 18px;border-radius:12px;text-decoration:none;margin:16px 0}
table{border-collapse:collapse;width:100%;font-size:.9rem}th,td{border:1px solid #2e2a3d;padding:6px 8px;text-align:left}small{color:#aaa3bf}
footer{text-align:center;color:#aaa3bf;font-size:.8rem;padding:32px 16px}`;

function page(title: string, desc: string, path: string, body: string): string {
  return `<!doctype html>
<html lang="ja"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>${esc(title)}</title><meta name="description" content="${esc(desc)}">
<link rel="canonical" href="${SITE}${path}"><meta property="og:title" content="${esc(title)}">
<meta property="og:description" content="${esc(desc)}"><meta property="og:image" content="${SITE}/ogp.png">
<meta name="twitter:card" content="summary_large_image"><link rel="icon" href="/favicon.svg" type="image/svg+xml">
<style>${CSS}</style></head><body><header><a href="/">⇄ Kurabe</a> MIX聴き比べ</header><main>${body}</main>
<footer>© Kurabe · <a href="/">MIXを聴き比べる</a> · <a href="/guide/">ガイド一覧</a></footer></body></html>`;
}

function guidePage(g: Guide): string {
  const others = GUIDES.filter((x) => x.slug !== g.slug)
    .map((x) => `<li><a href="/guide/${x.slug}/">${esc(x.title)}</a></li>`)
    .join('');
  return page(
    `${g.title}|Kurabe`,
    g.desc,
    `/guide/${g.slug}/`,
    `<h1>${esc(g.title)}</h1>${g.body}<a class="cta" href="/">▶ 無料で MIX を聴き比べる</a><h2>ほかのガイド</h2><ul>${others}</ul>`,
  );
}

/** 読みものページをビルド時に生成する(sitemap.xml は public/ に置き、テストで一致を確認) */
function seoPages(): Plugin {
  return {
    name: 'kurabe-seo-pages',
    apply: 'build',
    generateBundle() {
      const emit = (fileName: string, source: string) => this.emitFile({ type: 'asset', fileName, source });
      for (const g of GUIDES) emit(`guide/${g.slug}/index.html`, guidePage(g));
      emit(
        'guide/index.html',
        page(
          'MIX聴き比べのガイド|LUFS・リファレンス曲・A/B比較のコツ|Kurabe',
          'MIXの聴き比べ方、LUFS(ラウドネス)の意味と配信サービスの目安、リファレンス曲の使い方など、宅録・歌ってみたMIXのためのガイド一覧。',
          '/guide/',
          `<h1>MIX聴き比べのガイド</h1><ul>${GUIDES.map((g) => `<li><a href="/guide/${g.slug}/">${esc(g.title)}</a><br><small>${esc(g.desc)}</small></li>`).join('')}</ul><a class="cta" href="/">▶ MIX を聴き比べる</a>`,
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
