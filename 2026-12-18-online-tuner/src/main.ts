import './style.css';
import { detectPitch } from './dsp/pitch';
import { pluck } from './dsp/pluck';
import { centsBetween, noteName, octaveOf, readNote, type NameStyle } from './music/notes';
import {
  getInstrument,
  getTuning,
  nearestString,
  stringNumber,
  targetsOf,
  type Instrument,
  type InstrumentId,
  type StringTarget,
  type Tuning,
} from './music/tunings';
import { activate, isPro } from './pro';
import { IN_TUNE_CENTS, PitchSmoother, TuneProgress } from './tracker';

const $ = <T extends HTMLElement = HTMLElement>(id: string) => document.getElementById(id) as T;
const track = (name: string) => (window as unknown as { svc?: (n: string) => void }).svc?.(name);
const tracked = new Set<string>();
const trackOnce = (name: string) => {
  if (tracked.has(name)) return;
  tracked.add(name);
  track(name);
};

const store = {
  get(k: string): string | null {
    try {
      return localStorage.getItem(`tunetto.${k}`);
    } catch {
      return null;
    }
  },
  set(k: string, v: string): void {
    try {
      localStorage.setItem(`tunetto.${k}`, v);
    } catch {
      /* 保存できなくても動く */
    }
  },
};

const PAGE_PATH: Record<InstrumentId, string> = {
  guitar: '/guitar/',
  bass4: '/bass/',
  bass5: '/bass/',
  ukulele: '/ukulele/',
  chromatic: '/chromatic/',
};

// ---- 状態 ----
const pageInst = ($('page-h1').dataset.instrument ?? 'guitar') as InstrumentId;
const isRoot = location.pathname === '/' || location.pathname === '/index.html';
const queryInst = new URLSearchParams(location.search).get('i');
let inst: Instrument = getInstrument(queryInst ?? (isRoot ? (store.get('inst') ?? pageInst) : pageInst));
let tuning: Tuning | undefined;
let a4 = clampA4(Number(store.get('a4') ?? 440));
let names: NameStyle = store.get('names') === 'ja' ? 'ja' : 'en';
let offsets: number[] = [];
let targets: StringTarget[] = [];
let locked: number | null = null;
const progress = new TuneProgress(0);
const smoother = new PitchSmoother();

let ctx: AudioContext | null = null;
let analyser: AnalyserNode | null = null;
let buf: Float32Array<ArrayBuffer> | null = null;
let running = false;
let toneUntil = 0;

function clampA4(v: number): number {
  return Number.isFinite(v) ? Math.max(430, Math.min(450, Math.round(v))) : 440;
}

// ---- 楽器とチューニング ----
function customKey(): string {
  return `custom.${inst.id}`;
}

function setInstrument(id: InstrumentId, push = false): void {
  inst = getInstrument(id);
  store.set('inst', inst.id);
  for (const a of $('tabs').querySelectorAll<HTMLAnchorElement>('a')) {
    a.setAttribute('aria-current', a.dataset.inst === inst.id ? 'page' : 'false');
  }
  const sel = $<HTMLSelectElement>('tuning');
  sel.innerHTML = '';
  for (const t of inst.tunings) {
    sel.add(new Option(`${t.label}${t.pro && !isPro() ? '(Pro)' : ''}`, t.id));
  }
  if (inst.tunings.length) sel.add(new Option(`カスタム(元: レギュラー)${isPro() ? '' : '(Pro)'}`, 'custom'));
  $('tuning-field').hidden = inst.id === 'chromatic';
  $('auto').closest('label')!.hidden = inst.id === 'chromatic';
  const saved = store.get(`tuning.${inst.id}`) ?? 'standard';
  const savedTuning = saved === 'custom' ? 'custom' : getTuning(inst, saved)?.id;
  setTuning(savedTuning && (saved !== 'custom' || isPro()) && !(getTuning(inst, saved)?.pro && !isPro()) ? savedTuning : 'standard');
  if (push && location.pathname !== PAGE_PATH[inst.id]) {
    history.pushState({ inst: inst.id }, '', PAGE_PATH[inst.id]);
  }
}

