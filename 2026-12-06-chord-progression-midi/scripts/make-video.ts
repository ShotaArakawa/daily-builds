// 「今日のコード進行」縦動画(1080x1920 MP4)と投稿文を作る
// 使い方: VIDEO_DATE=2026-12-07 OUT_DIR=video-out npx vite-node scripts/make-video.ts
// 必要なもの: ffmpeg、Playwright の Chromium、日本語フォント(Noto Sans CJK)
import { execFileSync } from 'node:child_process';
import { mkdirSync, writeFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { chromium } from 'playwright';
import { BAR, H, W, frameHtml } from '../src/video/frame';
import { loopCount, loopSeconds, planFor, postsFor, postsMarkdown } from '../src/video/plan';
import { renderAudio, toWav } from '../src/video/synth';

const jstToday = () => new Date(Date.now() + 9 * 3600_000).toISOString().slice(0, 10);
const date = process.env.VIDEO_DATE || jstToday();
const out = resolve(process.env.OUT_DIR || 'video-out');
const tmp = join(out, 'tmp');
mkdirSync(tmp, { recursive: true });

const plan = planFor(date);
const loops = loopCount(plan);
const beat = 60 / plan.tempo;
const tail = 2.6;
const total = loopSeconds(plan) * loops + tail;
console.log(`${date}: ${plan.hook} / ${plan.names.join(' ')} / ${plan.tempo}BPM × ${loops}周 = ${total.toFixed(1)}秒`);

// 1) 音声
writeFileSync(join(tmp, 'audio.wav'), toWav(renderAudio(plan.steps, { key: plan.key, tempo: plan.tempo, loops, tail })));

// 2) コマ画像(コードごと+最後の画面)
const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: W, height: H } });
await page.setContent(frameHtml(plan), { waitUntil: 'load' });
await page.evaluate(() => document.fonts.ready);
for (let i = 0; i < plan.steps.length; i++) {
  await page.evaluate((n) => (window as unknown as { show: (x: number) => void }).show(n), i);
  await page.screenshot({ path: join(tmp, `f${i}.png`) });
}
await page.evaluate(() => (window as unknown as { show: (x: string) => void }).show('end'));
await page.screenshot({ path: join(tmp, 'end.png') });
// サムネイル(1コード目が光った状態)
await page.evaluate(() => (window as unknown as { show: (x: number) => void }).show(0));
await page.screenshot({ path: join(out, `chordroll-${date}-cover.png`) });
await browser.close();

// 3) 並べる順と長さ
const lines: string[] = [];
for (let l = 0; l < loops; l++)
  plan.steps.forEach((s, i) => lines.push(`file 'f${i}.png'`, `duration ${(s.beats * beat).toFixed(4)}`));
lines.push(`file 'end.png'`, `duration ${tail.toFixed(4)}`, `file 'end.png'`);
writeFileSync(join(tmp, 'list.txt'), lines.join('\n') + '\n');

// 4) 書き出し(進行バーは ffmpeg で時間に合わせて伸ばす)
const playEnd = (total - tail).toFixed(4);
// 黄色い帯を毎フレーム横に伸ばして(scale eval=frame)、トラックの上に重ねる
const graph = [
  `[0:v]fps=30,format=yuv420p[bg]`,
  `color=c=0xF5D76E:s=${BAR.w}x${BAR.h}:r=30:d=${total.toFixed(3)}[c]`,
  `[c]scale=w='max(2,trunc(${BAR.w}*min(t/${playEnd},1)/2)*2)':h=${BAR.h}:eval=frame[bar]`,
  `[bg][bar]overlay=x=${BAR.x}:y=${BAR.y}:enable='lt(t,${playEnd})':eof_action=pass,format=yuv420p[v]`,
].join(';');
const mp4 = join(out, `chordroll-${date}.mp4`);
execFileSync(
  'ffmpeg',
  ['-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', join(tmp, 'list.txt'), '-i', join(tmp, 'audio.wav'),
    '-filter_complex', graph, '-map', '[v]', '-map', '1:a', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '20',
    '-c:a', 'aac', '-b:a', '192k', '-t', total.toFixed(3), '-movflags', '+faststart', mp4],
  { stdio: 'inherit' },
);

// 5) 投稿文
const posts = postsFor(plan);
writeFileSync(join(out, 'post.md'), postsMarkdown(plan, posts));
writeFileSync(join(out, 'post.json'), JSON.stringify({ date, hook: plan.hook, url: plan.url, ...posts }, null, 2));
console.log(`できました: ${mp4}`);
