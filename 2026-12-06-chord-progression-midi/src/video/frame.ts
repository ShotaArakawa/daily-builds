// 動画の1コマ(1080x1920)のHTML。Playwright でスクリーンショットして使う
import type { VideoPlan } from './plan';

export const W = 1080;
export const H = 1920;
/** 進行バー(ffmpeg が上から塗る)の位置 */
export const BAR = { x: 120, y: 1418, w: 840, h: 14 };

const esc = (s: string) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]!);

/** 1行がはみ出さない文字サイズ(全角=1、半角=0.56 として概算) */
function fitSize(text: string, width: number, max: number): number {
  const units = [...text].reduce((a, c) => a + (c.charCodeAt(0) < 0x2000 ? 0.56 : 1), 0);
  return Math.min(max, Math.floor(width / Math.max(1, units)));
}

export function frameHtml(plan: VideoPlan): string {
  const n = plan.names.length;
  const rows = Math.ceil(n / 2);
  const cardH = rows <= 2 ? 330 : rows === 3 ? 225 : 168;
  const nameSize = rows <= 2 ? 118 : rows === 3 ? 92 : 76;
  const degSize = rows <= 2 ? 44 : 36;
  const [, m, d] = plan.date.split('-').map(Number);
  const meta = `${plan.label} · キー${plan.keyName} · ${plan.tempo}BPM`;
  const cards = plan.names
    .map(
      (name, i) => `<div class="card" data-i="${i}">
        <div class="name" style="font-size:${name.length > 6 ? nameSize * 0.72 : nameSize}px">${esc(name)}</div>
        <div class="deg" style="font-size:${degSize}px">${esc(plan.degrees[i])}</div></div>`,
    )
    .join('');
  return `<!doctype html><html lang="ja"><head><meta charset="utf-8"><style>
*{box-sizing:border-box;margin:0}
body{width:${W}px;height:${H}px;overflow:hidden;font-family:'Noto Sans CJK JP','Noto Sans JP','Hiragino Sans',sans-serif;color:#f1eefb;
background:radial-gradient(circle at 20% 10%,#3b2a66 0,transparent 45%),radial-gradient(circle at 90% 90%,#4a1f45 0,transparent 50%),#14121f}
.main,.outro{position:absolute;inset:0}
.pill{position:absolute;top:230px;left:120px;background:rgba(245,215,110,.16);color:#f5d76e;border:2px solid rgba(245,215,110,.5);border-radius:999px;padding:10px 30px;font-size:38px;font-weight:700}
.hook{position:absolute;top:330px;left:120px;right:120px;font-weight:900;line-height:1.25;letter-spacing:-.01em;white-space:nowrap}
.meta{position:absolute;top:556px;left:120px;font-size:38px;color:#b9b2d6}
.grid{position:absolute;top:640px;left:120px;width:840px;display:grid;grid-template-columns:1fr 1fr;gap:24px}
.card{height:${cardH}px;border-radius:32px;background:rgba(255,255,255,.07);border:4px solid rgba(255,255,255,.08);display:flex;flex-direction:column;align-items:center;justify-content:center;gap:6px;transition:none}
.card .name{font-weight:900;line-height:1}
.card .deg{color:#f5d76e;font-weight:700}
.card.on{background:#f5d76e;border-color:#fff3c4;box-shadow:0 0 60px rgba(245,215,110,.55);color:#2a2110}
.card.on .deg{color:#5a4410}
.track{position:absolute;left:${BAR.x}px;top:${BAR.y}px;width:${BAR.w}px;height:${BAR.h}px;border-radius:7px;background:rgba(255,255,255,.12)}
.cta{position:absolute;top:1470px;left:120px;right:120px;font-size:40px;color:#b9b2d6}
.cta b{color:#f5d76e}
.outro{display:none;flex-direction:column;align-items:center;justify-content:center;text-align:center;gap:34px;padding:0 90px 200px}
.outro .big{font-size:84px;font-weight:900;line-height:1.25}
.outro .url{font-size:60px;font-weight:800;color:#2a2110;background:#f5d76e;border-radius:24px;padding:20px 40px}
.outro .sub{font-size:40px;color:#b9b2d6}
body.end .main{display:none}body.end .outro{display:flex}
</style></head><body>
<div class="main">
  <div class="pill">今日のコード進行 ${m}/${d}</div>
  <div class="hook">${plan.hookLines
    .map((l, i) => `<div style="font-size:${fitSize(l, 840, i === 0 ? 64 : 88)}px${i === 0 ? ';color:#f5d76e' : ''}">${esc(l)}</div>`)
    .join('')}</div>
  <div class="meta" style="font-size:${fitSize(meta, 840, 38)}px">${esc(meta)}</div>
  <div class="grid">${cards}</div>
  <div class="track"></div>
  <div class="cta">試聴&amp;MIDI無料 ▶ <b>chordroll.pages.dev</b></div>
</div>
<div class="outro">
  <div class="big">この進行の<br>MIDIは無料</div>
  <div class="url">chordroll.pages.dev</div>
  <div class="sub">コード進行メーカー ChordRoll<br>キー変更・試聴・保存もできます</div>
</div>
<script>
window.show = (i) => {
  document.body.classList.toggle('end', i === 'end');
  document.querySelectorAll('.card').forEach((c) => c.classList.toggle('on', Number(c.dataset.i) === i));
};
</script></body></html>`;
}