function setTuning(id: string): void {
  const sel = $<HTMLSelectElement>('tuning');
  if (inst.id === 'chromatic') {
    tuning = undefined;
    offsets = [];
  } else if (id === 'custom') {
    tuning = inst.tunings[0];
    try {
      offsets = JSON.parse(store.get(customKey()) ?? '[]');
    } catch {
      offsets = [];
    }
  } else {
    tuning = getTuning(inst, id);
    offsets = [];
  }
  if (inst.id !== 'chromatic') {
    sel.value = id === 'custom' ? 'custom' : (tuning?.id ?? 'standard');
    store.set(`tuning.${inst.id}`, sel.value);
  }
  locked = null;
  rebuildTargets();
}

function rebuildTargets(): void {
  targets = tuning ? targetsOf(tuning, a4, offsets) : [];
  progress.reset(targets.length);
  renderStrings();
  renderCustom();
  $('done').hidden = true;
}

function label(midi: number): string {
  return `${noteName(midi, names)}${names === 'en' ? octaveOf(midi) : ''}`;
}

function renderStrings(): void {
  const box = $('strings');
  box.innerHTML = '';
  box.hidden = !targets.length;
  for (const t of targets) {
    const b = document.createElement('button');
    b.type = 'button';
    b.className = 'string';
    b.dataset.index = String(t.index);
    b.innerHTML = `<span class="num">${stringNumber(t.index, targets.length)}弦</span><span class="nm">${label(t.midi)}</span><span class="ok" aria-hidden="true">✓</span>`;
    b.title = `${t.freq.toFixed(2)} Hz — 押すと基準音`;
    b.addEventListener('click', () => {
      if (!($('auto') as HTMLInputElement).checked) locked = t.index;
      playTone(t.freq);
      markStrings(t.index);
    });
    box.append(b);
  }
  markStrings(null);
}

function markStrings(active: number | null): void {
  for (const b of $('strings').querySelectorAll<HTMLButtonElement>('.string')) {
    const i = Number(b.dataset.index);
    b.classList.toggle('active', i === active);
    b.classList.toggle('done', !!progress.done[i]);
  }
}

function renderCustom(): void {
  const box = $('custom');
  const on = $<HTMLSelectElement>('tuning').value === 'custom' && !!tuning;
  box.hidden = !on;
  if (!on) return;
  box.innerHTML = '<span class="muted">弦ごとに半音ずらす:</span>';
  for (const t of targets) {
    const wrap = document.createElement('span');
    wrap.className = 'cst';
    const mk = (txt: string, d: number) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.textContent = txt;
      b.setAttribute('aria-label', `${stringNumber(t.index, targets.length)}弦を半音${d > 0 ? '上げる' : '下げる'}`);
      b.addEventListener('click', () => {
        offsets[t.index] = Math.max(-5, Math.min(5, (offsets[t.index] ?? 0) + d));
        store.set(customKey(), JSON.stringify(offsets));
        rebuildTargets();
      });
      return b;
    };
    wrap.append(mk('▼', -1), document.createTextNode(`${stringNumber(t.index, targets.length)}`), mk('▲', 1));
    box.append(wrap);
  }
}

// ---- 音 ----
async function ensureContext(): Promise<AudioContext> {
  if (!ctx) ctx = new AudioContext();
  if (ctx.state === 'suspended') await ctx.resume();
  return ctx;
}

async function playTone(freq: number): Promise<void> {
  const c = await ensureContext();
  const data = pluck(freq, c.sampleRate, 2.2);
  const ab = c.createBuffer(1, data.length, c.sampleRate);
  ab.copyToChannel(data, 0);
  const src = c.createBufferSource();
  src.buffer = ab;
  src.connect(c.destination);
  src.start();
  // 基準音をマイクが拾って ✓ が付かないよう、鳴っている間は判定を止める
  toneUntil = performance.now() + 2300;
  trackOnce('tone_play');
}

