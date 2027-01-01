// ブラウザでの通し確認(開発用)。使い方: npm run build && npx vite preview --port 4173 & OUT=docs node scripts/e2e.mjs
import { execFileSync } from 'node:child_process';
import { readFileSync, writeFileSync, mkdtempSync } from 'node:fs';
import { createRequire } from 'node:module';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
const { chromium } = createRequire(import.meta.url)('playwright');
const BASE = process.env.BASE ?? 'http://localhost:4173';
const out = process.env.OUT ?? '.';
const tmp = mkdtempSync(join(tmpdir(), 'kokuchi-e2e-'));
const ok = (c, m) => { if (!c) { console.error('NG', m); process.exitCode = 1; } else console.log('OK', m); };

const browser = await chromium.launch();
const ctx = await browser.newContext({ acceptDownloads: true, permissions: ['clipboard-read', 'clipboard-write'], viewport: { width: 1280, height: 900 } });
const page = await ctx.newPage();
const errors = [];
page.on('console', (m) => m.type() === 'error' && errors.push(m.text()));
page.on('pageerror', (e) => errors.push(String(e)));
await page.addInitScript(() => { window.__ev = []; window.svc = (n) => window.__ev.push(n); });
await page.goto(BASE + '/');
await page.waitForTimeout(300);

const snap = () => page.evaluate(() => document.getElementById('preview').toDataURL());
const size = () => page.evaluate(() => { const c = document.getElementById('preview'); return `${c.width}x${c.height}`; });
const pngSize = (f) => { const b = readFileSync(f); return b.toString('ascii', 1, 4) === 'PNG' ? `${b.readUInt32BE(16)}x${b.readUInt32BE(20)}` : 'not png'; };
async function dl(sel) {
  const [d] = await Promise.all([page.waitForEvent('download'), page.click(sel)]);
  const f = join(tmp, d.suggestedFilename());
  await d.saveAs(f);
  return { name: d.suggestedFilename(), file: f };
}
const unzip = (f) => execFileSync('python3', ['-I', '-c', 'import zipfile,sys,struct\nz=zipfile.ZipFile(sys.argv[1])\nassert z.testzip() is None\nfor n in z.namelist():\n  b=z.read(n); print(n, "%dx%d" % struct.unpack(">II", b[16:24]))', f]).toString().trim().split('\n');

// 初回は例が入っている
ok((await page.inputValue('#f-title')) === 'NIGHT CIRCUIT vol.7', '初回は例が入る');
ok((await size()) === '1080x1080', '正方形 1080x1080');
ok((await page.inputValue('#post')).startsWith('【ライブ告知】'), 'X の告知文');
ok((await page.textContent('#post-count')).includes('/140'), 'X の文字数表示: ' + (await page.textContent('#post-count')));

// 入力 → プレビューと告知文が変わる
const s0 = await snap();
await page.fill('#f-title', 'NEW YEAR BASH');
await page.fill('#f-date', '2027-02-14');
await page.fill('#f-acts', '18:30 オープニングアクト\n19:10 ハルカゼ\n19:50 ミナモ\n20:30 NEON TAPE');
await page.waitForTimeout(100);
ok((await snap()) !== s0, '入力でプレビューが変わる');
const post = await page.inputValue('#post');
ok(post.includes('2/14(日)') && post.includes('「NEW YEAR BASH」') && post.includes('ミナモ は 19:50〜 の出番です'), '告知文に反映');

// サイズ
for (const [s, wh] of [['portrait', '1080x1350'], ['story', '1080x1920'], ['wide', '1200x675'], ['square', '1080x1080']]) {
  await page.click(`[data-size=${s}]`);
  await page.waitForTimeout(60);
  ok((await size()) === wh, `サイズ ${s} ${wh}`);
}

// 告知文のタブとコピー
await page.click('[data-post=insta]');
ok((await page.inputValue('#post')).includes('#ライブ告知'), 'Instagram の告知文');
await page.click('[data-post=line]');
ok((await page.inputValue('#post')).startsWith('ライブのお知らせです'), 'LINE の告知文');
await page.fill('#post', 'ライブのお知らせです!(自分で直した)');
await page.click('#b-copy');
ok((await page.evaluate(() => navigator.clipboard.readText())) === 'ライブのお知らせです!(自分で直した)', '書き換えた告知文をコピー');
await page.click('[data-post=x]');

