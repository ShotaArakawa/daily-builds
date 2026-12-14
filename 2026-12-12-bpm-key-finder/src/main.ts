import './style.css';
import { decodeFile, playWithClick, toAnalysisPcm, type Playback } from './audio';
import { ANALYSIS_RATE, type Analysis } from './dsp/analyze';
import type { TempoOptions } from './dsp/tempo';
import { confidenceLabel, fmtBpm, fmtTime, rowText, shareText, toCsv, type Row } from './format';
import { camelot, compatibleKeys, keyJa, keyName, keyShort, signed, transposeTable } from './keys';
import { activate, FREE_BATCH_LIMIT, isPro } from './pro';
import { TapTempo } from './tap';
import AnalyzerWorker from './worker?worker';

// 利用イベントを service-metrics に送る(計測スクリプトが無い環境では何もしない)
function track(name: string) {
  try {
    (window as unknown as { svc?: (n: string) => void }).svc?.(name);
  } catch {
    /* 計測の失敗はアプリに影響させない */
  }
}

const SITE = 'https://keytempo.pages.dev';
const $ = <T extends HTMLElement>(id: string) => document.getElementById(id) as T;
const esc = (s: string) => s.replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]!);

interface Item extends Row {
  id: number;
  el: HTMLElement;
  buffer: AudioBuffer | null;
  status: 'loading' | 'done' | 'error';
  error?: string;
}

const items: Item[] = [];
let nextId = 1;
let playing: { id: number; pb: Playback } | null = null;
/** 再生用に音声を保持しておく曲数(メモリ節約) */
const KEEP_BUFFERS = 6;

// ---- 解析(Web Worker) ----
const worker = new AnalyzerWorker();
const pending = new Map<number, (r: { result?: Analysis; error?: string }) => void>();
worker.onmessage = (e: MessageEvent<{ id: number; result?: Analysis; error?: string }>) => {
  pending.get(e.data.id)?.(e.data);
  pending.delete(e.data.id);
};
function runWorker(id: number, pcm: Float32Array, tempo: TempoOptions): Promise<Analysis> {
  return new Promise((resolve, reject) => {
    pending.set(id, (r) => (r.result ? resolve(r.result) : reject(new Error(r.error ?? '解析に失敗しました'))));
    worker.postMessage({ id, pcm, sampleRate: ANALYSIS_RATE, tempo }, [pcm.buffer]);
  });
}

function tempoOptions(): TempoOptions {
  if (!isPro()) return {};
  const min = Number(($('range-min') as HTMLInputElement).value);
  const max = Number(($('range-max') as HTMLInputElement).value);
  if (min >= 40 && max <= 250 && max >= min * 2) return { minBpm: min, maxBpm: max };
  return {};
}

// 1曲ずつ順番に処理(同時に複数デコードするとメモリを食うため)
let queue: Promise<void> = Promise.resolve();

function addFiles(files: File[]) {
  const audio = files.filter((f) => f.type.startsWith('audio/') || f.type.startsWith('video/') || /\.(mp3|wav|m4a|aac|flac|ogg|opus|aiff?|mp4)$/i.test(f.name));
  if (audio.length === 0) {
    toast('音声ファイルを選んでください');
    return;
  }
  let list = audio;
  if (!isPro() && audio.length > FREE_BATCH_LIMIT) {
    list = audio.slice(0, FREE_BATCH_LIMIT);
    toast(`無料版は一度に${FREE_BATCH_LIMIT}曲までです(Pro で何曲でも)`);
  }
  for (const file of list) {
    const item: Item = { id: nextId++, name: file.name, el: document.createElement('article'), buffer: null, status: 'loading', bpm: null, analysis: null as unknown as Analysis };
    item.el.className = 'result card';
    items.unshift(item);
    $('results').prepend(item.el);
    render(item);
    queue = queue.then(() => process(item, file));
  }
  updateBulk();
}