async function start(): Promise<void> {
  const btn = $<HTMLButtonElement>('start');
  btn.disabled = true;
  setHint('マイクの使用を許可してください…');
  try {
    if (!navigator.mediaDevices?.getUserMedia) throw new Error('unsupported');
    const stream = await navigator.mediaDevices.getUserMedia({
      audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false },
    });
    const c = await ensureContext();
    const src = c.createMediaStreamSource(stream);
    analyser = c.createAnalyser();
    analyser.fftSize = 8192;
    src.connect(analyser);
    buf = new Float32Array(analyser.fftSize);
    running = true;
    btn.hidden = true;
    $('display').dataset.state = 'listening';
    setHint(targets.length ? '弦を1本ずつ鳴らしてください' : '音を鳴らしてください');
    trackOnce('tuner_start');
    requestAnimationFrame(loop);
  } catch (e) {
    btn.disabled = false;
    const name = (e as Error).name;
    setHint(
      name === 'NotAllowedError'
        ? 'マイクが許可されていません。アドレスバーのサイト設定でマイクを「許可」にして、もう一度押してください'
        : name === 'NotFoundError'
          ? 'マイクが見つかりません。マイクをつないでからもう一度押してください'
          : 'このブラウザではマイクを使えません。Chrome / Safari / Edge の最新版でお試しください',
    );
  }
}

// ---- 解析ループ ----
let frame = 0;
function loop(now: number): void {
  if (!running || !analyser || !buf || !ctx) return;
  requestAnimationFrame(loop);
  if (frame++ % 2) return; // 30 回/秒で十分
  analyser.getFloatTimeDomainData(buf);
  // 低音の楽器は長い窓、高い楽器は短い窓(反応が速い)
  const n = inst.minFreq < 50 ? 8192 : 4096;
  const seg = buf.subarray(buf.length - n);
  const r = detectPitch(seg, ctx.sampleRate, { minFreq: inst.minFreq * 0.85, maxFreq: inst.maxFreq * 1.15 });
  const f = smoother.push(r ? r.freq : null, now);
  render(f, now, !!r);
}

function render(freq: number | null, now: number, fresh: boolean): void {
  const display = $('display');
  if (freq === null) {
    display.dataset.state = 'listening';
    setNeedle(0, true);
    progress.update(null, null, now);
    markStrings(locked);
    return;
  }
  let cents: number;
  let shown: number;
  let active: number | null = null;
  if (targets.length) {
    const auto = ($('auto') as HTMLInputElement).checked;
    const hit = auto || locked === null ? nearestString(freq, targets) : { target: targets[locked], cents: centsBetween(freq, targets[locked].freq) };
    active = hit.target.index;
    cents = hit.cents;
    shown = hit.target.midi;
  } else {
    const n = readNote(freq, a4, names);
    cents = n.cents;
    shown = n.midi;
  }
  const clamped = Math.max(-50, Math.min(50, cents));
  $('note').textContent = noteName(shown, names);
  $('octave').textContent = names === 'en' ? String(octaveOf(shown)) : '';
  $('cents').textContent = `${cents > 0 ? '+' : cents < 0 ? '−' : '±'}${Math.abs(cents).toFixed(1)}`;
  $('hz').textContent = `${freq.toFixed(2)} Hz`;
  const ok = Math.abs(cents) <= IN_TUNE_CENTS;
  display.dataset.state = ok ? 'ok' : cents < 0 ? 'flat' : 'sharp';
  setNeedle(clamped, false);
  if (Math.abs(cents) > 50) setHint(cents < 0 ? 'かなり低いです(半音以上)。巻き上げてください' : 'かなり高いです(半音以上)。ゆるめてください');
  else if (ok) setHint('ぴったり!そのまま少し鳴らしてください');
  else setHint(cents < 0 ? '♭ 低い → 少し締める' : '♯ 高い → 少しゆるめる');

  if (fresh && now > toneUntil) {
    const newly = progress.update(active, cents, now);
    if (newly !== null && progress.allDone) {
      $('done').hidden = false;
      trackOnce('all_tuned');
    }
  }
  markStrings(active);
}

function setNeedle(cents: number, idle: boolean): void {
  const needle = $('needle');
  needle.style.transform = `rotate(${cents * 1.8}deg)`;
  needle.classList.toggle('idle', idle);
}

