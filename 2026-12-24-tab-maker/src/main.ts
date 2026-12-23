import './style.css';
import {
  FREE_MAX_MEASURES,
  INSTRUMENTS,
  type InstId,
  MAX_MEASURES,
  type Pos,
  type Score,
  type Tech,
  advance,
  changeTuning,
  clearCell,
  colAt,
  combineFret,
  deleteCol,
  insertColBefore,
  insertMeasureAfter,
  newScore,
  noteCount,
  retreat,
  sampleScore,
  setDur,
  setFret,
  toggleDot,
  toggleTech,
} from './core/model';
import { toAscii } from './core/ascii';
import { PRINT_THEME, type Rendered, type Theme, hitTest, renderSvg } from './core/render';
import { fromHash, pack, shareHash, unpack } from './core/share';
import { schedule, toMidi } from './core/timing';
import { activate, isPro } from './core/license';

const track = (n: string) => (window as unknown as { svc?: (n: string) => void }).svc?.(n);
const $ = <T extends HTMLElement>(id: string) => document.getElementById(id) as T;
const STORE = 'tabkaku.score';
const CREDIT = 'TabKaku で作成 — tabkaku.pages.dev';

let score: Score;
let cur: Pos = { m: 0, c: 0, s: 0 };
let curDur = 4;
let lastDigit: { at: number; pos: string; v: number } | null = null;
let rendered: Rendered | null = null;
const undo: string[] = [];
const redo: string[] = [];

// ---------- 読み込み ----------
function load(): Score {
  const fromUrl = fromHash(location.hash);
  if (fromUrl) return fromUrl;
  try {
    const saved = localStorage.getItem(STORE);
    const sc = saved ? unpack(saved) : null;
    if (sc) return sc;
  } catch {
    /* localStorage が使えない環境 */
  }
  return sampleScore();
}

let saveTimer = 0;
function save() {
  clearTimeout(saveTimer);
  saveTimer = window.setTimeout(() => {
    try {
      localStorage.setItem(STORE, pack(score));
    } catch {
      /* 保存できなくても編集は続けられる */
    }
  }, 300);
}

const maxMeasures = () => (isPro() ? MAX_MEASURES : FREE_MAX_MEASURES);
const credit = () => (isPro() ? undefined : CREDIT);

/** 変更の前に呼ぶ(元に戻す用) */
function snapshot() {
  undo.push(pack(score));
  if (undo.length > 200) undo.shift();
  redo.length = 0;
}

function changed() {
  if (location.hash) history.replaceState(null, '', location.pathname);
  save();
  draw();
}

function clampCursor() {
  cur.m = Math.max(0, Math.min(score.measures.length - 1, cur.m));
  cur.c = Math.max(0, Math.min(score.measures[cur.m].cols.length - 1, cur.c));
  cur.s = Math.max(0, Math.min(score.tuning.length - 1, cur.s));
}

// ---------- 描画 ----------
function screenTheme(): Theme {
  const cs = getComputedStyle(document.documentElement);
  const v = (n: string) => cs.getPropertyValue(n).trim();
  return { bg: v('--card'), ink: v('--ink'), line: v('--staff'), sub: v('--sub'), accent: v('--accent'), cursor: v('--cursor'), warn: v('--warn') };
}

let playingCol: { m: number; c: number } | null = null;
const sheet = $<HTMLDivElement>('sheet');

function draw() {
  clampCursor();
  const width = Math.max(360, sheet.clientWidth || 900);
  rendered = renderSvg(score, { width, theme: screenTheme(), cursor: cur, playing: playingCol });
  sheet.innerHTML = rendered.svg;
  $('ascii').textContent = toAscii(score, { credit: credit() });
  $('count').textContent = `${score.measures.length} 小節 / ${noteCount(score)} 音` + (isPro() ? '' : `(無料版は ${FREE_MAX_MEASURES} 小節まで)`);
  document.querySelectorAll<HTMLButtonElement>('[data-dur]').forEach((b) => {
    const d = colAt(score, cur).d;
    const base = ({ 12: 8, 6: 4, 3: 2 } as Record<number, number>)[d] ?? d;
    b.classList.toggle('on', Number(b.dataset.dur) === base);
  });
  $('b-dot').classList.toggle('on', [12, 6, 3].includes(colAt(score, cur).d));
  const cell = colAt(score, cur).n[cur.s];
  document.querySelectorAll<HTMLButtonElement>('[data-tech]').forEach((b) => b.classList.toggle('on', cell?.t === b.dataset.tech));
  // カーソルが見えるようにスクロール
  const box = sheet.querySelector('.cur') as SVGGraphicsElement | null;
  if (box && document.activeElement === sheet) box.scrollIntoView({ block: 'nearest', inline: 'nearest' });
}

