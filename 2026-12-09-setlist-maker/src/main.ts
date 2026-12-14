import './style.css';
import { THEMES, drawSetlist } from './image';
import { listSaved, loadDraft, removeSaved, repertoire, saveDraft, saveSetlist } from './library';
import { FREE_SAVE_LIMIT, activate, isPro } from './pro';
import { buildPrintSheet } from './print';
import {
  type Item,
  type Kind,
  type Setlist,
  KIND_LABEL,
  checkWarnings,
  computeTimeline,
  emptySetlist,
  formatDuration,
  makeItem,
  newId,
  parseDuration,
  sampleSetlist,
  toChapters,
  toText,
} from './setlist';
import { decodeSetlist, encodeSetlist } from './state';

// 利用イベントを service-metrics に送る(計測スクリプトが無い環境では何もしない)
function track(name: string) {
  try {
    (window as unknown as { svc?: (n: string) => void }).svc?.(name);
  } catch {
    /* 計測の失敗はアプリに影響させない */
  }
}

const SITE = 'https://setori.pages.dev';
const $ = <T extends HTMLElement = HTMLElement>(id: string) => document.getElementById(id) as T;
const esc = (s: string) => s.replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]!);

let sl: Setlist;
let docId: string;
let themeId = 'night';
let tab = 'image';

// ---- 初期化: URL 共有 > 下書き > サンプル ----
{
  const shared = decodeSetlist(location.hash);
  const draft = loadDraft();
  if (shared) {
    sl = shared;
    docId = newId();
    history.replaceState(null, '', location.pathname);
  } else if (draft) {
    sl = draft.data;
    docId = draft.id;
  } else {
    sl = sampleSetlist();
    docId = newId();
  }
}

// ---- トースト ----
let toastTimer = 0;
function toast(msg: string) {
  const t = $('toast');
  t.textContent = msg;
  t.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = window.setTimeout(() => t.classList.remove('show'), 2200);
}

async function copy(text: string, done: string) {
  try {
    await navigator.clipboard.writeText(text);
  } catch {
    const ta = document.createElement('textarea');
    ta.value = text;
    document.body.append(ta);
    ta.select();
    document.execCommand('copy');
    ta.remove();
  }
  toast(done);
}

// ---- ライブ情報 ----
const metaFields: [string, keyof Setlist][] = [
  ['f-title', 'title'],
  ['f-artist', 'artist'],
  ['f-venue', 'venue'],
  ['f-date', 'date'],
  ['f-start', 'start'],
  ['f-target', 'target'],
];

function fillMeta() {
  for (const [id, key] of metaFields) {
    const v = sl[key];
    $<HTMLInputElement>(id).value = key === 'target' ? (v ? String(v) : '') : String(v);
  }
}

for (const [id, key] of metaFields) {
  $<HTMLInputElement>(id).addEventListener('input', (e) => {
    const v = (e.target as HTMLInputElement).value;
    if (key === 'target') sl.target = Math.min(600, Math.max(0, Math.round(Number(v) || 0)));
    else (sl as unknown as Record<string, string>)[key] = v;
    changed();
  });
}

// ---- 曲順リスト ----
const list = $<HTMLOListElement>('items');