function setHint(s: string): void {
  const h = $('hint');
  if (h.textContent !== s) h.textContent = s;
}

// ---- ゲージの目盛り ----
function drawGauge(): void {
  const g = $('ticks');
  const pt = (deg: number, r: number) => {
    const rad = (deg * Math.PI) / 180;
    return [100 + r * Math.sin(rad), 100 - r * Math.cos(rad)].map((v) => v.toFixed(2));
  };
  let html = '';
  for (let c = -50; c <= 50; c += 10) {
    const [x1, y1] = pt(c * 1.8, c % 50 === 0 || c === 0 ? 64 : 70);
    const [x2, y2] = pt(c * 1.8, 78);
    html += `<line x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}" />`;
  }
  g.innerHTML = html;
  const [ax, ay] = pt(-IN_TUNE_CENTS * 1.8, 80);
  const [bx, by] = pt(IN_TUNE_CENTS * 1.8, 80);
  document.querySelector('.arc-ok')!.setAttribute('d', `M ${ax} ${ay} A 80 80 0 0 1 ${bx} ${by}`);
}

// ---- Pro ----
function openPro(reason?: string): void {
  $('pro-msg').textContent = reason ?? '';
  $<HTMLDialogElement>('pro-dialog').showModal();
}

function refreshPro(): void {
  $('pro-btn').classList.toggle('on', isPro());
  $('pro-btn').textContent = isPro() ? 'Pro ✓' : 'Pro';
}

// ---- イベント ----
function bind(): void {
  $('start').addEventListener('click', start);
  for (const a of $('tabs').querySelectorAll<HTMLAnchorElement>('a')) {
    a.addEventListener('click', (e) => {
      e.preventDefault();
      setInstrument(a.dataset.inst as InstrumentId, true);
      smoother.reset();
    });
  }
  window.addEventListener('popstate', () => {
    const st = history.state as { inst?: InstrumentId } | null;
    setInstrument(st?.inst ?? pageInst);
  });
  $<HTMLSelectElement>('tuning').addEventListener('change', (e) => {
    const sel = e.target as HTMLSelectElement;
    const t = sel.value === 'custom' ? null : getTuning(inst, sel.value);
    if ((sel.value === 'custom' || t?.pro) && !isPro()) {
      const picked = sel.options[sel.selectedIndex]?.text.replace('(Pro)', '') ?? '';
      sel.value = store.get(`tuning.${inst.id}`) ?? 'standard';
      openPro(`「${picked}」は Pro で使えます`);
      return;
    }
    setTuning(sel.value);
  });
  const stepA4 = (d: number) => {
    a4 = clampA4(a4 + d);
    store.set('a4', String(a4));
    $('a4').textContent = String(a4);
    rebuildTargets();
  };
  $('a4-down').addEventListener('click', () => stepA4(-1));
  $('a4-up').addEventListener('click', () => stepA4(1));
  $('names').addEventListener('click', () => {
    names = names === 'en' ? 'ja' : 'en';
    store.set('names', names);
    applyNames();
    renderStrings();
  });
  $('auto').addEventListener('change', () => {
    locked = null;
  });
  $('reset').addEventListener('click', () => {
    progress.reset(targets.length);
    $('done').hidden = true;
    markStrings(null);
  });
  $('pro-btn').addEventListener('click', () => openPro());
  $('pro-activate').addEventListener('click', () => {
    const ok = activate($<HTMLInputElement>('pro-key').value);
    $('pro-msg').textContent = ok ? 'Pro を有効にしました。ありがとうございます!' : 'キーの形式が正しくありません';
    if (ok) {
      refreshPro();
      setInstrument(inst.id);
    }
  });
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) ctx?.suspend();
    else if (running) ctx?.resume();
  });
}

function applyNames(): void {
  $('names').textContent = names === 'en' ? 'C D E' : 'ドレミ';
  $('names').setAttribute('aria-pressed', String(names === 'ja'));
}

$('a4').textContent = String(a4);
applyNames();
drawGauge();
refreshPro();
bind();
setInstrument(inst.id);