function syncMeta() {
  $<HTMLInputElement>('f-title').value = score.title;
  $<HTMLInputElement>('f-artist').value = score.artist;
  $<HTMLInputElement>('f-bpm').value = String(score.bpm);
  $<HTMLSelectElement>('f-beats').value = String(score.beats);
  const inst = $<HTMLSelectElement>('f-inst');
  inst.innerHTML = Object.values(INSTRUMENTS)
    .map((i) => `<option value="${i.id}">${i.label}</option>`)
    .join('');
  inst.value = score.inst;
  fillTunings();
}

function fillTunings() {
  const sel = $<HTMLSelectElement>('f-tuning');
  const tunings = INSTRUMENTS[score.inst].tunings;
  sel.innerHTML = tunings.map((t) => `<option value="${t.id}">${t.label}</option>`).join('');
  const match = tunings.find((t) => t.notes.join() === score.tuning.join());
  if (!match) sel.insertAdjacentHTML('beforeend', '<option value="custom">共有されたチューニング</option>');
  sel.value = match ? match.id : 'custom';
}

let toastTimer = 0;
function toast(msg: string) {
  const t = $('toast');
  t.textContent = msg;
  t.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = window.setTimeout(() => (t.hidden = true), 2600);
}

function showPro(reason?: string) {
  const r = $('pro-reason');
  r.hidden = !reason;
  r.textContent = reason ?? '';
  $<HTMLDialogElement>('pro-dialog').showModal();
}

// ---------- 編集 ----------
const posKey = (p: Pos) => `${p.m}.${p.c}.${p.s}`;

function inputDigit(d: number) {
  snapshot();
  const now = Date.now();
  const prev = lastDigit && lastDigit.pos === posKey(cur) && now - lastDigit.at < 900 ? lastDigit.v : null;
  const v = combineFret(prev, d);
  setFret(score, cur, v);
  lastDigit = v >= 10 ? null : { at: now, pos: posKey(cur), v };
  changed();
}

function move(next: Pos | null) {
  if (!next) {
    showPro(`無料版は ${FREE_MAX_MEASURES} 小節までです。`);
    return;
  }
  cur = next;
  lastDigit = null;
  draw();
}

function applyDur(d: number) {
  snapshot();
  curDur = d;
  setDur(score, cur, d);
  changed();
}

function applyTech(t: Tech) {
  snapshot();
  if (!toggleTech(score, cur, t)) {
    undo.pop();
    toast('先にフレットを入力してください');
    return;
  }
  changed();
}

function onKey(e: KeyboardEvent) {
  const k = e.key;
  const mod = e.ctrlKey || e.metaKey;
  if (mod && (k === 'z' || k === 'Z')) {
    e.preventDefault();
    e.shiftKey ? doRedo() : doUndo();
    return;
  }
  if (mod && (k === 'y' || k === 'Y')) {
    e.preventDefault();
    doRedo();
    return;
  }
  if (mod || e.altKey) return;
  const lower = k.length === 1 ? k.toLowerCase() : k;
  let handled = true;
  if (/^[0-9]$/.test(k)) inputDigit(Number(k));
  else if (k === 'ArrowRight' || k === 'Tab') {
    snapshot();
    const before = undo[undo.length - 1];
    const next = advance(score, cur, maxMeasures());
    if (next) {
      // 新しく足した列は今の長さを引き継ぐ
      if (pack(score) !== before) {
        setDur(score, next, Math.min(curDur, colAt(score, next).d));
        save();
      } else undo.pop();
    } else undo.pop();
    move(next);
  } else if (k === 'ArrowLeft') move(retreat(score, cur));
  else if (k === 'ArrowUp') move({ ...cur, s: Math.max(0, cur.s - 1) });
  else if (k === 'ArrowDown') move({ ...cur, s: Math.min(score.tuning.length - 1, cur.s + 1) });
  else if (k === 'Backspace' || k === 'Delete') {
    snapshot();
    if (e.shiftKey) cur = deleteCol(score, cur);
    else clearCell(score, cur);
    changed();
  } else if (k === 'Enter') addMeasure();
  else if (lower === 'i' || k === 'Insert') {
    snapshot();
    cur = insertColBefore(score, cur);
    changed();
  } else if (lower === 'x') {
    snapshot();
    setFret(score, cur, -1);
    changed();
  } else if ('qwert'.includes(lower) && lower.length === 1) applyDur([16, 8, 4, 2, 1]['qwert'.indexOf(lower)]);
  else if (k === '.') {
    snapshot();
    toggleDot(score, cur);
    changed();
  } else if (lower === 'h' || lower === 'p' || lower === 'b' || k === '/' || k === '\\' || k === '~') applyTech(k === '~' ? '~' : (lower as Tech));
  else if (lower === 'v') applyTech('~');
  else if (lower === 's') applyTech('/');
  else if (k === ' ') togglePlay();
  else handled = false;
  if (handled) e.preventDefault();
}

