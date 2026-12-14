import './style.css';
import { chanceProbability, shuffledOrder, tally, type BlindRound } from './blind';
import { estimateOffset, onsetEnvelope } from './dsp/align';
import { measureLoudness } from './dsp/loudness';
import { planGains, type MatchMode } from './dsp/match';
import { formatNotes } from './notes';
import { Player } from './player';
import { activate, FREE_TRACK_LIMIT, isPro, PRO_TRACK_LIMIT } from './pro';

const $ = (id: string) => document.getElementById(id)!;
const LABELS = 'ABCDEFGH';
const WAVE_BINS = 1200;

/** 利用イベント(計測スクリプトが無い環境では何もしない) */
function track(name: string): void {
  try {
    (window as unknown as { svc?: (n: string) => void }).svc?.(name);
  } catch {
    /* 計測の失敗は無視 */
  }
}

interface Track {
  name: string;
  buffer: AudioBuffer;
  integrated: number;
  peak: number;
  env: Float32Array;
  offset: number; // 秒(1曲目基準)
  alignConfidence: number | null;
  peaks: Float32Array; // 波形表示用(各ビンの最大振幅)
  note: string;
}

let ctx: AudioContext | null = null;
let player: Player | null = null;
const tracks: Track[] = [];
let matchMode: MatchMode = 'quietest';
let gains: number[] = [];
let peaksAfter: number[] = [];
let playedOnce = false;
let blind: { order: number[]; rounds: BlindRound[]; total: number; display: number } | null = null;
let lastBlindText: string | null = null;

function audio(): { ctx: AudioContext; player: Player } {
  if (!ctx) {
    ctx = new AudioContext();
    player = new Player(ctx);
    player.onEnded = () => renderTransport();
  }
  return { ctx, player: player! };
}

const status = (msg: string): void => {
  $('status').textContent = msg;
};
const limit = () => (isPro() ? PRO_TRACK_LIMIT : FREE_TRACK_LIMIT);

function fmtTime(s: number): string {
  const m = Math.floor(s / 60);
  return `${m}:${String(Math.floor(s % 60)).padStart(2, '0')}`;
}
const fmtDb = (v: number, unit: string) => (Number.isFinite(v) ? `${v.toFixed(1)} ${unit}` : `— ${unit}`);
const esc = (s: string) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]!);
const yieldUi = () => new Promise((r) => setTimeout(r, 0));

function computePeaks(buf: AudioBuffer): Float32Array {
  const out = new Float32Array(WAVE_BINS);
  const per = buf.length / WAVE_BINS;
  for (let c = 0; c < Math.min(2, buf.numberOfChannels); c++) {
    const d = buf.getChannelData(c);
    for (let b = 0; b < WAVE_BINS; b++) {
      let m = 0;
      const e = Math.min(d.length, Math.floor((b + 1) * per));
      for (let i = Math.floor(b * per); i < e; i += 4) {
        const a = Math.abs(d[i]);
        if (a > m) m = a;
      }
      if (m > out[b]) out[b] = m;
    }
  }
  return out;
}

