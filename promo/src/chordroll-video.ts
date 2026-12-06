// ChordRoll の日は「今日のコード進行」動画(コードが鳴るのに合わせてカードが光る)を作る
import { execFileSync } from 'node:child_process';
import { writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { chromium } from 'playwright';
import { BAR, H, W, frameHtml } from '../../2026-12-06-chord-progression-midi/src/video/frame';
import { loopCount, loopSeconds, planFor, postsFor, type VideoPlan } from '../../2026-12-06-chord-progression-midi/src/video/plan';
import { renderAudio, toWav } from '../../2026-12-06-chord-progression-midi/src/video/synth';
import type { Posts } from './copy';

export interface ChordrollVideoResult {
  plan: VideoPlan;
  posts: Posts;
  mp4: string;
  cover: string;
  seconds: number;
}

type Show = (x: number | string) => void;

export async function makeChordrollVideo(date: string, outDir: string, tmp: string): Promise<ChordrollVideoResult> {
  const plan = planFor(date);
  const loops = loopCount(plan);
  const beat = 60 / plan.tempo;
  const tail = 2.6;
  const total = loopSeconds(plan) * loops + tail;

  writeFileSync(join(tmp, 'audio.wav'), toWav(renderAudio(plan.steps, { key: plan.key, tempo: plan.tempo, loops, tail })));

  const cover = join(outDir, `promo-${date}-cover.png`);
  const browser = await chromium.launch();
  try {
    const page = await browser.newPage({ viewport: { width: W, height: H } });
    await page.setContent(frameHtml(plan), { waitUntil: 'load' });
    await page.evaluate(() => document.fonts.ready);
    for (let i = 0; i < plan.steps.length; i++) {
      await page.evaluate((n) => (window as unknown as { show: Show }).show(n), i);
      await page.screenshot({ path: join(tmp, `f${i}.png`) });
    }
    await page.evaluate(() => (window as unknown as { show: Show }).show('end'));
    await page.screenshot({ path: join(tmp, 'end.png') });
    await page.evaluate(() => (window as unknown as { show: Show }).show(0));
    await page.screenshot({ path: cover });
  } finally {
    await browser.close();
  }

  const lines: string[] = [];
  for (let l = 0; l < loops; l++) plan.steps.forEach((s, i) => lines.push(`file 'f${i}.png'`, `duration ${(s.beats * beat).toFixed(4)}`));
  lines.push(`file 'end.png'`, `duration ${tail.toFixed(4)}`, `file 'end.png'`);
  writeFileSync(join(tmp, 'list.txt'), lines.join('\n') + '\n');

  // 進行バー: 黄色い帯を毎フレーム横に伸ばして重ねる
  const playEnd = (total - tail).toFixed(4);
  const graph = [
    `[0:v]fps=30,format=yuv420p[bg]`,
    `color=c=0xF5D76E:s=${BAR.w}x${BAR.h}:r=30:d=${total.toFixed(3)}[c]`,
    `[c]scale=w='max(2,trunc(${BAR.w}*min(t/${playEnd},1)/2)*2)':h=${BAR.h}:eval=frame[bar]`,
    `[bg][bar]overlay=x=${BAR.x}:y=${BAR.y}:enable='lt(t,${playEnd})':eof_action=pass,format=yuv420p[v]`,
  ].join(';');
  const mp4 = join(outDir, `promo-${date}.mp4`);
  execFileSync(
    'ffmpeg',
    ['-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', join(tmp, 'list.txt'), '-i', join(tmp, 'audio.wav'),
      '-filter_complex', graph, '-map', '[v]', '-map', '1:a', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '20',
      '-c:a', 'aac', '-b:a', '192k', '-t', total.toFixed(3), '-movflags', '+faststart', mp4],
    { stdio: 'inherit' },
  );
  return { plan, posts: postsFor(plan), mp4, cover, seconds: total };
}
