// ブラウザでの通し確認(開発用)。使い方: npm run build && npx vite preview --port 4173 & node scripts/e2e.mjs
import { createRequire } from 'node:module';
const { chromium } = createRequire(import.meta.url)('playwright');
const BASE = process.env.BASE ?? 'http://localhost:4173';
const out = process.env.OUT ?? '.';
const ok = (c, m) => { if (!c) { console.error('NG', m); process.exitCode = 1; } else console.log('OK', m); };

const browser = await chromium.launch();
const ctx = await browser.newContext({ acceptDownloads: true, permissions: ['clipboard-read', 'clipboard-write'] });
const page = await ctx.newPage();
const errors = [];
page.on('console', (m) => m.type() === 'error' && errors.push(m.text()));
page.on('pageerror', (e) => errors.push(String(e)));
await page.addInitScript(() => { window.__ev = []; window.svc = (n) => window.__ev.push(n); });
await page.goto(BASE + '/');

// 既定値: 2500円・ノルマ20・超過50%・12人・4人・ドリンク600・経費10000・物販300×60%
ok((await page.textContent('#r-per')) === '¥7,560', '既定値の1人あたり持ち出し ' + (await page.textContent('#r-per')));
ok((await page.textContent('#r-label')).includes('持ち出し'), '持ち出し表示');
ok((await page.textContent('#r-be')).includes('黒字ライン'), '黒字ライン表示: ' + (await page.textContent('#r-be')));

await page.fill('#f-audience', '20');
ok((await page.textContent('#r-per')) === '¥2,200', '20人で1人 ' + (await page.textContent('#r-per')));
ok((await page.inputValue('#f-audience-range')) === '20', 'スライダー連動');
await page.fill('#f-audience-range', '40');
await page.dispatchEvent('#f-audience-range', 'input');
ok((await page.inputValue('#f-audience')) === '40', 'スライダー→数値');
ok((await page.textContent('#r-label')).includes('受け取り'), '40人で受け取り表示');

await page.selectOption('#f-backmode', 'none');
ok(await page.isHidden('#f-backfrom'), 'バックなしで項目が隠れる');
await page.selectOption('#f-backmode', 'fixed');
ok((await page.inputValue('#f-backvalue')) === '500', '1枚○円に切替で 500');
await page.click('#b-backfirst');
ok((await page.inputValue('#f-backfrom')) === '1', '1枚目からボタン');

await page.click('#b-addcost');
const rows = page.locator('#costs .cost');
ok((await rows.count()) === 4, '経費行の追加');
await rows.nth(3).locator('.c-label').fill('高速代');
await rows.nth(3).locator('.c-amount').fill('3200');
await page.fill('#f-title', '12/27 下北沢');
const per1 = await page.textContent('#r-per');
ok((await page.locator('#r-table tbody tr').count()) > 3, '早見表');
ok((await page.locator('#r-chart svg path').count()) === 1, 'グラフ');

// 共有URL → 別タブで同じ結果
await page.click('#b-share');
const url = page.url();
ok(url.includes('#s='), '共有URLがアドレスに入る');
const clip = await page.evaluate(() => navigator.clipboard.readText());
ok(clip === url, '共有URLをコピー');
const p2 = await ctx.newPage();
await p2.goto(url);
ok((await p2.textContent('#r-per')) === per1 && (await p2.inputValue('#f-title')) === '12/27 下北沢', '共有URLを別タブで再現');
ok((await p2.locator('#costs .cost').count()) === 4, '共有URLで経費行も再現');
await p2.close();

await page.click('#b-text');
const text = await page.evaluate(() => navigator.clipboard.readText());
ok(text.startsWith('【12/27 下北沢】') && text.includes('#s='), 'まとめ文コピー');

const [dl] = await Promise.all([page.waitForEvent('download'), page.click('#b-image')]);
const pngPath = `${out}/card.png`;
await dl.saveAs(pngPath);
const fs = await import('node:fs');
const head = fs.readFileSync(pngPath).subarray(1, 4).toString();
ok(head === 'PNG', '画像で保存(PNG)');

// 公演の記録: 無料は3件まで
for (const d of ['2026-01-10', '2026-03-03', '2026-12-27']) {
  await page.fill('#f-date', d);
  await page.click('#b-save');
}
ok((await page.locator('#shows tbody tr').count()) === 3, '3公演を記録');
ok((await page.locator('#years .year').count()) === 1, '年間収支');
await page.fill('#f-date', '2026-12-28');
await page.click('#b-save');
ok(await page.isVisible('#pro-dialog'), '4件目で Pro 案内');
await page.click('#pro-dialog button[value=close]');
await page.click('#b-csv');
ok(await page.isVisible('#pro-dialog'), 'CSV は Pro 案内');
const key = (await import('node:child_process')).execSync('node scripts/keygen.mjs 1').toString().trim();
await page.fill('#pro-key', 'NC-AAAA-AAAA-AAAA');
await page.click('#pro-activate');
ok((await page.textContent('#pro-msg')).includes('正しくありません'), '不正キーは拒否');
await page.fill('#pro-key', key);
await page.click('#pro-activate');
ok((await page.textContent('#pro-btn')) === 'Pro 有効', 'Pro 有効化');
await page.click('#pro-dialog button[value=close]');
await page.click('#b-save');
ok((await page.locator('#shows tbody tr').count()) === 4, 'Pro で4件目を記録');
const [csv] = await Promise.all([page.waitForEvent('download'), page.click('#b-csv')]);
const csvText = fs.readFileSync(await csv.path(), 'utf8');
ok(csvText.startsWith('\ufeff日付') && csvText.trim().split('\r\n').length === 5, 'CSV 書き出し');

const ev = await page.evaluate(() => window.__ev);
// 再読み込みで入力と記録が残る
await page.goto(BASE + '/');
ok((await page.inputValue('#f-title')) === '12/27 下北沢' && (await page.locator('#shows tbody tr').count()) === 4, '再読み込みで保持');

ok(['share_url', 'image_export', 'show_save'].every((n) => ev.includes(n)), '利用イベント3種: ' + [...new Set(ev)].join(','));

for (const p of ['/norma/', '/chargeback/', '/robots.txt', '/sitemap.xml', '/favicon.svg']) {
  const r = await page.request.get(BASE + p);
  ok(r.status() === 200, p + ' 200');
}

// スクリーンショット(README 用)
await page.setViewportSize({ width: 1200, height: 900 });
await page.goto(BASE + '/#s=' + url.split('#s=')[1]);
await page.screenshot({ path: `${out}/screenshot.png` });
const m = await browser.newContext({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 1 });
const mp = await m.newPage();
await mp.goto(BASE + '/');
await mp.screenshot({ path: `${out}/mobile.png`, fullPage: false });
const hasOverflow = await mp.evaluate(() => document.documentElement.scrollWidth > window.innerWidth + 1);
ok(!hasOverflow, 'スマホ幅で横スクロールなし');

ok(errors.length === 0, 'コンソールエラーなし ' + errors.join(' | '));
await browser.close();