async function addFiles(files: FileList | File[]): Promise<void> {
  const list = [...files].filter((f) => f.type.startsWith('audio/') || /\.(wav|mp3|m4a|mp4|flac|ogg|opus|aac|aif|aiff)$/i.test(f.name));
  if (!list.length) return status('音声ファイルを選んでください。');
  const room = limit() - tracks.length;
  if (room <= 0 || list.length > room) {
    if (!isPro()) openPro(`無料版で同時に比べられるのは ${FREE_TRACK_LIMIT} 曲までです。`);
    else status(`同時に比べられるのは ${PRO_TRACK_LIMIT} 曲までです。`);
    if (room <= 0) return;
  }
  const { ctx } = audio();
  void ctx.resume();
  for (const f of list.slice(0, room)) {
    status(`「${f.name}」を読み込み中…`);
    await yieldUi();
    let buffer: AudioBuffer;
    try {
      buffer = await ctx.decodeAudioData(await f.arrayBuffer());
    } catch {
      status(`「${f.name}」は読み込めませんでした(このブラウザが対応していない形式の可能性があります)。`);
      continue;
    }
    status(`「${f.name}」のラウドネスを計測中…`);
    await yieldUi();
    const chans = [buffer.getChannelData(0)];
    if (buffer.numberOfChannels > 1) chans.push(buffer.getChannelData(1));
    const { integrated, peak } = measureLoudness(chans, buffer.sampleRate);
    const env = onsetEnvelope(chans, buffer.sampleRate);
    let offset = 0;
    let alignConfidence: number | null = null;
    if (tracks.length) {
      const r = estimateOffset(tracks[0].env, env);
      alignConfidence = r.confidence;
      if (r.confidence >= 0.3) offset = r.offset;
    }
    tracks.push({ name: f.name, buffer, integrated, peak, env, offset, alignConfidence, peaks: computePeaks(buffer), note: '' });
  }
  status(tracks.length === 1 ? 'もう1曲ドロップすると聴き比べられます。' : '');
  rebuild();
}

/** トラック構成が変わったとき */
function rebuild(): void {
  const { player } = audio();
  recalcGains();
  player.setTracks(tracks.map((t, i) => ({ buffer: t.buffer, offset: t.offset, gainDb: gains[i] ?? 0 })));
  $('compare').hidden = tracks.length === 0;
  renderSwitches();
  renderTracks();
  renderTransport();
  drawWave();
}

function recalcGains(): void {
  const p = planGains(tracks, matchMode);
  gains = p.gains;
  peaksAfter = p.peaksAfter;
  $('match-info').textContent =
    p.target !== null && tracks.length > 1 ? `→ すべて ${p.target.toFixed(1)} LUFS 相当で再生中` : '';
}

function renderSwitches(): void {
  const box = $('switches');
  const active = player?.activeIndex() ?? 0;
  box.innerHTML = '';
  const n = tracks.length;
  for (let d = 0; d < n; d++) {
    const b = document.createElement('button');
    b.type = 'button';
    b.className = 'sw';
    if (blind) {
      const isActive = blind.display === d;
      b.classList.toggle('on', isActive);
      b.innerHTML = `<span class="sw-label">?${d + 1}</span><span class="sw-name">どれかは秘密</span>`;
      b.addEventListener('click', () => selectDisplay(d));
    } else {
      b.classList.toggle('on', d === active);
      b.innerHTML = `<span class="sw-label">${LABELS[d]}</span><span class="sw-name">${esc(tracks[d].name)}</span>`;
      b.addEventListener('click', () => selectDisplay(d));
    }
    box.appendChild(b);
  }
}

function selectDisplay(d: number): void {
  if (!player || d >= tracks.length) return;
  if (blind) {
    blind.display = d;
    player.select(blind.order[d]);
  } else player.select(d);
  renderSwitches();
  drawWave();
}