function rowHtml(it: Item): string {
  const ops = `<div class="ops">
    <button type="button" data-op="up" aria-label="上へ">↑</button>
    <button type="button" data-op="down" aria-label="下へ">↓</button>
    ${it.kind === 'encore' ? '' : '<button type="button" data-op="dup" aria-label="複製">⧉</button>'}
    <button type="button" data-op="del" aria-label="削除">✕</button></div>`;
  if (it.kind === 'encore') {
    return `<span class="handle" aria-hidden="true">⠿</span><span class="encore-line">— アンコール —</span>${ops}`;
  }
  const ph = it.kind === 'song' ? '曲名' : it.kind === 'mc' ? '内容(任意)' : 'メモ(任意)';
  return `<span class="handle" aria-hidden="true">⠿</span>
    <span class="no"></span>
    <span class="kind kind-${it.kind}">${KIND_LABEL[it.kind]}</span>
    <input class="t" value="${esc(it.title)}" placeholder="${ph}" maxlength="120" ${it.kind === 'song' ? 'list="repertoire"' : ''} aria-label="${ph}" />
    <input class="d" value="${it.sec ? formatDuration(it.sec) : ''}" placeholder="${it.kind === 'song' ? '4:00' : '1:00'}" inputmode="decimal" aria-label="長さ" />
    <input class="m" value="${esc(it.memo)}" placeholder="キー・カポ・BPMなど" maxlength="200" aria-label="メモ" />
    <span class="clock"></span>${ops}`;
}

function renderItems() {
  list.innerHTML = '';
  for (const it of sl.items) {
    const li = document.createElement('li');
    li.dataset.id = it.id;
    li.className = `item item-${it.kind}`;
    li.innerHTML = rowHtml(it);
    list.append(li);
  }
  if (sl.items.length === 0) list.innerHTML = '<li class="empty">下のボタンから曲を追加してください</li>';
  refreshDerived();
}

const find = (id: string | undefined) => sl.items.findIndex((i) => i.id === id);

list.addEventListener('input', (e) => {
  const el = e.target as HTMLInputElement;
  const li = el.closest<HTMLLIElement>('li.item');
  const it = sl.items[find(li?.dataset.id)];
  if (!it || !li) return;
  if (el.classList.contains('t')) {
    it.title = el.value;
    // 持ち曲リストにある曲なら、長さとメモを自動で入れる
    const known = it.kind === 'song' && !it.sec ? repertoire().find((s) => s.title === el.value.trim()) : undefined;
    if (known) {
      it.sec = known.sec;
      it.memo = it.memo || known.memo;
      li.querySelector<HTMLInputElement>('.d')!.value = known.sec ? formatDuration(known.sec) : '';
      li.querySelector<HTMLInputElement>('.m')!.value = it.memo;
    }
  } else if (el.classList.contains('m')) {
    it.memo = el.value;
  } else if (el.classList.contains('d')) {
    const sec = parseDuration(el.value);
    el.classList.toggle('bad', sec === null);
    if (sec !== null) it.sec = Math.min(sec, 4 * 3600);
  }
  changed();
});

list.addEventListener('change', (e) => {
  const el = e.target as HTMLInputElement;
  if (!el.classList.contains('d')) return;
  const it = sl.items[find(el.closest<HTMLLIElement>('li.item')?.dataset.id)];
  if (it && !el.classList.contains('bad')) el.value = it.sec ? formatDuration(it.sec) : '';
});

list.addEventListener('click', (e) => {
  const btn = (e.target as HTMLElement).closest<HTMLButtonElement>('button[data-op]');
  if (!btn) return;
  const i = find(btn.closest<HTMLLIElement>('li.item')?.dataset.id);
  if (i < 0) return;
  const op = btn.dataset.op;
  if (op === 'up' && i > 0) [sl.items[i - 1], sl.items[i]] = [sl.items[i], sl.items[i - 1]];
  else if (op === 'down' && i < sl.items.length - 1) [sl.items[i + 1], sl.items[i]] = [sl.items[i], sl.items[i + 1]];
  else if (op === 'dup') sl.items.splice(i + 1, 0, { ...sl.items[i], id: newId() });
  else if (op === 'del') sl.items.splice(i, 1);
  else return;
  renderItems();
  changed();
});

