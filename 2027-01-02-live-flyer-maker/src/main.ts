import './style.css';
import { emptyEvent, sampleEvent, sanitize, type LiveEvent } from './core/event';
import { activate, isPro } from './core/license';
import {
  ACCENTS,
  DEFAULT_DESIGN,
  FREE_TEMPLATES,
  SIZES,
  fileName,
  load,
  loadImage,
  save,
  saveImage,
  type Design,
  type SizeId,
  type TemplateId,
} from './core/store';
import { buildPost, xWeight, X_LIMIT, type PostKind } from './core/text';
import { parseTour, tourEvents } from './core/tour';
import { makeZip } from './core/zip';
import { render, renderTour, type Img, type RenderOpts } from './render';

const $ = <T extends HTMLElement = HTMLElement>(id: string) => document.getElementById(id) as T;
const track = (n: string) => (window as unknown as { svc?: (n: string) => void }).svc?.(n);

const FIELDS: [keyof LiveEvent, string][] = [
  ['title', 'f-title'],
  ['date', 'f-date'],
  ['area', 'f-area'],
  ['venue', 'f-venue'],
  ['open', 'f-open'],
  ['start', 'f-start'],
  ['adv', 'f-adv'],
  ['door', 'f-door'],
  ['drink', 'f-drink'],
  ['acts', 'f-acts'],
  ['me', 'f-me'],
  ['ticketUrl', 'f-url'],
  ['ticketNote', 'f-tnote'],
  ['note', 'f-note'],
];

const saved = load();
let ev: LiveEvent = saved ? saved.event : sampleEvent();
let design: Design = saved ? saved.design : { ...DEFAULT_DESIGN };
let postKind: PostKind = 'x';
let photo: Img | null = null;
let logo: Img | null = null;
let credit = true;
let postEdited = false;

// ---------- フォーム ----------
function fillForm() {
  for (const [k, id] of FIELDS) {
    const v = ev[k];
    ($(id) as HTMLInputElement).value = v === null ? '' : String(v);
  }
  ($('f-tour') as HTMLTextAreaElement).value = saved?.tour ?? '';
}

function readForm(): LiveEvent {
  const o: Record<string, unknown> = {};
  for (const [k, id] of FIELDS) o[k] = ($(id) as HTMLInputElement).value;
  return sanitize(o);
}

// ---------- 描画 ----------
const canvas = $<HTMLCanvasElement>('preview');
function opts(size: SizeId = design.size): RenderOpts {
  return { size, template: design.template, accent: design.accent, photo, photoDim: design.photoDim, logo: isPro() ? logo : null, credit: !isPro() || credit };
}

let raf = 0;
function schedule() {
  cancelAnimationFrame(raf);
  raf = requestAnimationFrame(draw);
}

function draw() {
  render(canvas, ev, opts());
  const { w, h } = SIZES[design.size];
  $('canvas-wrap').style.aspectRatio = `${w} / ${h}`;
  $('size-hint').textContent = `${w}×${h} ・ ${SIZES[design.size].hint}`;
  for (const b of document.querySelectorAll<HTMLButtonElement>('#sizes button')) b.setAttribute('aria-selected', String(b.dataset.size === design.size));
  for (const b of document.querySelectorAll<HTMLButtonElement>('#templates button')) {
    b.classList.toggle('on', b.dataset.tpl === design.template);
    b.classList.toggle('locked', !isPro() && !FREE_TEMPLATES.includes(b.dataset.tpl as TemplateId));
  }
  for (const b of document.querySelectorAll<HTMLButtonElement>('#accents button')) b.classList.toggle('on', b.dataset.accent === design.accent);
  const locked = !isPro() && !FREE_TEMPLATES.includes(design.template);
  $('save-note').textContent = locked ? 'このテンプレートは Pro 用です。お試しで見られますが、保存には Pro が必要です。' : '';
  $('dim-row').hidden = !photo;
  $('b-photo-clear').hidden = !photo;
  $('b-logo-clear').hidden = !logo;
  $('credit-row').hidden = !isPro();
  $('pro-btn').textContent = isPro() ? 'Pro ✓' : 'Pro';
  updatePost();
  updateTour();
}

function persist() {
  save({ event: ev, design, tour: ($('f-tour') as HTMLTextAreaElement).value });
}

