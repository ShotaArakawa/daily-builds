// 公開中のサイトをスマホ表示で撮影し、紹介用の縦動画(1080x1920)を作る
import { execFileSync } from 'node:child_process';
import { writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { chromium } from 'playwright';
import { parseProgression } from '../../2026-12-06-chord-progression-midi/src/theory';
import { renderAudio, toWav } from '../../2026-12-06-chord-progression-midi/src/video/synth';
import { fallbackInfo, type SiteInfo } from './copy';
import type { Service } from './select';

export const W = 1080;
export const H = 1920;
/** スマホ画面の位置(撮影した画面をここに流す) */
export const SCREEN = { x: 200, y: 520, w: 680, h: 1100 };
const INTRO = 2.6;
const POINT = 3.8;
const OUTRO = 3.2;

const esc = (s: string) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]!);

function fitSize(text: string, width: number, max: number): number {
  const units = [...text].reduce((a, c) => a + (c.charCodeAt(0) < 0x2000 ? 0.56 : 1), 0);
  return Math.min(max, Math.floor(width / Math.max(1, units)));
}

const BASE_CSS = `*{box-sizing:border-box;margin:0}
body{width:${W}px;height:${H}px;overflow:hidden;font-family:'Noto Sans CJK JP','Noto Sans JP','Hiragino Sans',sans-serif;color:#f1eefb;
background:radial-gradient(circle at 15% 8%,#24406b 0,transparent 45%),radial-gradient(circle at 90% 92%,#3d2258 0,transparent 50%),#11131f}
.pill{display:inline-block;background:rgba(120,200,255,.14);color:#8fd3ff;border:2px solid rgba(120,200,255,.45);border-radius:999px;padding:10px 30px;font-size:38px;font-weight:700}
.accent{color:#ffd76e}`;

function page(body: string, transparent = false): string {
  return `<!doctype html><html lang="ja"><head><meta charset="utf-8"><style>${BASE_CSS}${
    transparent ? 'body{background:transparent}' : ''
  }</style></head><body>${body}</body></html>`;
}

function introHtml(info: SiteInfo, dateLabel: string): string {
  return page(`<div style="position:absolute;inset:0;display:flex;flex-direction:column;justify-content:center;padding:0 110px 260px;gap:36px">
    <div><span class="pill">今日の個人開発ツール ${esc(dateLabel)}</span></div>
    <div style="font-weight:900;line-height:1.22;white-space:nowrap">
      <div class="accent" style="font-size:${fitSize(info.hook[0], 860, 84)}px">${esc(info.hook[0])}</div>
      <div style="font-size:${fitSize(info.hook[1], 860, 104)}px">${esc(info.hook[1])}</div>
    </div>
    <div style="font-size:44px;color:#b8c0dc">▶ ${esc(info.title)}</div>
  </div>`);
}

function pointHtml(info: SiteInfo, i: number): string {
  const p = info.points[i] ?? '';
  const n = Math.min(3, info.points.length);
  const dots = Array.from({ length: n }, (_, j) => `<span style="display:inline-block;width:18px;height:18px;border-radius:9px;margin-right:10px;background:${j === i ? '#ffd76e' : 'rgba(255,255,255,.25)'}"></span>`).join('');
  return page(`<div style="position:absolute;top:190px;left:110px;right:110px">
      <div style="font-size:40px;color:#8fd3ff;font-weight:700">${esc(info.title)}</div>
      <div style="margin-top:18px;font-size:${fitSize('✅ ' + p, 860, 66)}px;font-weight:900;white-space:nowrap">✅ ${esc(p)}</div>
      <div style="margin-top:22px">${dots}</div>
    </div>
    <div style="position:absolute;left:${SCREEN.x}px;top:${SCREEN.y}px;width:${SCREEN.w}px;height:${SCREEN.h}px;background:#fff"></div>
    <div style="position:absolute;top:${SCREEN.y + SCREEN.h + 60}px;left:0;right:0;text-align:center;font-size:38px;color:#b8c0dc">無料・ブラウザで使えます</div>`);
}

/** スマホの枠(画面部分は透明)。角丸で撮影画像の角も隠す */
function bezelHtml(): string {
  const b = 20;
  return page(
    `<div style="position:absolute;left:${SCREEN.x - b}px;top:${SCREEN.y - b}px;width:${SCREEN.w + b * 2}px;height:${SCREEN.h + b * 2}px;border:${b}px solid #05060b;border-radius:${b + 44}px;box-shadow:0 0 0 3px #3a3f55,0 30px 80px rgba(0,0,0,.55)"></div>`,
    true,
  );
}

function outroHtml(info: SiteInfo): string {
  const host = new URL(info.url).host;
  return page(`<div style="position:absolute;inset:0;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center;gap:38px;padding:0 80px 240px">
    <div style="font-size:${fitSize(info.title, 900, 92)}px;font-weight:900">${esc(info.title)}</div>
    <div style="font-size:56px;font-weight:800">無料で使えます</div>
    <div style="font-size:${fitSize(host, 860, 54)}px;font-weight:800;color:#11131f;background:#ffd76e;border-radius:24px;padding:20px 36px">${esc(host)}</div>
    <div style="font-size:38px;color:#b8c0dc">リンクはプロフィールから</div>
  </div>`);
}

export interface SiteVideoResult {
  info: SiteInfo;
  mp4: string;
  cover: string;
  seconds: number;
}