function renderTracks(): void {
  const box = $('tracks');
  if (blind) {
    box.innerHTML = '<p class="muted">ブラインドテスト中は曲名と数値を隠しています。</p>';
    return;
  }
  box.innerHTML = '';
  tracks.forEach((t, i) => {
    const row = document.createElement('div');
    row.className = 'trk';
    const over = peaksAfter[i] > 0;
    const conf =
      i === 0
        ? '<span class="muted">基準</span>'
        : t.alignConfidence !== null && t.alignConfidence < 0.3
          ? '<span class="warn">自動で合わせられませんでした</span>'
          : '';
    row.innerHTML = `
      <div class="trk-head"><b class="trk-label">${LABELS[i]}</b><span class="trk-name">${esc(t.name)}</span>
        <button type="button" class="link trk-del" aria-label="${LABELS[i]} を外す">外す</button></div>
      <dl class="trk-stats">
        <div><dt>ラウドネス</dt><dd>${fmtDb(t.integrated, 'LUFS')}</dd></div>
        <div><dt>ピーク</dt><dd>${fmtDb(t.peak, 'dBFS')}</dd></div>
        <div><dt>ゲイン</dt><dd class="${over ? 'warn' : ''}">${gains[i] >= 0 ? '+' : ''}${(gains[i] ?? 0).toFixed(1)} dB${over ? ' ⚠ 0dB超' : ''}</dd></div>
        <div><dt>頭のずれ</dt><dd><input class="trk-off" type="number" step="1" value="${Math.round(t.offset * 1000)}" ${i === 0 ? 'disabled' : ''} aria-label="${LABELS[i]} の頭のずれ(ms)"> ms ${conf}</dd></div>
      </dl>
      <textarea class="trk-note" rows="1" placeholder="メモ(例: ボーカルが前に出た / 低域が多い)">${esc(t.note)}</textarea>`;
    row.querySelector('.trk-del')!.addEventListener('click', () => {
      tracks.splice(i, 1);
      if (i === 0 && tracks.length) {
        // 基準が変わったので、ずれを新しい1曲目基準に直す
        const base = tracks[0].offset;
        for (const x of tracks) x.offset -= base;
      }
      rebuild();
    });
    const off = row.querySelector('.trk-off') as HTMLInputElement;
    off.addEventListener('change', () => {
      t.offset = (Number(off.value) || 0) / 1000;
      rebuild();
    });
    const note = row.querySelector('.trk-note') as HTMLTextAreaElement;
    note.addEventListener('input', () => (t.note = note.value));
    box.appendChild(row);
  });
}

function renderTransport(): void {
  if (!player) return;
  const playing = player.isPlaying();
  const btn = $('play');
  btn.textContent = playing ? '❚❚' : '▶';
  btn.setAttribute('aria-label', playing ? '一時停止' : '再生');
  $('time').textContent = `${fmtTime(player.position())} / ${fmtTime(player.duration())}`;
  const lp = player.loop;
  $('loop-info').textContent = lp ? `ループ ${fmtTime(lp.a)}〜${fmtTime(lp.b)}` : '波形をドラッグでループ範囲';
  $('loop-clear').hidden = !lp;
}

// ---- 波形 ----
const canvas = $('wave') as HTMLCanvasElement;
let dragStart: number | null = null;
let dragNow: number | null = null;

function drawWave(): void {
  const dpr = window.devicePixelRatio || 1;
  const w = canvas.clientWidth;
  const h = canvas.clientHeight;
  if (canvas.width !== Math.round(w * dpr)) canvas.width = Math.round(w * dpr);
  canvas.height = Math.round(h * dpr);
  const g = canvas.getContext('2d')!;
  g.setTransform(dpr, 0, 0, dpr, 0, 0);
  g.clearRect(0, 0, w, h);
  if (!player || !tracks.length) return;
  const dur = player.duration() || 1;
  const x = (t: number) => (t / dur) * w;
  const lp = dragStart !== null && dragNow !== null ? { a: Math.min(dragStart, dragNow), b: Math.max(dragStart, dragNow) } : player.loop;
  if (lp) {
    g.fillStyle = 'rgba(177,140,255,0.18)';
    g.fillRect(x(lp.a), 0, x(lp.b) - x(lp.a), h);
  }
  const t = tracks[player.activeIndex()];
  g.fillStyle = blind ? '#4a4560' : '#b18cff';
  const binDur = t.buffer.duration / WAVE_BINS;
  for (let b = 0; b < WAVE_BINS; b++) {
    const songT = b * binDur - t.offset;
    if (songT < 0 || songT > dur) continue;
    const amp = blind ? 0.35 : Math.min(1, t.peaks[b]);
    const bh = Math.max(1, amp * (h - 8));
    g.fillRect(x(songT), (h - bh) / 2, Math.max(1, (binDur / dur) * w), bh);
  }
  g.fillStyle = '#ffffff';
  g.fillRect(x(player.position()) - 1, 0, 2, h);
}