function addMeasure() {
  snapshot();
  const p = insertMeasureAfter(score, cur.m, maxMeasures());
  if (!p) {
    undo.pop();
    showPro(`無料版は ${FREE_MAX_MEASURES} 小節までです。`);
    return;
  }
  cur = { ...p, s: cur.s };
  setDur(score, cur, curDur);
  changed();
}

function restore(state: string) {
  const sc = unpack(state);
  if (!sc) return;
  score = sc;
  syncMeta();
  changed();
}
function doUndo() {
  const s = undo.pop();
  if (!s) return;
  redo.push(pack(score));
  restore(s);
}
function doRedo() {
  const s = redo.pop();
  if (!s) return;
  undo.push(pack(score));
  restore(s);
}

// ---------- 試聴(Karplus-Strong の簡単な弦の音)----------
let ctx: AudioContext | null = null;
let master: GainNode | null = null;
let raf = 0;
const bufCache = new Map<number, AudioBuffer>();

function pluck(ac: AudioContext, midi: number): AudioBuffer {
  const hit = bufCache.get(midi);
  if (hit) return hit;
  const sr = ac.sampleRate;
  const len = Math.floor(sr * (midi < 45 ? 2.2 : 1.6));
  const buf = ac.createBuffer(1, len, sr);
  const out = buf.getChannelData(0);
  const freq = 440 * 2 ** ((midi - 69) / 12);
  const period = Math.max(2, Math.round(sr / freq));
  const ring = new Float32Array(period);
  let seed = midi * 9301 + 49297;
  for (let i = 0; i < period; i++) {
    seed = (seed * 9301 + 49297) % 233280;
    ring[i] = seed / 116640 - 1;
  }
  const decay = midi < 45 ? 0.998 : 0.996;
  let idx = 0;
  let prev = 0;
  for (let i = 0; i < len; i++) {
    const nextIdx = (idx + 1) % period;
    const v = decay * 0.5 * (ring[idx] + ring[nextIdx]);
    prev = prev * 0.2 + v * 0.8;
    ring[idx] = v;
    out[i] = prev * 0.5;
    idx = nextIdx;
  }
  bufCache.set(midi, buf);
  return buf;
}

function stop() {
  cancelAnimationFrame(raf);
  if (master) {
    master.gain.setTargetAtTime(0, master.context.currentTime, 0.02);
    const m = master;
    setTimeout(() => m.disconnect(), 200);
  }
  master = null;
  playingCol = null;
  $('b-play').textContent = '▶ 試聴';
  draw();
}