export async function makeSiteVideo(service: Service, date: string, outDir: string, tmp: string): Promise<SiteVideoResult> {
  const browser = await chromium.launch();
  try {
    // 1) スマホ表示で撮影
    const ctx = await browser.newContext({
      viewport: { width: 390, height: 844 },
      deviceScaleFactor: 2,
      isMobile: true,
      hasTouch: true,
      locale: 'ja-JP',
      userAgent:
        'Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1',
    });
    const site = await ctx.newPage();
    const res = await site.goto(service.url, { waitUntil: 'load', timeout: 45_000 });
    if (!res || res.status() >= 400) throw new Error(`${service.url} を開けませんでした(HTTP ${res?.status() ?? '応答なし'})`);
    await site.waitForLoadState('networkidle', { timeout: 15_000 }).catch(() => undefined);
    await site.waitForTimeout(1500);
    const meta = await site.evaluate(() => ({
      title: document.title,
      description: document.querySelector('meta[name="description"]')?.getAttribute('content') ?? '',
      height: document.documentElement.scrollHeight,
    }));
    const shot = join(tmp, 'shot.png');
    await site.screenshot({ path: shot, fullPage: true, clip: { x: 0, y: 0, width: 390, height: Math.min(meta.height, 3200) } });
    await ctx.close();

    const o = service.override;
    const base = fallbackInfo({ title: service.title, description: service.description, url: service.url, pageTitle: meta.title, pageDescription: meta.description });
    const info: SiteInfo = {
      ...base,
      hook: o.hook ?? base.hook,
      points: o.points ?? base.points,
      hashtags: o.hashtags ?? base.hashtags,
      audience: o.audience,
    };

    // 2) コマ画像
    const frames = await browser.newPage({ viewport: { width: W, height: H } });
    const snap = async (html: string, file: string, transparent = false) => {
      await frames.setContent(html, { waitUntil: 'load' });
      await frames.evaluate(() => document.fonts.ready);
      await frames.screenshot({ path: join(tmp, file), omitBackground: transparent });
    };
    const [, m, d] = date.split('-').map(Number);
    await snap(introHtml(info, `${m}/${d}`), 'intro.png');
    const nPoints = Math.min(3, info.points.length);
    for (let i = 0; i < nPoints; i++) await snap(pointHtml(info, i), `p${i}.png`);
    await snap(outroHtml(info), 'outro.png');
    await snap(bezelHtml(), 'bezel.png', true);
    await frames.close();

    // 3) 並び
    const t0 = INTRO;
    const t1 = INTRO + POINT * nPoints;
    const total = t1 + OUTRO;
    const list = [`file 'intro.png'`, `duration ${INTRO}`];
    for (let i = 0; i < nPoints; i++) list.push(`file 'p${i}.png'`, `duration ${POINT}`);
    list.push(`file 'outro.png'`, `duration ${OUTRO}`, `file 'outro.png'`);
    writeFileSync(join(tmp, 'list.txt'), list.join('\n') + '\n');

    // 4) BGM(ChordRoll のシンセで明るい進行を鳴らす)
    const tempo = 104;
    const steps = parseProgression('IVM7 V7 IIIm7 VIm7');
    const loopSec = (16 * 60) / tempo;
    const audio = renderAudio(steps, { key: 7, tempo, loops: Math.ceil(total / loopSec), tail: 1 });
    writeFileSync(join(tmp, 'bgm.wav'), toWav(audio));

    // 5) 合成: 背景コマ → 撮影画面をゆっくりスクロール → スマホ枠
    const D = (t1 - t0).toFixed(3);
    const p = `clip((t-${t0})/${D},0,1)`;
    const ease = `(3*pow(${p},2)-2*pow(${p},3))`;
    const graph = [
      `[0:v]fps=30,format=yuv420p[bg]`,
      `[1:v]scale=${SCREEN.w}:-2,pad=${SCREEN.w}:'max(ih,${SCREEN.h})':0:0:color=white,crop=${SCREEN.w}:${SCREEN.h}:0:'${ease}*(ih-${SCREEN.h})'[scr]`,
      `[bg][scr]overlay=x=${SCREEN.x}:y=${SCREEN.y}:enable='between(t,${t0},${t1})'[a]`,
      `[a][2:v]overlay=0:0:enable='between(t,${t0},${t1})',format=yuv420p[v]`,
      `[3:a]afade=t=out:st=${(total - 1.6).toFixed(2)}:d=1.6[au]`,
    ].join(';');
    const mp4 = join(outDir, `promo-${date}.mp4`);
    execFileSync(
      'ffmpeg',
      ['-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', join(tmp, 'list.txt'),
        '-loop', '1', '-framerate', '30', '-i', shot, '-loop', '1', '-framerate', '30', '-i', join(tmp, 'bezel.png'), '-i', join(tmp, 'bgm.wav'),
        '-filter_complex', graph, '-map', '[v]', '-map', '[au]', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '20',
        '-c:a', 'aac', '-b:a', '192k', '-t', total.toFixed(3), '-movflags', '+faststart', mp4],
      { stdio: 'inherit' },
    );
    // カバー画像: 1つ目の特徴の画面
    const cover = join(outDir, `promo-${date}-cover.png`);
    execFileSync('ffmpeg', ['-y', '-loglevel', 'error', '-ss', (t0 + 0.4).toFixed(2), '-i', mp4, '-frames:v', '1', cover]);
    return { info, mp4, cover, seconds: total };
  } finally {
    await browser.close();
  }
}