async function process(item: Item, file: File) {
  try {
    const buf = await decodeFile(file);
    item.buffer = buf;
    const pcm = await toAnalysisPcm(buf);
    item.analysis = await runWorker(item.id, pcm, tempoOptions());
    item.bpm = item.analysis.tempo?.bpm ?? null;
    item.status = 'done';
    track('analyze_done');
    releaseOldBuffers();
  } catch (e) {
    item.status = 'error';
    item.error = e instanceof DOMException || /decode/i.test(String(e)) ? 'この形式は読み込めませんでした(mp3 / wav / m4a をお試しください)' : String((e as Error).message ?? e);
  }
  render(item);
  updateBulk();
}

function releaseOldBuffers() {
  items.filter((i) => i.buffer).slice(KEEP_BUFFERS).forEach((i) => {
    if (playing?.id === i.id) return;
    i.buffer = null;
    render(i);
  });
}

// ---- 表示 ----
function render(item: Item) {
  const el = item.el;
  if (item.status === 'loading') {
    el.innerHTML = `<div class="r-head"><span class="r-name">${esc(item.name)}</span></div><div class="loading"><span class="spinner"></span>解析中…</div>`;
    return;
  }
  if (item.status === 'error') {
    el.innerHTML = `<div class="r-head"><span class="r-name">${esc(item.name)}</span><button class="x" data-act="remove" aria-label="削除">×</button></div><p class="err">${esc(item.error ?? '')}</p>`;
    bind(item);
    return;
  }
  const a = item.analysis;
  const t = a.tempo;
  const k = a.key;
  const isPlaying = playing?.id === item.id;
  const tuning = k && Math.abs(k.tuningHz - 440) >= 1.5 ? `<span class="chip warn" title="A=440Hz からずれています">A=${k.tuningHz}Hz</span>` : '';
  el.innerHTML = `
    <div class="r-head">
      <span class="r-name" title="${esc(item.name)}">${esc(item.name)}</span>
      <span class="muted">${fmtTime(a.duration)}</span>
      <button class="x" data-act="remove" aria-label="削除">×</button>
    </div>
    <div class="r-main">
      <div class="big">
        <div class="label">BPM</div>
        <div class="value" data-testid="bpm">${fmtBpm(item.bpm)}</div>
        ${t ? `<div class="sub">信頼度 ${confidenceLabel(t.confidence)} <button data-act="half" class="mini">÷2</button><button data-act="double" class="mini">×2</button>${item.bpm !== t.bpm ? `<button data-act="orig" class="mini">元に戻す</button>` : ''}</div>` : '<div class="sub">テンポを判定できませんでした</div>'}
      </div>
      <div class="big">
        <div class="label">KEY</div>
        <div class="value" data-testid="key">${k ? esc(keyShort(k.key)) : '—'}</div>
        ${k ? `<div class="sub">${esc(keyName(k.key))}(${esc(keyJa(k.key))})<span class="chip">${camelot(k.key)}</span>${tuning}</div>` : '<div class="sub">キーを判定できませんでした</div>'}
      </div>
    </div>
    ${k ? `<div class="alts muted">ほかの候補: ${k.others.map((o) => `${esc(keyShort(o))}(${camelot(o)})`).join(' / ')}</div>` : ''}
    <div class="r-actions">
      ${t && item.bpm ? `<button data-act="play" class="primary" ${item.buffer ? '' : 'disabled title="もう一度ファイルを入れると再生できます"'}>${isPlaying ? '■ 停止' : '▶ クリックを重ねて再生'}</button>` : ''}
      <button data-act="copy">コピー</button>
      <button data-act="share">X でシェア</button>
    </div>
    ${
      k
        ? `<details class="more"><summary>カラオケのキー変更表・ミックスしやすいキー</summary>
      <div class="tt">${transposeTable(k.key)
        .map((r) => `<div class="${r.shift === 0 ? 'cur' : ''}"><b>${signed(r.shift)}</b> ${esc(keyShort(r.key))}</div>`)
        .join('')}</div>
      <p class="muted">DJ でつなぎやすいキー: ${compatibleKeys(k.key).map((c) => `${esc(keyShort(c))}(${camelot(c)})`).join(' / ')}</p>
      <p class="muted">音量: ピーク ${Number.isFinite(a.peakDb) ? a.peakDb : '-∞'} dBFS / 平均 ${Number.isFinite(a.rmsDb) ? a.rmsDb : '-∞'} dBFS</p>
    </details>`
        : ''
    }`;
  bind(item);
}