function play(fromStart = false) {
  ctx ??= new AudioContext();
  void ctx.resume();
  const ac = ctx;
  const plan = schedule(score);
  if (!plan.notes.length) {
    toast('音がまだありません');
    return;
  }
  // カーソルの小節から再生(最後なら頭から)
  const startCol = fromStart ? 0 : plan.cols.findIndex((c) => c.m === cur.m && c.c === 0);
  const offset = plan.cols[Math.max(0, startCol)].time;
  master = ac.createGain();
  master.gain.value = 0.8;
  master.connect(ac.destination);
  const g0 = master;
  const t0 = ac.currentTime + 0.08 - offset;
  for (const nt of plan.notes) {
    if (nt.time < offset - 1e-6) continue;
    const src = ac.createBufferSource();
    src.buffer = pluck(ac, nt.midi);
    const g = ac.createGain();
    const at = t0 + nt.time;
    const end = at + nt.dur;
    g.gain.setValueAtTime(nt.tech === 'h' || nt.tech === 'p' ? 0.6 : 0.9, at);
    g.gain.setValueAtTime(0.9, end);
    g.gain.linearRampToValueAtTime(0, end + 0.08);
    if (nt.tech === 'b') src.detune.setValueAtTime(0, at), src.detune.linearRampToValueAtTime(200, at + Math.min(0.2, nt.dur * 0.6));
    if (nt.tech === '~') {
      const lfo = ac.createOscillator();
      const depth = ac.createGain();
      lfo.frequency.value = 5.5;
      depth.gain.value = 25;
      lfo.connect(depth).connect(src.detune);
      lfo.start(at);
      lfo.stop(end + 0.1);
    }
    src.connect(g).connect(g0);
    src.start(at);
    src.stop(end + 0.1);
  }
  $('b-play').textContent = '■ 停止';
  track('preview_play');
  const tick = () => {
    if (master !== g0) return;
    const now = ac.currentTime - t0;
    if (now >= plan.total) {
      if ($<HTMLInputElement>('f-loop').checked) {
        master = null;
        g0.disconnect();
        play(startCol <= 0);
        return;
      }
      stop();
      return;
    }
    const col = plan.cols.find((c) => now >= c.time && now < c.time + c.dur) ?? null;
    if (col && (playingCol?.m !== col.m || playingCol?.c !== col.c)) {
      playingCol = { m: col.m, c: col.c };
      draw();
    }
    raf = requestAnimationFrame(tick);
  };
  raf = requestAnimationFrame(tick);
}

function togglePlay() {
  if (master) stop();
  else play();
}

