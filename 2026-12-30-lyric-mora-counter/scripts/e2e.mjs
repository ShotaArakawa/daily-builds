// ブラウザでの通し確認(開発用)。使い方: npm run build && npx vite preview --port 4173 & node scripts/e2e.mjs
import { createRequire } from 'node:module';
import { execSync } from 'node:child_process';
const { chromium } = createRequire(import.meta.url)('playwright');
const BASE = process.env.BASE ?? 'http://localhost:4173';
const out = process.env.OUT ?? '.';
const ok = (c, m) => { if (!c) { console.error('NG', m); process.exitCode = 1; } else console.log('OK', m); };
const key = execSync('node scripts/keygen.mjs 1').toString().trim();

const browser = await chromium.launch();
const ctx = await browser.newContext({ acceptDownloads: true, permissions: ['clipboard-read', 'clipboard-write'], viewport: { width: 1280, height: 900 } });
const page = await ctx.newPage();
const errors = [];
page.on('console', (m) => m.type() === 'error' && errors.push(m.text()));
page.on('pageerror', (e) => errors.push(String(e)));
await page.addInitScript(() => { window.__ev = []; window.svc = (n) => window.__ev.push(n); });
await page.goto(BASE + '/');

// 初回はサンプル。辞書が読み込まれると漢字の読みが付く
await page.waitForSelector('#dict-status.ready', { timeout: 30000 });
ok(true, '辞書の読み込み(fetch + gzip 展開 + kuromoji)');
ok((await page.textContent('#s-lines')) === '8', 'サンプル8行');
ok((await page.textContent('#s-total')) === '98', '合計98音: ' + (await page.textContent('#s-total')));
ok(await page.isHidden('#s-unknown-box'), '読めない字なし');
const first = page.locator('#rows li.lyric').first();
ok((await first.locator('.l-count').textContent()) === '14', '1行目14音');
ok((await first.locator('rt').first().textContent()) === 'よあけ', '夜明け→よあけ');
ok((await first.locator('.l-moras .m').count()) === 14, 'モーラの色チップ14個');
ok((await page.locator('#rows .l-rhyme').count()) === 4, '韻の記号 A,B が4行');
ok((await page.locator('#rows li.lyric').nth(6).locator('.l-count').textContent()) === '約7', '英語まじりは約');
ok((await page.locator('.l-diff.over').count()) === 2 && (await page.locator('.l-diff.ok').count()) === 6, 'メロとの差 +1 が2行・一致6行');
ok((await page.textContent('#s-match')) === '6/8', 'メロと一致 6/8');

// 行をタップ → 韻の候補
await page.locator('#rows li.lyric').nth(5).click();
ok(await page.isVisible('#rhyme-box'), '韻の候補が出る');
ok((await page.locator('#rhyme-words .word').count()) > 5, '候補が5件以上');
ok(!(await page.locator('#rhyme-words').textContent()).includes('未来'), '同じ行の言葉は除く');
await page.locator('#rhyme-words .word').first().click();
const w = await page.evaluate(() => navigator.clipboard.readText());
ok(w.length > 0, '候補をタップでコピー: ' + w);

// 自分の歌詞を入力(サンプル解除)→ 利用イベント
await page.fill('#f-title', 'テスト曲');
await page.fill('#f-lyrics', '[サビ]\n明日の空へ 駆け出した\n2026年の 夏が来る');
await page.fill('#f-melody', '12\n11');
await page.waitForTimeout(300);
ok((await page.textContent('#s-lines')) === '2', '入力で再計算');
ok(await page.isVisible('#s-unknown-box'), '数字は読めない字として表示');
ok((await page.evaluate(() => window.__ev)).includes('lyrics_count'), 'イベント lyrics_count');

// 数字をタップして読みを入れる
await page.locator('#rows li.lyric').nth(1).locator('button.seg.num').click();
await page.fill('#r-input', 'にせんにじゅうろく');
await page.click('#r-ok');
await page.waitForTimeout(200);
ok((await page.inputValue('#f-lyrics')).includes('2026{にせんにじゅうろく}年'), '読みが歌詞に入る');
ok(await page.isHidden('#s-unknown-box'), '読めない字が0に');
ok((await page.locator('#rows li.lyric').nth(1).locator('.l-count').textContent()) === '16', '2行目16音');

// 漢字の読みを直す(明日 → あす)
await page.locator('#rows li.lyric').nth(0).locator('button.seg.kanji').first().click();
ok((await page.inputValue('#r-input')) === 'あした', 'ダイアログに今の読み');
await page.fill('#r-input', 'あす');
await page.click('#r-ok');
await page.waitForTimeout(200);
ok((await page.inputValue('#f-lyrics')).startsWith('[サビ]\n明日{あす}の空へ'), '明日{あす}');
ok((await page.locator('#rows li.lyric').nth(0).locator('.l-diff').textContent()) === '-1', 'メロ12に11音で -1');