const timeAt = (ev: PointerEvent) => {
  const r = canvas.getBoundingClientRect();
  return Math.max(0, Math.min(1, (ev.clientX - r.left) / r.width)) * (player?.duration() ?? 0);
};
canvas.addEventListener('pointerdown', (ev) => {
  if (!player) return;
  canvas.setPointerCapture(ev.pointerId);
  dragStart = dragNow = timeAt(ev);
});
canvas.addEventListener('pointermove', (ev) => {
  if (dragStart === null) return;
  dragNow = timeAt(ev);
  drawWave();
});
canvas.addEventListener('pointerup', (ev) => {
  if (dragStart === null || !player) return;
  const end = timeAt(ev);
  const px = (Math.abs(end - dragStart) / (player.duration() || 1)) * canvas.clientWidth;
  if (px < 6) player.seek(end);
  else {
    player.setLoop({ a: Math.min(dragStart, end), b: Math.max(dragStart, end) });
    if (!player.isPlaying()) player.seek(Math.min(dragStart, end));
  }
  dragStart = dragNow = null;
  renderTransport();
  drawWave();
});
window.addEventListener('resize', drawWave);

function tick(): void {
  if (player?.isPlaying()) {
    renderTransport();
    drawWave();
  }
  requestAnimationFrame(tick);
}
requestAnimationFrame(tick);

// ---- 再生操作 ----
function togglePlay(): void {
  if (!player || !tracks.length) return;
  if (player.isPlaying()) player.pause();
  else {
    player.play();
    if (!playedOnce && tracks.length >= 2) {
      playedOnce = true;
      track('compare_play');
    }
  }
  renderTransport();
}
$('play').addEventListener('click', togglePlay);
$('loop-clear').addEventListener('click', () => {
  player?.setLoop(null);
  renderTransport();
  drawWave();
});
($('match') as HTMLSelectElement).addEventListener('change', (e) => {
  matchMode = (e.target as HTMLSelectElement).value as MatchMode;
  recalcGains();
  player?.updateGains(gains);
  renderTracks();
});

document.addEventListener('keydown', (e) => {
  const tag = (e.target as HTMLElement).tagName;
  if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || !tracks.length) return;
  if (e.key >= '1' && e.key <= '8') {
    selectDisplay(Number(e.key) - 1);
    e.preventDefault();
  } else if (e.key === 's' || e.key === 'S') {
    const cur = blind ? blind.display : (player?.activeIndex() ?? 0);
    selectDisplay((cur + 1) % tracks.length);
  } else if (e.key === ' ') {
    e.preventDefault();
    togglePlay();
  } else if (e.key === 'ArrowLeft' || e.key === 'ArrowRight') {
    player?.seek(player.position() + (e.key === 'ArrowLeft' ? -5 : 5));
    renderTransport();
    drawWave();
  }
});

// ---- ファイル選択 ----
const drop = $('drop');
const input = $('file') as HTMLInputElement;
input.addEventListener('change', () => {
  if (input.files) void addFiles(input.files);
  input.value = '';
});
drop.addEventListener('dragover', (e) => {
  e.preventDefault();
  drop.classList.add('over');
});
drop.addEventListener('dragleave', () => drop.classList.remove('over'));
drop.addEventListener('drop', (e) => {
  e.preventDefault();
  drop.classList.remove('over');
  if (e.dataTransfer?.files) void addFiles(e.dataTransfer.files);
});
drop.addEventListener('keydown', (e) => {
  if (e.key === 'Enter') input.click();
});
$('clear').addEventListener('click', () => {
  player?.pause();
  player?.setLoop(null);
  tracks.length = 0;
  endBlind();
  $('blind-result').hidden = true;
  lastBlindText = null;
  rebuild();
});

