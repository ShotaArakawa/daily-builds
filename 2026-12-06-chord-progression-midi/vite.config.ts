import type { Plugin } from 'vite';
import { defineConfig } from 'vitest/config';
import { FAMOUS, type Famous } from './src/data/famous';
import { encodeState } from './src/state';
import { KEY_NAMES, chordName, parseProgression, romanLabel } from './src/theory';

const SITE = 'https://chordroll.pages.dev';

const esc = (s: string) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]!);

const CSS = `body{margin:0;background:#14121f;color:#f1eefb;font-family:'Hiragino Sans','Noto Sans JP','Yu Gothic',system-ui,sans-serif;line-height:1.7}
a{color:#f5d76e}main{max-width:820px;margin:0 auto;padding:16px}header{padding:12px 16px;border-bottom:1px solid #322d4a}
header a{color:#f1eefb;text-decoration:none;font-weight:800}h1{font-size:1.4rem}h2{font-size:1.1rem;margin-top:28px}
.chips{display:flex;flex-wrap:wrap;gap:8px}.chip{background:#1f1c30;border:1px solid #322d4a;border-radius:12px;padding:10px 14px;text-align:center;min-width:80px}
.chip b{display:block;font-size:1.3rem}.chip span{color:#f5d76e;font-size:.85rem}
.cta{display:inline-block;background:#f5d76e;color:#2a2110;font-weight:800;padding:12px 18px;border-radius:12px;text-decoration:none;margin:12px 0}
table{border-collapse:collapse;width:100%;font-size:.9rem}th,td{border-bottom:1px solid #322d4a;padding:6px 8px;text-align:left}
th{color:#a49dc4;font-weight:500}.wrap{overflow-x:auto}ul.list{padding-left:1.2em}footer{text-align:center;color:#a49dc4;font-size:.8rem;padding:32px 16px}`;

function page(title: string, desc: string, path: string, body: string): string {
  return `<!doctype html>
<html lang="ja"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>${esc(title)}</title><meta name="description" content="${esc(desc)}">
<link rel="canonical" href="${SITE}${path}"><meta property="og:title" content="${esc(title)}">
<meta property="og:description" content="${esc(desc)}"><meta property="og:image" content="${SITE}/ogp.png">
<meta name="twitter:card" content="summary_large_image"><link rel="icon" href="/favicon.svg" type="image/svg+xml">
<style>${CSS}</style></head><body><header><a href="/">♪ ChordRoll</a> コード進行メーカー</header><main>${body}</main>
<footer>© ChordRoll · <a href="/">コード進行を自動生成する</a> · <a href="/progressions/">定番コード進行の一覧</a></footer></body></html>`;
}

function famousPage(f: Famous): string {
  const steps = parseProgression(f.p);
  const chips = steps
    .map((s) => `<div class="chip"><b>${esc(chordName(s.chord, 0))}</b><span>${esc(romanLabel(s.chord))}</span></div>`)
    .join('');
  const rows = KEY_NAMES.map((k, key) => {
    const link = '/#' + encodeState({ key, tempo: f.tempo, genre: f.genre, steps });
    return `<tr><th>${k}</th><td>${steps.map((s) => esc(chordName(s.chord, key))).join(' → ')}</td><td><a href="${esc(link)}">試聴</a></td></tr>`;
  }).join('');
  const appLink = '/#' + encodeState({ key: 0, tempo: f.tempo, genre: f.genre, steps });
  const others = FAMOUS.filter((x) => x.slug !== f.slug)
    .map((x) => `<li><a href="/progressions/${x.slug}/">${esc(x.name)}(${esc(x.alias)})</a></li>`)
    .join('');
  const body = `<h1>${esc(f.name)}(${esc(f.alias)})のコード進行</h1>
<p>${esc(f.desc)}</p>
<h2>度数とコード(キーC)</h2><div class="chips">${chips}</div>
<a class="cta" href="${esc(appLink)}">▶ この進行を試聴・MIDIでダウンロード</a>
<h2>アレンジのコツ</h2><p>${esc(f.tips)}</p>
<h2>全12キーのコード表</h2><div class="wrap"><table><thead><tr><th>キー</th><th>コード</th><th></th></tr></thead><tbody>${rows}</tbody></table></div>
<h2>ほかの定番コード進行</h2><ul class="list">${others}</ul>`;
  return page(
    `${f.name}とは?コード・度数・全12キー一覧|ChordRoll`,
    `${f.name}(${f.alias})のコード進行を度数とキー別のコード表で解説。${f.desc.slice(0, 50)}ブラウザで試聴してMIDIでダウンロードできます。`,
    `/progressions/${f.slug}/`,
    body,
  );
}

function indexPage(): string {
  const items = FAMOUS.map((f) => {
    const names = parseProgression(f.p).map((s) => esc(chordName(s.chord, 0))).join(' → ');
    return `<li><a href="/progressions/${f.slug}/"><b>${esc(f.name)}</b></a>(${esc(f.alias)})<br><small>${names}</small></li>`;
  }).join('');
  return page(
    '定番コード進行一覧|王道進行・小室進行・丸サ進行など|ChordRoll',
    'J-POP・ボカロ・シティポップ・ジャズでよく使われる定番コード進行の一覧。度数とキー別コード表つきで、試聴・MIDIダウンロードもできます。',
    '/progressions/',
    `<h1>定番コード進行一覧</h1><p>よく使われるコード進行を度数(ローマ数字)とキーC のコードでまとめました。各ページで全12キーのコード表と試聴ができます。</p><ul class="list">${items}</ul>
<p><a class="cta" href="/">自分だけのコード進行を自動生成する</a></p>`,
  );
}

/** 検索流入用の静的ページと sitemap.xml をビルド時に生成する */
function seoPages(): Plugin {
  return {
    name: 'chordroll-seo-pages',
    apply: 'build',
    generateBundle() {
      const emit = (fileName: string, source: string) => this.emitFile({ type: 'asset', fileName, source });
      emit('progressions/index.html', indexPage());
      for (const f of FAMOUS) emit(`progressions/${f.slug}/index.html`, famousPage(f));
      const urls = ['/', '/progressions/', ...FAMOUS.map((f) => `/progressions/${f.slug}/`)];
      emit(
        'sitemap.xml',
        `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${urls
          .map((u) => `  <url><loc>${SITE}${u}</loc></url>`)
          .join('\n')}\n</urlset>\n`,
      );
    },
  };
}

export default defineConfig({
  plugins: [seoPages()],
  build: { outDir: 'dist' },
  test: { environment: 'node' },
});