// 音節モード
await page.selectOption('#f-mode', 'syllable');
await page.waitForTimeout(200);
ok(Number(await page.textContent('#s-total')) < 28, '音節モードで減る: ' + (await page.textContent('#s-total')));
ok((await page.locator('.m.joined').count()) > 0, 'まとめた音を薄く表示');
await page.selectOption('#f-mode', 'mora');

// 共有URL → 別タブで再現
await page.click('#b-share');
await page.waitForURL(/#s=/);
const url = page.url();
ok(url.includes('#s='), '共有URL');
ok((await page.evaluate(() => navigator.clipboard.readText())) === url, '共有URLをコピー');
const p2 = await ctx.newPage();
await p2.goto(url);
await p2.waitForSelector('#dict-status.ready', { timeout: 30000 });
ok((await p2.inputValue('#f-title')) === 'テスト曲' && (await p2.textContent('#s-total')) === (await page.textContent('#s-total')), '共有URLを別タブで再現');
ok(await p2.evaluate(() => document.querySelector('#melody-box').open), 'メロ欄も開く');
await p2.close();

// 音数つきコピー
await page.click('#b-copy');
const txt = await page.evaluate(() => navigator.clipboard.readText());
ok(txt.includes('# テスト曲') && txt.includes('音 / メロ') && txt.includes('otokazu-dzs.pages.dev'), '音数つきテキスト');
const ev = await page.evaluate(() => window.__ev);
ok(ev.includes('share_url') && ev.includes('text_export'), 'イベント share_url / text_export');

// 書き出しは Pro
await page.click('#b-export');
ok(await page.isVisible('#dlg-pro'), '書き出しで Pro 案内');
await page.click('#dlg-pro button[value=cancel]');

// 保存: 3件まで
for (let i = 0; i < 3; i++) {
  if (i > 0) { page.once('dialog', (d) => d.accept()); await page.click('#b-clear'); await page.fill('#f-lyrics', `うたの${i}\nあいうえお`); await page.waitForTimeout(150); }
  await page.click('#b-save');
}
ok((await page.locator('#saves li').count()) === 3, '3件保存');
page.once('dialog', (d) => d.accept());
await page.click('#b-clear');
await page.fill('#f-lyrics', 'よんきょくめ\nかきくけこ');
await page.click('#b-save');
ok(await page.isVisible('#dlg-pro'), '4件目で Pro 案内');
await page.fill('#pro-key', 'OK-AAAA-AAAA-AAAA');
await page.click('#pro-activate');
ok((await page.textContent('#pro-msg')).includes('正しくありません'), '不正なキー');
await page.fill('#pro-key', key);
await page.click('#pro-activate');
ok((await page.textContent('#pro-msg')).includes('有効'), 'キーで Pro 有効');
await page.click('#dlg-pro button[value=cancel]');
await page.click('#b-save');
ok((await page.locator('#saves li').count()) === 4, 'Pro で4件目');
const [d1] = await Promise.all([page.waitForEvent('download'), page.click('#b-export')]);
ok(/\.(txt|csv)$/.test(d1.suggestedFilename()), 'ファイル書き出し: ' + d1.suggestedFilename());

// 保存したものを開く・再読み込みで下書き保持
await page.locator('#saves li .linkish', { hasText: 'テスト曲' }).click();
ok((await page.inputValue('#f-lyrics')).includes('明日{あす}'), '保存した歌詞を開く');
await page.goto(BASE + '/');
await page.waitForTimeout(300);
ok((await page.inputValue('#f-title')) === 'テスト曲', '再読み込みで下書き保持');
ok((await page.textContent('#pro-btn')).includes('✓'), 'Pro を保持');
await page.screenshot({ path: `${out}/docs/screenshot.png` });

// 読みもの・SEO
for (const p of ['/mora/', '/rhyme/']) {
  const r = await page.goto(BASE + p);
  ok(r.ok() && (await page.locator('h1').count()) === 1, `読みもの ${p}`);
}
const robots = await (await page.goto(BASE + '/robots.txt')).text();
ok(robots.includes('sitemap.xml'), 'robots.txt');
ok((await (await page.goto(BASE + '/sitemap.xml')).text()).includes('/rhyme/'), 'sitemap.xml');

// スマホ幅
const m = await browser.newPage({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2 });
m.on('pageerror', (e) => errors.push(String(e)));
await m.goto(BASE + '/');
await m.waitForSelector('#dict-status.ready', { timeout: 30000 });
await m.locator('#rows').scrollIntoViewIfNeeded();
const sw = await m.evaluate(() => document.documentElement.scrollWidth);
ok(sw <= 390, 'スマホ幅で横スクロールなし: ' + sw);
await m.screenshot({ path: `${out}/docs/mobile.png` });

ok(errors.length === 0, 'コンソールエラーなし ' + errors.join(' | '));
await browser.close();