// ドラッグで並べ替え(つまみ部分を持ったときだけ)
let dragId: string | null = null;
list.addEventListener('pointerdown', (e) => {
  const h = (e.target as HTMLElement).closest('.handle');
  const li = h?.closest<HTMLLIElement>('li.item');
  if (li) li.draggable = true;
});
list.addEventListener('dragstart', (e) => {
  const li = (e.target as HTMLElement).closest<HTMLLIElement>('li.item');
  if (!li) return;
  dragId = li.dataset.id ?? null;
  li.classList.add('dragging');
  e.dataTransfer?.setData('text/plain', dragId ?? '');
});
list.addEventListener('dragover', (e) => {
  if (!dragId) return;
  e.preventDefault();
  const over = (e.target as HTMLElement).closest<HTMLLIElement>('li.item');
  if (!over || over.dataset.id === dragId) return;
  const from = find(dragId);
  const to = find(over.dataset.id);
  const [moved] = sl.items.splice(from, 1);
  sl.items.splice(to, 0, moved);
  const dragging = list.querySelector(`li[data-id="${dragId}"]`)!;
  if (from < to) over.after(dragging);
  else over.before(dragging);
  refreshDerived();
});
list.addEventListener('dragend', () => {
  list.querySelectorAll<HTMLLIElement>('li.item').forEach((li) => {
    li.draggable = false;
    li.classList.remove('dragging');
  });
  if (dragId) changed();
  dragId = null;
});

document.querySelectorAll<HTMLButtonElement>('[data-add]').forEach((b) =>
  b.addEventListener('click', () => {
    const kind = b.dataset.add as Kind;
    const sec = kind === 'song' ? 0 : kind === 'mc' ? 60 : kind === 'change' ? 120 : 0;
    sl.items.push(makeItem(kind, '', sec));
    renderItems();
    changed();
    const last = list.lastElementChild?.querySelector<HTMLInputElement>('input.t');
    last?.focus();
  }),
);

// ---- 集計表示 ----
function refreshDerived() {
  const tl = computeTimeline(sl);
  const byId = new Map(tl.rows.map((r) => [r.item.id, r]));
  list.querySelectorAll<HTMLLIElement>('li.item').forEach((li) => {
    const r = byId.get(li.dataset.id!);
    if (!r) return;
    const no = li.querySelector('.no');
    if (no) no.textContent = r.no;
    const c = li.querySelector('.clock');
    if (c) c.textContent = r.clock || formatDuration(r.at);
  });
  const diff =
    tl.diffSec === null
      ? ''
      : tl.diffSec > 0
        ? `<b class="over">${formatDuration(tl.diffSec)} オーバー</b>`
        : `<b class="ok">残り ${formatDuration(-tl.diffSec)}</b>`;
  $('summary').innerHTML = `<span>${tl.songCount} 曲</span><span>合計 <b>${formatDuration(tl.totalSec)}</b></span>
    <span>曲 ${formatDuration(tl.songSec)} / MC・転換 ${formatDuration(tl.talkSec)}</span>${diff ? `<span>${diff}</span>` : ''}
    ${tl.endClock ? `<span>終演 ${tl.endClock}</span>` : ''}`;
  $('warnings').innerHTML = checkWarnings(sl)
    .map((w) => `<li>${esc(w)}</li>`)
    .join('');
  renderOutput();
}

// ---- 書き出し ----
const canvas = $<HTMLCanvasElement>('canvas');

function renderThemes() {
  const pro = isPro();
  $('themes').innerHTML = THEMES.map(
    (t) =>
      `<button type="button" class="chip${t.id === themeId ? ' on' : ''}" data-theme="${t.id}" style="--sw:${t.bg[1]};--ac:${t.accent}">
        <i></i>${t.name}${t.pro && !pro ? ' <small>Pro</small>' : ''}</button>`,
  ).join('');
}

$('themes').addEventListener('click', (e) => {
  const b = (e.target as HTMLElement).closest<HTMLButtonElement>('[data-theme]');
  if (!b) return;
  const t = THEMES.find((x) => x.id === b.dataset.theme)!;
  if (t.pro && !isPro()) {
    openPro();
    return;
  }
  themeId = t.id;
  renderThemes();
  renderOutput();
});