// PNG 保存
let d = await dl('#b-png');
ok(d.name === 'kokuchi-20270214-square.png' && pngSize(d.file) === '1080x1080', 'PNG 保存 ' + d.name + ' ' + pngSize(d.file));
d = await dl('#b-zip');
const z = unzip(d.file);
ok(d.name === 'kokuchi-20270214.zip' && z.length === 4 && z.includes('kokuchi-20270214-story.png 1080x1920') && z.includes('kokuchi-20270214-wide.png 1200x675'), '4サイズ ZIP: ' + z.join(', '));

// Pro テンプレートはお試しで見られるが保存で案内
await page.click('[data-tpl=neon]');
await page.waitForTimeout(80);
ok((await page.textContent('#save-note')).includes('Pro'), 'Pro テンプレートの注意書き');
await page.click('#b-png');
ok(await page.isVisible('#pro-dlg'), '保存で Pro 案内');
ok((await page.textContent('#pro-reason')).includes('テンプレート'), '案内の理由');
await page.click('#pro-close');
await page.click('[data-tpl=paper]');

// アクセントカラー・背景写真
const s1 = await snap();
await page.click('#accents button[data-accent="#2ec4b6"]');
await page.waitForTimeout(60);
ok((await snap()) !== s1, 'アクセントカラーで変わる');
const photo = join(tmp, 'photo.png');
await page.evaluate(() => {
  const c = document.createElement('canvas'); c.width = 800; c.height = 600;
  const g = c.getContext('2d'); const gr = g.createLinearGradient(0, 0, 800, 600); gr.addColorStop(0, '#3366ff'); gr.addColorStop(1, '#ff9933'); g.fillStyle = gr; g.fillRect(0, 0, 800, 600);
  window.__photo = c.toDataURL('image/png');
});
writeFileSync(photo, Buffer.from((await page.evaluate(() => window.__photo)).split(',')[1], 'base64'));
const s2 = await snap();
await page.setInputFiles('#f-photo', photo);
await page.waitForTimeout(300);
ok((await snap()) !== s2 && (await page.isVisible('#dim-row')), '背景写真と暗さスライダー');

// 保存されて再読み込みでも残る(再読み込みで記録が消えるので先に取っておく)
const ev0 = await page.evaluate(() => window.__ev);
await page.reload();
await page.waitForTimeout(400);
ok((await page.inputValue('#f-title')) === 'NEW YEAR BASH' && (await page.inputValue('#f-date')) === '2027-02-14', '再読み込みで内容が残る');
ok(await page.isVisible('#b-photo-clear'), '背景写真も残る');
ok(await page.evaluate(() => document.querySelector('[data-tpl=paper]').classList.contains('on')), 'テンプレートも残る');
await page.click('#b-photo-clear');

// ツアー・ロゴは Pro
await page.fill('#f-tour', '2/7 名古屋 CLUB Q 17:30/18:00\n2/8 大阪 ROCKTOWN 17:30/18:00\nあいう\n2/14 渋谷 WWW');
ok((await page.textContent('#tour-status')).includes('3 公演') && (await page.textContent('#tour-status')).includes('3行目'), 'ツアーの読み取り: ' + (await page.textContent('#tour-status')));
await page.click('#b-tour-zip');
ok(await page.isVisible('#pro-dlg'), 'ツアーで Pro 案内');
await page.fill('#pro-key', 'KK-AAAA-BBBB-CCCC');
await page.click('#pro-activate');
ok((await page.textContent('#pro-msg')).includes('正しくありません'), '不正なキーを拒否');
const key = execFileSync('node', ['scripts/keygen.mjs', '1']).toString().trim();
await page.fill('#pro-key', key);
await page.click('#pro-activate');
ok((await page.textContent('#pro-msg')).includes('有効'), '正しいキーで Pro');
await page.click('#pro-close');
ok((await page.textContent('#pro-btn')) === 'Pro ✓' && (await page.isVisible('#credit-row')), 'Pro 表示・クレジット切替');