// ---------- 告知文 ----------
function updatePost(force = false) {
  const ta = $<HTMLTextAreaElement>('post');
  if (force || !postEdited) {
    ta.value = buildPost(ev, postKind);
    postEdited = false;
  }
  countPost();
  for (const b of document.querySelectorAll<HTMLButtonElement>('#posts button')) b.setAttribute('aria-selected', String(b.dataset.post === postKind));
}

function countPost() {
  const v = $<HTMLTextAreaElement>('post').value;
  const c = $('post-count');
  if (postKind === 'x') {
    const w = xWeight(v);
    c.textContent = `X の文字数 ${Math.ceil(w / 2)}/140(全角換算)`;
    c.classList.toggle('over', w > X_LIMIT);
    if (w > X_LIMIT) c.textContent += ' ・ 長すぎます(出演者やひとことを短く)';
  } else {
    c.textContent = `${[...v].length} 文字`;
    c.classList.remove('over');
  }
}

// ---------- ツアー ----------
function tourRows() {
  return parseTour(($('f-tour') as HTMLTextAreaElement).value);
}

function updateTour() {
  const { rows, errors } = tourRows();
  const s = $('tour-status');
  if (!rows.length && !errors.length) s.textContent = '例: 「2/7 名古屋 CLUB QUATTRO 17:30/18:00」のように1行に1公演。';
  else s.textContent = `${rows.length} 公演を読み取りました` + (errors.length ? ` ・ 読めなかった行: ${errors.map((e) => `${e.line}行目(${e.text})`).join('、')}` : '');
  s.classList.toggle('warn', errors.length > 0);
}

// ---------- 保存 ----------
function toBlob(c: HTMLCanvasElement): Promise<Blob> {
  return new Promise((res, rej) => c.toBlob((b) => (b ? res(b) : rej(new Error('画像を作れませんでした'))), 'image/png'));
}

function download(blob: Blob, name: string) {
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = name;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(a.href), 10_000);
}

function toast(msg: string) {
  const t = $('toast');
  t.textContent = msg;
  t.classList.add('show');
  clearTimeout((toast as unknown as { h?: number }).h);
  (toast as unknown as { h?: number }).h = window.setTimeout(() => t.classList.remove('show'), 2600);
}

function needPro(reason: string): boolean {
  if (isPro()) return false;
  openPro(reason);
  return true;
}

function templateOk(): boolean {
  if (FREE_TEMPLATES.includes(design.template)) return true;
  return !needPro('ネオン・ポップ・チケットのテンプレートで保存するには Pro が必要です。');
}

async function savePng() {
  if (!templateOk()) return;
  render(canvas, ev, opts());
  download(await toBlob(canvas), fileName(ev.date, design.size));
  track('image_export');
  toast('画像を保存しました');
}

async function sizesZip(events: LiveEvent[], sizes: SizeId[]): Promise<Blob> {
  const c = document.createElement('canvas');
  const files = [];
  for (const e of events) {
    for (const s of sizes) {
      render(c, e, opts(s));
      files.push({ name: fileName(e.date, s, events.length > 1 ? slug(e.venue) : ''), data: new Uint8Array(await (await toBlob(c)).arrayBuffer()) });
    }
  }
  return new Blob([makeZip(files) as BlobPart], { type: 'application/zip' });
}

const slug = (s: string) => s.normalize('NFKC').replace(/[^A-Za-z0-9]+/g, '').slice(0, 20).toLowerCase();

async function saveZip() {
  if (!templateOk()) return;
  const blob = await sizesZip([ev], Object.keys(SIZES) as SizeId[]);
  download(blob, `kokuchi-${ev.date.replace(/-/g, '') || 'tba'}.zip`);
  track('image_export');
  toast('4サイズをまとめて保存しました');
}

async function share() {
  if (!templateOk()) return;
  render(canvas, ev, opts());
  const file = new File([await toBlob(canvas)], fileName(ev.date, design.size), { type: 'image/png' });
  try {
    await navigator.share({ files: [file], text: $<HTMLTextAreaElement>('post').value });
    track('image_export');
  } catch {
    /* キャンセル */
  }
}