// ---- ブラインドテスト ----
const BLIND_ROUNDS = 5;
function blindMessage(): void {
  if (!blind) return;
  $('blind-msg').innerHTML =
    `<b>ラウンド ${blind.rounds.length + 1} / ${blind.total}</b> — ?1〜?${tracks.length} を切り替えて聴き、好きな方を選んでください。並びは毎回シャッフルされます。`;
}
$('blind-start').addEventListener('click', () => {
  if (tracks.length < 2) return status('ブラインドテストには2曲以上必要です。');
  blind = { order: shuffledOrder(tracks.length), rounds: [], total: BLIND_ROUNDS, display: 0 };
  $('blind').hidden = false;
  $('blind-result').hidden = true;
  player?.select(blind.order[0]);
  blindMessage();
  renderSwitches();
  renderTracks();
  drawWave();
});
$('blind-pick').addEventListener('click', () => {
  if (!blind) return;
  blind.rounds.push({ order: blind.order, picked: blind.display });
  if (blind.rounds.length >= blind.total) {
    const t = tally(blind.rounds, tracks.length);
    const best = t.indexOf(Math.max(...t));
    const lines = t.map((c, i) => `${LABELS[i]}(${tracks[i].name}): ${c} / ${blind!.total} 回`);
    const p = chanceProbability(t[best], blind.total, tracks.length);
    const verdict =
      p <= 0.1
        ? `${LABELS[best]} を選んだのは偶然ではなさそうです(偶然でこうなる確率 ${(p * 100).toFixed(1)}%)。`
        : `はっきりした差は出ませんでした(偶然でもこうなる確率 ${(p * 100).toFixed(0)}%)。違いはわずかかもしれません。`;
    lastBlindText = [...lines.map((l) => `- ${l}`), verdict].join('\n');
    $('blind-result').innerHTML = `<h3>ブラインドテストの結果</h3><ul>${lines.map((l) => `<li>${esc(l)}</li>`).join('')}</ul><p>${esc(verdict)}</p>`;
    $('blind-result').hidden = false;
    track('blind_done');
    endBlind();
    return;
  }
  blind.order = shuffledOrder(tracks.length);
  blind.display = 0;
  player?.select(blind.order[0]);
  blindMessage();
  renderSwitches();
  drawWave();
});
function endBlind(): void {
  blind = null;
  $('blind').hidden = true;
  if (tracks.length) {
    renderSwitches();
    renderTracks();
    drawWave();
  }
}
$('blind-stop').addEventListener('click', endBlind);

// ---- メモ書き出し(Pro) ----
$('notes-export').addEventListener('click', () => {
  if (!isPro()) return openPro('メモの書き出しは Pro の機能です。');
  if (!tracks.length) return;
  const text = formatNotes(
    tracks.map((t, i) => ({
      label: LABELS[i],
      name: t.name,
      integrated: t.integrated,
      peak: t.peak,
      gain: gains[i] ?? 0,
      offsetMs: Math.round(t.offset * 1000),
      note: t.note,
    })),
    lastBlindText,
  );
  const a = document.createElement('a');
  a.href = URL.createObjectURL(new Blob([text], { type: 'text/markdown' }));
  a.download = 'kurabe-notes.md';
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 1000);
  track('notes_export');
});

// ---- Pro ----
const dialog = $('pro-dialog') as HTMLDialogElement;
function renderPro(): void {
  $('pro-btn').textContent = isPro() ? 'Pro ✓' : 'Pro';
}
function openPro(reason = ''): void {
  const r = $('pro-reason');
  r.textContent = reason;
  r.hidden = !reason;
  $('pro-msg').textContent = isPro() ? 'Pro は有効です。ありがとうございます!' : '';
  dialog.showModal();
}
$('pro-btn').addEventListener('click', () => openPro());
$('pro-activate').addEventListener('click', () => {
  const ok = activate(($('pro-key') as HTMLInputElement).value);
  $('pro-msg').textContent = ok ? 'Pro を有効にしました。' : 'キーの形式が正しくありません。';
  renderPro();
});
renderPro();