function renderOutput() {
  if (tab === 'image') {
    const theme = THEMES.find((t) => t.id === themeId) ?? THEMES[0];
    drawSetlist(canvas, sl, theme, { watermark: !isPro(), mc: $<HTMLInputElement>('img-mc').checked });
  } else if (tab === 'print') {
    $('print-preview').innerHTML = buildPrintSheet(sl, printOpts(), 'preview');
  } else if (tab === 'text') {
    $<HTMLTextAreaElement>('text-out').value = toText(sl, {
      mc: $<HTMLInputElement>('tx-mc').checked,
      memo: $<HTMLInputElement>('tx-memo').checked,
    });
  } else if (tab === 'chapters') {
    const off = parseDuration($<HTMLInputElement>('ch-offset').value) ?? 0;
    $<HTMLTextAreaElement>('chapters-out').value = toChapters(sl, { offsetSec: off, mc: $<HTMLInputElement>('ch-mc').checked });
  }
}

const printOpts = () => ({
  memo: $<HTMLInputElement>('pr-memo').checked,
  mc: $<HTMLInputElement>('pr-mc').checked,
  time: $<HTMLInputElement>('pr-time').checked,
});

document.querySelectorAll<HTMLButtonElement>('[data-tab]').forEach((b) =>
  b.addEventListener('click', () => {
    tab = b.dataset.tab!;
    document.querySelectorAll<HTMLButtonElement>('[data-tab]').forEach((x) => x.setAttribute('aria-selected', String(x === b)));
    document.querySelectorAll<HTMLElement>('[data-panel]').forEach((p) => (p.hidden = p.dataset.panel !== tab));
    renderOutput();
  }),
);
['img-mc', 'pr-memo', 'pr-mc', 'pr-time', 'tx-mc', 'tx-memo', 'ch-mc', 'ch-offset'].forEach((id) =>
  $(id).addEventListener('input', renderOutput),
);