async function tourZip() {
  if (needPro('ツアー一括作成は Pro の機能です。')) return;
  if (!templateOk()) return;
  const { rows } = tourRows();
  if (!rows.length) return toast('日程を1行以上入れてください');
  const blob = await sizesZip(tourEvents(ev, rows), [design.size]);
  download(blob, `kokuchi-tour-${design.size}.zip`);
  track('tour_export');
  toast(`${rows.length} 公演ぶんを保存しました`);
}

async function tourPng() {
  if (needPro('ツアー一括作成は Pro の機能です。')) return;
  if (!templateOk()) return;
  const { rows } = tourRows();
  if (!rows.length) return toast('日程を1行以上入れてください');
  const c = document.createElement('canvas');
  renderTour(c, ev, rows, opts());
  download(await toBlob(c), fileName(rows[0].date, design.size, 'schedule'));
  track('tour_export');
  toast('日程まとめ画像を保存しました');
}

// ---------- 画像の読み込み ----------
function loadImg(src: string): Promise<HTMLImageElement> {
  return new Promise((res, rej) => {
    const i = new Image();
    i.onload = () => res(i);
    i.onerror = () => rej(new Error('画像を読み込めませんでした'));
    i.src = src;
  });
}

/** 大きすぎる画像は縮めて data URL に(保存容量を抑える) */
async function shrink(file: File, max: number, type: 'image/jpeg' | 'image/png'): Promise<string> {
  const url = URL.createObjectURL(file);
  try {
    const img = await loadImg(url);
    const k = Math.min(1, max / Math.max(img.width, img.height));
    const c = document.createElement('canvas');
    c.width = Math.round(img.width * k);
    c.height = Math.round(img.height * k);
    c.getContext('2d')!.drawImage(img, 0, 0, c.width, c.height);
    return c.toDataURL(type, 0.85);
  } finally {
    URL.revokeObjectURL(url);
  }
}

async function onImage(kind: 'photo' | 'logo', input: HTMLInputElement) {
  const f = input.files?.[0];
  input.value = '';
  if (!f) return;
  try {
    const data = await shrink(f, kind === 'photo' ? 1600 : 600, kind === 'photo' ? 'image/jpeg' : 'image/png');
    const img = await loadImg(data);
    if (kind === 'photo') photo = img;
    else logo = img;
    if (!saveImage(kind, data)) toast('画像が大きいので、この端末には保存されません(このページを開いている間は使えます)');
    schedule();
  } catch (e) {
    toast(String((e as Error).message));
  }
}

// ---------- Pro ----------
const dlg = $<HTMLDialogElement>('pro-dlg');
function openPro(reason = '') {
  $('pro-reason').textContent = reason;
  $('pro-msg').textContent = isPro() ? 'この端末では Pro が有効です。' : '';
  if (typeof dlg.showModal === 'function') dlg.showModal();
  else dlg.setAttribute('open', '');
}