function bind(item: Item) {
  item.el.querySelectorAll<HTMLButtonElement>('[data-act]').forEach((b) =>
    b.addEventListener('click', () => act(item, b.dataset.act!)),
  );
}

function act(item: Item, action: string) {
  const t = item.analysis?.tempo;
  switch (action) {
    case 'remove':
      if (playing?.id === item.id) stop();
      items.splice(items.indexOf(item), 1);
      item.el.remove();
      updateBulk();
      return;
    case 'half':
      if (item.bpm) item.bpm = Math.round((item.bpm / 2) * 10) / 10;
      break;
    case 'double':
      if (item.bpm) item.bpm = Math.round(item.bpm * 20) / 10;
      break;
    case 'orig':
      item.bpm = t?.bpm ?? null;
      break;
    case 'play': {
      const wasMe = playing?.id === item.id;
      stop();
      if (!wasMe && item.buffer && item.bpm && t) {
        // ÷2 / ×2 でも拍の位置は同じ起点から数える
        playing = { id: item.id, pb: playWithClick(item.buffer, item.bpm, t.firstBeat) };
        const id = item.id;
        window.setTimeout(() => {
          if (playing?.id === id) stop();
        }, (item.buffer.duration + 0.5) * 1000);
      }
      break;
    }
    case 'copy':
      void copy(rowText(item));
      return;
    case 'share': {
      const url = `https://x.com/intent/post?text=${encodeURIComponent(shareText(item, SITE))}`;
      window.open(url, '_blank', 'noopener');
      return;
    }
  }
  render(item);
}

function stop() {
  if (!playing) return;
  const prev = items.find((i) => i.id === playing!.id);
  playing.pb.stop();
  playing = null;
  if (prev) render(prev);
}

function doneItems(): Item[] {
  return items.filter((i) => i.status === 'done').reverse();
}

function updateBulk() {
  const done = doneItems();
  $('bulk').hidden = items.length === 0;
  $('bulk-count').textContent = `${done.length}曲`;
}

async function copy(text: string) {
  try {
    await navigator.clipboard.writeText(text);
    toast('コピーしました');
  } catch {
    toast('コピーできませんでした');
  }
}

let toastTimer = 0;
function toast(msg: string) {
  let el = document.querySelector<HTMLDivElement>('.toast');
  if (!el) {
    el = document.createElement('div');
    el.className = 'toast';
    el.setAttribute('role', 'status');
    document.body.append(el);
  }
  el.textContent = msg;
  el.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = window.setTimeout(() => el!.classList.remove('show'), 2400);
}

// ---- ファイル入力 ----
const drop = $('drop');
const input = $('file') as HTMLInputElement;
input.addEventListener('change', () => {
  addFiles([...(input.files ?? [])]);
  input.value = '';
});
drop.addEventListener('keydown', (e) => {
  if (e.key === 'Enter' || e.key === ' ') {
    e.preventDefault();
    input.click();
  }
});
['dragenter', 'dragover'].forEach((ev) =>
  window.addEventListener(ev, (e) => {
    e.preventDefault();
    drop.classList.add('over');
  }),
);
['dragleave', 'drop'].forEach((ev) =>
  window.addEventListener(ev, (e) => {
    e.preventDefault();
    if (ev === 'dragleave' && (e as DragEvent).relatedTarget) return;
    drop.classList.remove('over');
  }),
);
window.addEventListener('drop', (e) => addFiles([...((e as DragEvent).dataTransfer?.files ?? [])]));