await page.click('[data-tpl=ticket]');
d = await dl('#b-png');
ok(pngSize(d.file) === '1080x1080', 'Pro テンプレートで保存できる');
d = await dl('#b-tour-zip');
const tz = unzip(d.file);
ok(tz.length === 3 && tz[0].startsWith('kokuchi-20270207-square-'), 'ツアー ZIP: ' + tz.join(', '));
d = await dl('#b-tour-png');
ok(d.name === 'kokuchi-20270207-square-schedule.png' && pngSize(d.file) === '1080x1080', '日程まとめ画像 ' + d.name);
if (out) {
  await page.click('[data-tpl=stage]');
  d = await dl('#b-tour-png');
  writeFileSync(join(out, 'tour.png'), readFileSync(d.file));
}

const logo = join(tmp, 'logo.png');
await page.evaluate(() => {
  const c = document.createElement('canvas'); c.width = 300; c.height = 120;
  const g = c.getContext('2d'); g.fillStyle = '#fff'; g.font = 'bold 80px sans-serif'; g.fillText('LOGO', 20, 95);
  window.__logo = c.toDataURL('image/png');
});
writeFileSync(logo, Buffer.from((await page.evaluate(() => window.__logo)).split(',')[1], 'base64'));
const s3 = await snap();
await page.setInputFiles('#f-logo', logo);
await page.waitForTimeout(300);
ok((await snap()) !== s3 && (await page.isVisible('#b-logo-clear')), 'Pro でロゴを入れられる');
await page.click('#b-logo-clear');

const ev = [...ev0, ...(await page.evaluate(() => window.__ev))];
ok(ev.includes('image_export') && ev.includes('text_copy') && ev.includes('tour_export'), '利用イベント: ' + [...new Set(ev)].join(','));

// 読みもの・robots・sitemap
for (const p of ['/guide/', '/size/', '/robots.txt', '/sitemap.xml', '/favicon.svg']) {
  const r = await page.request.get(BASE + p);
  ok(r.status() === 200, `${p} 200`);
}
ok((await (await page.request.get(BASE + '/sitemap.xml')).text()).includes('https://kokuchi.pages.dev/guide/'), 'sitemap に読みもの');

// スクリーンショット(例の内容で)
if (out) {
  await page.click('#b-sample');
  await page.click('[data-tpl=stage]');
  await page.click('#accents button[data-accent="#ff4d6d"]');
  await page.click('[data-size=portrait]');
  await page.evaluate(() => window.scrollTo(0, 0));
  await page.waitForTimeout(200);
  await page.screenshot({ path: join(out, 'screenshot.png') });
  // OGP 1200x630(横長の画像を切り抜き)
  await page.click('[data-size=wide]');
  await page.waitForTimeout(150);
  const ogp = await page.evaluate(() => {
    const src = document.getElementById('preview');
    const c = document.createElement('canvas'); c.width = 1200; c.height = 630;
    c.getContext('2d').drawImage(src, 0, 22, 1200, 630, 0, 0, 1200, 630);
    return c.toDataURL('image/png');
  });
  writeFileSync('public/ogp.png', Buffer.from(ogp.split(',')[1], 'base64'));
  for (const s of ['square']) {
    await page.click(`[data-size=${s}]`);
    await page.waitForTimeout(100);
    writeFileSync(join(out, `sample-${s}.png`), Buffer.from((await snap()).split(',')[1], 'base64'));
  }
}

// スマホ幅
const m = await browser.newContext({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2, isMobile: true, hasTouch: true });
const mp = await m.newPage();
mp.on('pageerror', (e) => errors.push(String(e)));
await mp.goto(BASE + '/');
await mp.waitForTimeout(400);
ok(await mp.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), 'スマホ幅で横スクロールなし');
ok(await mp.isVisible('#save-bar'), 'スマホで下に保存バー');
if (out) await mp.screenshot({ path: join(out, 'mobile.png') });
for (const p of ['/guide/', '/size/']) {
  await mp.goto(BASE + p);
  ok(await mp.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), `${p} スマホで横スクロールなし`);
}

ok(errors.length === 0, 'コンソールエラーなし ' + errors.join(' | '));
await browser.close();