// ---------- イベント ----------
function wire() {
  const accents = $('accents');
  for (const a of ACCENTS) {
    const b = document.createElement('button');
    b.type = 'button';
    b.dataset.accent = a;
    b.style.background = a;
    b.title = a;
    b.setAttribute('aria-label', `アクセントカラー ${a}`);
    accents.insertBefore(b, accents.lastElementChild);
  }
  accents.addEventListener('click', (e) => {
    const b = (e.target as HTMLElement).closest<HTMLButtonElement>('button[data-accent]');
    if (!b) return;
    design.accent = b.dataset.accent!;
    ($('f-accent') as HTMLInputElement).value = design.accent;
    persist();
    schedule();
  });
  $('f-accent').addEventListener('input', (e) => {
    design.accent = (e.target as HTMLInputElement).value.toLowerCase();
    persist();
    schedule();
  });
  $('sizes').addEventListener('click', (e) => {
    const b = (e.target as HTMLElement).closest<HTMLButtonElement>('button[data-size]');
    if (!b) return;
    design.size = b.dataset.size as SizeId;
    persist();
    schedule();
  });
  $('templates').addEventListener('click', (e) => {
    const b = (e.target as HTMLElement).closest<HTMLButtonElement>('button[data-tpl]');
    if (!b) return;
    design.template = b.dataset.tpl as TemplateId;
    persist();
    schedule();
  });
  $('posts').addEventListener('click', (e) => {
    const b = (e.target as HTMLElement).closest<HTMLButtonElement>('button[data-post]');
    if (!b) return;
    postKind = b.dataset.post as PostKind;
    updatePost(true);
  });
  $('form').addEventListener('input', () => {
    ev = readForm();
    postEdited = false;
    persist();
    schedule();
  });
  $('post').addEventListener('input', () => {
    postEdited = true;
    countPost();
  });
  $('f-tour').addEventListener('input', () => {
    persist();
    updateTour();
  });
  $('f-dim').addEventListener('input', (e) => {
    design.photoDim = Number((e.target as HTMLInputElement).value);
    persist();
    schedule();
  });
  $('f-photo').addEventListener('change', (e) => onImage('photo', e.target as HTMLInputElement));
  $('f-logo').addEventListener('click', (e) => {
    if (needPro('ロゴを入れるのは Pro の機能です。')) e.preventDefault();
  });
  $('f-logo').addEventListener('change', (e) => onImage('logo', e.target as HTMLInputElement));
  $('b-photo-clear').addEventListener('click', () => {
    photo = null;
    saveImage('photo', null);
    schedule();
  });
  $('b-logo-clear').addEventListener('click', () => {
    logo = null;
    saveImage('logo', null);
    schedule();
  });
  $('f-credit').addEventListener('change', (e) => {
    credit = (e.target as HTMLInputElement).checked;
    schedule();
  });
  $('b-sample').addEventListener('click', () => {
    ev = sampleEvent();
    fillForm();
    persist();
    schedule();
  });
  $('b-clear').addEventListener('click', () => {
    ev = emptyEvent();
    fillForm();
    persist();
    schedule();
  });
  const guard = (f: () => Promise<void>) => () => f().catch((e) => toast(String((e as Error).message)));
  $('b-png').addEventListener('click', guard(savePng));
  $('b-png2').addEventListener('click', guard(savePng));
  $('b-zip').addEventListener('click', guard(saveZip));
  $('b-share').addEventListener('click', guard(share));
  $('b-tour-zip').addEventListener('click', guard(tourZip));
  $('b-tour-png').addEventListener('click', guard(tourPng));
  $('b-top').addEventListener('click', () => $('canvas-wrap').scrollIntoView({ behavior: 'smooth', block: 'center' }));
  $('b-copy').addEventListener('click', async () => {
    const v = $<HTMLTextAreaElement>('post').value;
    try {
      await navigator.clipboard.writeText(v);
    } catch {
      const ta = $<HTMLTextAreaElement>('post');
      ta.select();
      document.execCommand('copy');
    }
    track('text_copy');
    toast('告知文をコピーしました');
  });
  $('pro-btn').addEventListener('click', () => openPro());
  $('pro-close').addEventListener('click', () => dlg.close());
  $('pro-activate').addEventListener('click', () => {
    const ok = activate(($('pro-key') as HTMLInputElement).value);
    $('pro-msg').textContent = ok ? 'Pro を有効にしました。ありがとうございます!' : 'キーの形式が正しくありません(KK-XXXX-XXXX-XXXX)。';
    if (ok) {
      credit = false;
      ($('f-credit') as HTMLInputElement).checked = false;
      schedule();
    }
  });

  // 写真アプリに直接保存できる端末(主にスマホ)だけ共有ボタンを出す
  try {
    const probe = new File([new Uint8Array(1)], 'a.png', { type: 'image/png' });
    $('b-share').hidden = !(navigator.canShare && navigator.canShare({ files: [probe] }));
  } catch {
    /* 非対応 */
  }
}

async function init() {
  fillForm();
  ($('f-accent') as HTMLInputElement).value = design.accent;
  ($('f-dim') as HTMLInputElement).value = String(design.photoDim);
  credit = !isPro();
  ($('f-credit') as HTMLInputElement).checked = credit;
  wire();
  const p = loadImage('photo');
  const l = loadImage('logo');
  try {
    if (p) photo = await loadImg(p);
    if (l) logo = await loadImg(l);
  } catch {
    /* 壊れた保存画像は無視 */
  }
  try {
    await document.fonts?.ready;
  } catch {
    /* 何もしない */
  }
  draw();
}

init();