function fileName(ext: string) {
  const base = (sl.title || 'setlist').replace(/[\\/:*?"<>|\s]+/g, '_').slice(0, 40);
  return `${base}.${ext}`;
}

$('btn-png').addEventListener('click', () => {
  const a = document.createElement('a');
  a.download = fileName('png');
  a.href = canvas.toDataURL('image/png');
  a.click();
  track('image_export');
  toast('画像を保存しました');
});

$('btn-x').addEventListener('click', async () => {
  const text = `${sl.title ? `「${sl.title}」` : ''}本日のセトリ\n#セトリ`;
  const blob = await new Promise<Blob | null>((r) => canvas.toBlob(r, 'image/png'));
  const file = blob ? new File([blob], fileName('png'), { type: 'image/png' }) : null;
  if (file && navigator.canShare?.({ files: [file] })) {
    try {
      await navigator.share({ files: [file], text });
      return;
    } catch {
      /* キャンセル時は何もしない */
      return;
    }
  }
  const url = `https://x.com/intent/post?text=${encodeURIComponent(text)}&url=${encodeURIComponent(SITE + '/')}`;
  window.open(url, '_blank', 'noopener');
  toast('画像は「画像を保存」してから添付してください');
});

$('btn-print').addEventListener('click', () => {
  $('print-sheet').innerHTML = buildPrintSheet(sl, printOpts(), 'print');
  track('print');
  window.print();
});

$('btn-copy-text').addEventListener('click', () => copy($<HTMLTextAreaElement>('text-out').value, 'テキストをコピーしました'));
$('btn-copy-ch').addEventListener('click', () => {
  track('chapters_copy');
  copy($<HTMLTextAreaElement>('chapters-out').value, 'チャプターをコピーしました');
});

// ---- ツールバー ----
function load(next: Setlist, id: string) {
  sl = next;
  docId = id;
  fillMeta();
  renderItems();
  changed();
}

$('btn-new').addEventListener('click', () => {
  if (sl.items.length && !confirm('いまのセトリを閉じて新しく作りますか?(保存していない変更は消えます)')) return;
  load(emptySetlist(), newId());
});
$('btn-sample').addEventListener('click', () => {
  if (sl.items.length && !confirm('サンプルを読み込みますか?(保存していない変更は消えます)')) return;
  load(sampleSetlist(), newId());
});
$('btn-share').addEventListener('click', () => copy(`${SITE}/#${encodeSetlist(sl)}`, '共有URLをコピーしました。メンバーに送ると同じセトリが開きます'));

$('btn-save').addEventListener('click', () => {
  const res = saveSetlist(docId, structuredClone(sl), isPro() ? Infinity : FREE_SAVE_LIMIT);
  if (res === 'ok') {
    toast('保存しました');
    fillRepertoire();
  } else if (res === 'limit') {
    toast(`無料版の保存は${FREE_SAVE_LIMIT}件までです`);
    openPro();
  } else toast('このブラウザでは保存できませんでした');
});

const dlgOpen = $<HTMLDialogElement>('dlg-open');
function renderSaved() {
  const all = listSaved();
  $('saved-list').innerHTML = all.length
    ? all
        .map((s) => {
          const tl = computeTimeline(s.data);
          return `<li><button type="button" data-open="${esc(s.id)}"><b>${esc(s.data.title || '(無題のセトリ)')}</b>
            <small>${esc(s.data.date || new Date(s.savedAt).toLocaleDateString('ja-JP'))} · ${tl.songCount}曲 · ${formatDuration(tl.totalSec)}</small></button>
            <button type="button" class="del" data-remove="${esc(s.id)}" aria-label="削除">✕</button></li>`;
        })
        .join('')
    : '<li class="empty">まだ保存したセトリはありません</li>';
}
$('btn-open').addEventListener('click', () => {
  renderSaved();
  dlgOpen.showModal();
});
$('saved-list').addEventListener('click', (e) => {
  const el = e.target as HTMLElement;
  const open = el.closest<HTMLElement>('[data-open]')?.dataset.open;
  const rm = el.closest<HTMLElement>('[data-remove]')?.dataset.remove;
  if (open) {
    const s = listSaved().find((x) => x.id === open);
    if (s) load(structuredClone(s.data), s.id);
    dlgOpen.close();
  } else if (rm && confirm('このセトリを削除しますか?')) {
    removeSaved(rm);
    renderSaved();
  }
});

// ---- Pro ----
const dlgPro = $<HTMLDialogElement>('dlg-pro');
function openPro() {
  $('pro-status').textContent = isPro() ? '✓ Pro が有効です' : '';
  dlgPro.showModal();
}
function refreshPro() {
  $('pro-btn').classList.toggle('on', isPro());
  $('pro-btn').textContent = isPro() ? 'Pro ✓' : 'Pro';
  renderThemes();
}
$('pro-btn').addEventListener('click', openPro);
$('pro-form').addEventListener('submit', (e) => {
  e.preventDefault();
  if (activate($<HTMLInputElement>('pro-key').value)) {
    $('pro-status').textContent = '✓ Pro が有効になりました';
    refreshPro();
    renderOutput();
  } else $('pro-status').textContent = 'キーの形式が正しくありません';
});

// ---- 入力補完・自動保存 ----
function fillRepertoire() {
  $('repertoire').innerHTML = repertoire()
    .map((s) => `<option value="${esc(s.title)}">${s.sec ? formatDuration(s.sec) : ''}</option>`)
    .join('');
}

let draftTimer = 0;
function changed() {
  refreshDerived();
  clearTimeout(draftTimer);
  draftTimer = window.setTimeout(() => saveDraft(docId, sl), 400);
}

fillMeta();
fillRepertoire();
refreshPro();
renderItems();