// ---------- 書き出し ----------
const fileBase = () => (score.title.trim() || 'tab').replace(/[\\/:*?"<>|#&'\s]+/g, '_').slice(0, 60);

function download(blob: Blob, name: string) {
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = name;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(a.href), 4000);
}

async function exportPng() {
  const r = renderSvg(score, { width: 1000, theme: PRINT_THEME, credit: credit() });
  const img = new Image();
  img.src = 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(r.svg);
  await img.decode();
  const scale = 2;
  const canvas = document.createElement('canvas');
  canvas.width = r.width * scale;
  canvas.height = r.height * scale;
  const g = canvas.getContext('2d')!;
  g.scale(scale, scale);
  g.drawImage(img, 0, 0);
  const blob = await new Promise<Blob | null>((res) => canvas.toBlob(res, 'image/png'));
  if (!blob) return toast('画像を作れませんでした');
  download(blob, `${fileBase()}.png`);
  track('tab_export');
  toast('PNG を保存しました');
}

function printPdf() {
  const r = renderSvg(score, { width: 760, theme: PRINT_THEME, credit: credit() });
  $('print-area').innerHTML = r.svg;
  track('tab_export');
  window.print();
}

async function copy(text: string): Promise<boolean> {
  try {
    await navigator.clipboard.writeText(text);
    return true;
  } catch {
    window.prompt('コピーしてください', text);
    return false;
  }
}

// ---------- イベント ----------
function bind() {
  sheet.addEventListener('keydown', onKey);
  sheet.addEventListener('pointerdown', (e) => {
    if (!rendered) return;
    const svg = sheet.querySelector('svg');
    if (!svg) return;
    const rect = svg.getBoundingClientRect();
    const x = ((e.clientX - rect.left) / rect.width) * rendered.width;
    const y = ((e.clientY - rect.top) / rect.height) * rendered.height;
    const p = hitTest(rendered.boxes, score.tuning.length, x, y);
    if (p) {
      cur = p;
      lastDigit = null;
      draw();
    }
    sheet.focus({ preventScroll: true });
  });

  document.querySelectorAll<HTMLButtonElement>('.pad [data-key]').forEach((b) =>
    b.addEventListener('click', () => {
      onKey(new KeyboardEvent('keydown', { key: b.dataset.key! }));
    }),
  );
  document.querySelectorAll<HTMLButtonElement>('[data-dur]').forEach((b) => b.addEventListener('click', () => applyDur(Number(b.dataset.dur))));
  document.querySelectorAll<HTMLButtonElement>('[data-tech]').forEach((b) => b.addEventListener('click', () => applyTech(b.dataset.tech as Tech)));
  $('b-dot').addEventListener('click', () => {
    snapshot();
    toggleDot(score, cur);
    changed();
  });
  $('b-mute').addEventListener('click', () => {
    snapshot();
    setFret(score, cur, -1);
    changed();
  });
  $('b-inscol').addEventListener('click', () => {
    snapshot();
    cur = insertColBefore(score, cur);
    changed();
  });
  $('b-delcol').addEventListener('click', () => {
    snapshot();
    cur = deleteCol(score, cur);
    changed();
  });
  $('b-addmeas').addEventListener('click', addMeasure);
  $('b-undo').addEventListener('click', doUndo);
  $('b-redo').addEventListener('click', doRedo);
  $('b-play').addEventListener('click', togglePlay);

  $<HTMLInputElement>('f-title').addEventListener('input', (e) => {
    score.title = (e.target as HTMLInputElement).value;
    changed();
  });
  $<HTMLInputElement>('f-artist').addEventListener('input', (e) => {
    score.artist = (e.target as HTMLInputElement).value;
    changed();
  });
  $<HTMLInputElement>('f-bpm').addEventListener('change', (e) => {
    const v = Number((e.target as HTMLInputElement).value);
    score.bpm = Number.isFinite(v) ? Math.max(30, Math.min(300, Math.round(v))) : 100;
    (e.target as HTMLInputElement).value = String(score.bpm);
    changed();
  });
  $<HTMLSelectElement>('f-beats').addEventListener('change', (e) => {
    snapshot();
    score.beats = Number((e.target as HTMLSelectElement).value);
    changed();
  });
  $<HTMLSelectElement>('f-inst').addEventListener('change', (e) => {
    const id = (e.target as HTMLSelectElement).value as InstId;
    snapshot();
    const lost = changeTuning(score, id, INSTRUMENTS[id].tunings[0].notes);
    fillTunings();
    changed();
    if (lost) toast(`${lost} 個の音は新しい楽器の音域に入らないため消しました(元に戻すで復元)`);
  });
  $<HTMLSelectElement>('f-tuning').addEventListener('change', (e) => {
    const t = INSTRUMENTS[score.inst].tunings.find((x) => x.id === (e.target as HTMLSelectElement).value);
    if (!t) return;
    snapshot();
    // チューニングだけ変えるときはフレット番号をそのまま残す(押さえる場所が同じ)
    score.tuning = [...t.notes];
    fillTunings();
    changed();
  });

  $('b-png').addEventListener('click', () => void exportPng());
  $('b-print').addEventListener('click', printPdf);
  $('b-text').addEventListener('click', async () => {
    if (await copy(toAscii(score, { credit: credit() }))) toast('テキスト TAB をコピーしました');
    track('tab_export');
  });
  $('b-share').addEventListener('click', async () => {
    const url = location.origin + location.pathname + shareHash(score);
    if (await copy(url)) toast('共有URL をコピーしました');
    track('share_url');
  });
  $('b-midi').addEventListener('click', () => {
    if (!isPro()) return showPro('MIDI 書き出しは Pro の機能です。');
    download(new Blob([toMidi(score) as BlobPart], { type: 'audio/midi' }), `${fileBase()}.mid`);
    track('tab_export');
    toast('MIDI を保存しました');
  });
  $('b-new').addEventListener('click', () => {
    if (!confirm('今の譜面を消して新しく作りますか?(元に戻すで復元できます)')) return;
    snapshot();
    stop();
    score = newScore(score.inst);
    cur = { m: 0, c: 0, s: 0 };
    syncMeta();
    changed();
  });

  $('pro-btn').addEventListener('click', () => showPro());
  $('pro-activate').addEventListener('click', () => {
    const ok = activate($<HTMLInputElement>('pro-key').value);
    $('pro-msg').textContent = ok ? 'Pro を有効にしました。ありがとうございます!' : 'キーの形式が正しくありません。';
    if (ok) {
      $('pro-btn').classList.add('on');
      draw();
    }
  });

  window.addEventListener('hashchange', () => {
    const sc = fromHash(location.hash);
    if (!sc) return;
    snapshot();
    score = sc;
    cur = { m: 0, c: 0, s: 0 };
    syncMeta();
    draw();
  });
  let rt = 0;
  window.addEventListener('resize', () => {
    clearTimeout(rt);
    rt = window.setTimeout(draw, 120);
  });
  matchMedia('(prefers-color-scheme: dark)').addEventListener?.('change', draw);
}

score = load();
syncMeta();
if (isPro()) $('pro-btn').classList.add('on');
bind();
draw();