$('btn-copy-all').addEventListener('click', () => {
  const done = doneItems();
  if (done.length) void copy(done.map(rowText).join('\n'));
});
$('btn-csv').addEventListener('click', () => {
  if (!isPro()) {
    openPro('CSV 書き出しは Pro の機能です');
    return;
  }
  const blob = new Blob([toCsv(doneItems())], { type: 'text/csv' });
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = 'keytempo.csv';
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 1000);
});
$('btn-clear').addEventListener('click', () => {
  stop();
  items.splice(0).forEach((i) => i.el.remove());
  updateBulk();
});

// ---- タップテンポ ----
const tapper = new TapTempo();
const tapBtn = $('tap-btn');
function doTap() {
  const bpm = tapper.tap(performance.now());
  $('tap-bpm').textContent = fmtBpm(bpm);
  $('tap-count').textContent = `${tapper.count} 回`;
  tapBtn.classList.remove('hit');
  void tapBtn.offsetWidth;
  tapBtn.classList.add('hit');
}
tapBtn.addEventListener('pointerdown', (e) => {
  e.preventDefault();
  doTap();
});
tapBtn.addEventListener('keydown', (e) => {
  if (e.key === 'Enter') doTap();
});
window.addEventListener('keydown', (e) => {
  const tag = (e.target as HTMLElement).tagName;
  if (e.code === 'Space' && !['INPUT', 'TEXTAREA', 'BUTTON', 'SUMMARY', 'LABEL'].includes(tag)) {
    e.preventDefault();
    doTap();
  }
});
$('tap-reset').addEventListener('click', () => {
  tapper.reset();
  $('tap-bpm').textContent = '—';
  $('tap-count').textContent = '0 回';
});

// ---- Pro ----
const dialog = $('pro-dialog') as HTMLDialogElement;
function syncPro() {
  const pro = isPro();
  document.body.classList.toggle('is-pro', pro);
  $('pro-btn').textContent = pro ? 'Pro ✓' : 'Pro';
  $('range-box').hidden = !pro;
  $('pro-msg').textContent = pro ? 'Pro が有効です。BPM の範囲は次に入れる曲から反映されます。' : '';
  ($('pro-key') as HTMLInputElement).hidden = pro;
  $('pro-activate').hidden = pro;
  $('drop').querySelector('.drop-sub')!.textContent = pro ? 'またはタップしてファイルを選ぶ(何曲でもまとめて OK)' : `またはタップしてファイルを選ぶ(無料版は一度に${FREE_BATCH_LIMIT}曲まで)`;
}
function openPro(msg = '') {
  syncPro();
  if (msg) $('pro-msg').textContent = msg;
  dialog.showModal();
}
$('pro-btn').addEventListener('click', () => openPro());
$('pro-activate').addEventListener('click', () => {
  const ok = activate(($('pro-key') as HTMLInputElement).value);
  syncPro();
  $('pro-msg').textContent = ok ? 'Pro を有効にしました。ありがとうございます!' : 'キーの形式が正しくありません';
});
try {
  const saved = localStorage.getItem('keytempo.range');
  if (saved) {
    const [min, max] = JSON.parse(saved) as [number, number];
    ($('range-min') as HTMLInputElement).value = String(min);
    ($('range-max') as HTMLInputElement).value = String(max);
  }
} catch {
  /* 保存できない環境 */
}
['range-min', 'range-max'].forEach((id) =>
  $(id).addEventListener('change', () => {
    try {
      localStorage.setItem('keytempo.range', JSON.stringify([Number(($('range-min') as HTMLInputElement).value), Number(($('range-max') as HTMLInputElement).value)]));
    } catch {
      /* 保存できない環境 */
    }
  }),
);
syncPro();
