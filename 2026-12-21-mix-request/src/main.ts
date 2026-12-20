import { estimate, formatDuration, MARKET, marketRange, parseDuration, TIER_LABELS, yen, type Estimate, type PriceTable } from './core/estimate';
import { buildRequestText, defaultForm, MATERIALS, type Mixer, type RequestForm } from './core/request';
import { buildHash, parseHash } from './core/share';
import { activate, isPro } from './pro';

const $ = <T extends HTMLElement = HTMLElement>(id: string) => document.getElementById(id) as T;
const track = (n: string) => (window as unknown as { svc?: (n: string) => void }).svc?.(n);
const esc = (s: string) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]!);

const DRAFT_KEY = 'mixirai.draft';
const MIXER_KEY = 'mixirai.mixer';

const form = $<HTMLFormElement>('form');
const mixerForm = $<HTMLFormElement>('mixer-form');

// URL で届いた MIX 師のフォーム設定(あればその人あての依頼書になる)
const fromHash = parseHash(location.hash);
const targetMixer: Mixer | null = fromHash.mixer;

// ---------- 素材チェック ----------
$('materials').innerHTML = MATERIALS.map((m) => `<label><input type="checkbox" name="mat" value="${m.id}" />${esc(m.label)}</label>`).join('');

// ---------- フォーム ⇄ 状態 ----------
const field = (name: string) => form.elements.namedItem(name) as HTMLInputElement | null;

function readForm(): RequestForm {
  const d = defaultForm();
  const fd = new FormData(form);
  const s = (k: string) => String(fd.get(k) ?? '').trim();
  const len = parseDuration(s('length'));
  return {
    ...d,
    title: s('title'),
    original: s('original'),
    originalUrl: s('originalUrl'),
    refUrl: s('refUrl'),
    bpm: s('bpm'),
    key: s('key'),
    lengthSec: Number.isFinite(len) ? len : d.lengthSec,
    mainTracks: Number(s('mainTracks')) || 1,
    harmonyTracks: Math.max(0, Math.min(40, Math.round(Number(s('harmonyTracks')) || 0))),
    pitch: (s('pitch') || 'light') as RequestForm['pitch'],
    timing: fd.get('timing') !== null,
    inst: (s('inst') || '2mix') as RequestForm['inst'],
    short: fd.get('short') !== null,
    deadline: (s('deadline') || 'normal') as RequestForm['deadline'],
    dueDate: s('dueDate'),
    format: (s('format') || 'wav48') as RequestForm['format'],
    notes: String(fd.get('notes') ?? ''),
    singer: s('singer'),
    contact: s('contact'),
    materials: fd.getAll('mat').map(String),
  };
}

function writeForm(f: RequestForm): void {
  const set = (k: string, v: string) => {
    const el = field(k);
    if (el) el.value = v;
  };
  set('title', f.title);
  set('original', f.original);
  set('originalUrl', f.originalUrl);
  set('refUrl', f.refUrl);
  set('bpm', f.bpm);
  set('key', f.key);
  set('length', formatDuration(f.lengthSec));
  set('mainTracks', String(f.mainTracks));
  set('harmonyTracks', String(f.harmonyTracks));
  set('dueDate', f.dueDate);
  set('format', f.format);
  set('notes', f.notes);
  set('singer', f.singer);
  set('contact', f.contact);
  for (const name of ['pitch', 'inst', 'deadline'] as const) {
    form.querySelectorAll<HTMLInputElement>(`input[name="${name}"]`).forEach((r) => (r.checked = r.value === f[name]));
  }
  (field('timing') as HTMLInputElement).checked = f.timing;
  (field('short') as HTMLInputElement).checked = f.short;
  form.querySelectorAll<HTMLInputElement>('input[name="mat"]').forEach((c) => (c.checked = f.materials.includes(c.value)));
}

// ---------- 見積もり表 ----------
function rangeTable(list: Estimate[]): string {
  const labels = list[0].lines.map((l) => l.label);
  const head = `<tr><th></th>${TIER_LABELS.map((t) => `<th>${t}</th>`).join('')}</tr>`;
  const body = labels
    .map((lb, i) => `<tr><td>${esc(lb)}</td>${list.map((e) => `<td>${yen(e.lines[i].amount)}</td>`).join('')}</tr>`)
    .join('');
  const total = `<tr class="total"><td>合計(目安)</td>${list.map((e) => `<td>${yen(e.total)}</td>`).join('')}</tr>`;
  return `<div class="big">${yen(list[0].total)} 〜 ${yen(list[2].total)}</div><table class="est-table">${head}${body}${total}</table>`;
}

function singleTable(e: Estimate): string {
  const body = e.lines.map((l) => `<tr><td>${esc(l.label)}</td><td>${yen(l.amount)}</td></tr>`).join('');
  return `<div class="big">${yen(e.total)}</div><table class="est-table">${body}<tr class="total"><td>合計</td><td>${yen(e.total)}</td></tr></table>`;
}

function render(): void {
  const f = readForm();
  if (targetMixer?.table) {
    $('est-title').textContent = `${targetMixer.name || 'MIX 師'}さんの料金表での見積もり`;
    $('est').innerHTML = singleTable(estimate(f, targetMixer.table));
    $('est-note').textContent = '※フォームに設定された料金表での自動計算です。正式な金額は MIX 師さんからの返信で確定します。';
  } else {
    $('est').innerHTML = rangeTable(marketRange(f));
  }
  $('request-text').textContent = buildRequestText(f, targetMixer);
  const showCredit = !(isPro() || targetMixer?.pro);
  $('credit').hidden = !showCredit;
  try {
    localStorage.setItem(DRAFT_KEY, JSON.stringify(f));
  } catch {
    /* 保存できなくても動く */
  }
}

// ---------- 起動時: URL の依頼書 > 下書き ----------
if (fromHash.form) {
  writeForm(fromHash.form);
} else {
  try {
    const raw = localStorage.getItem(DRAFT_KEY);
    if (raw) writeForm({ ...defaultForm(), ...(JSON.parse(raw) as Partial<RequestForm>) });
  } catch {
    /* 無視 */
  }
}

if (targetMixer) {
  $('mixer-banner').hidden = false;
  $('mixer-name').textContent = targetMixer.name || 'MIX 師';
  $('mixer-msg').textContent = [targetMixer.message, targetMixer.contact && `連絡先: ${targetMixer.contact}`].filter(Boolean).join(' / ');
  if (targetMixer.logo) {
    const img = $<HTMLImageElement>('mixer-logo');
    img.src = targetMixer.logo;
    img.hidden = false;
    img.referrerPolicy = 'no-referrer';
  }
  $('hero').hidden = true;
}

form.addEventListener('input', render);
form.addEventListener('change', render);
render();

// ---------- 書き出し ----------
async function copy(text: string, btn: HTMLElement): Promise<void> {
  const old = btn.textContent;
  try {
    await navigator.clipboard.writeText(text);
    btn.textContent = 'コピーしました';
  } catch {
    window.prompt('コピーしてください', text);
  }
  setTimeout(() => (btn.textContent = old), 1500);
}

const shareUrl = () => `${location.origin}${location.pathname}${buildHash(targetMixer, readForm())}`;

$('copy-text').addEventListener('click', (e) => {
  void copy(buildRequestText(readForm(), targetMixer), e.currentTarget as HTMLElement);
  track('request_export');
});
$('copy-url').addEventListener('click', (e) => {
  void copy(shareUrl(), e.currentTarget as HTMLElement);
  track('share_url');
});
$('print').addEventListener('click', () => {
  track('request_export');
  window.print();
});

// ---------- タブ ----------
function showTab(mixer: boolean): void {
  $('tab-singer').setAttribute('aria-selected', String(!mixer));
  $('tab-mixer').setAttribute('aria-selected', String(mixer));
  $('singer-view').hidden = mixer;
  $('mixer-view').hidden = !mixer;
  if (mixer) renderMixer();
}
$('tab-singer').addEventListener('click', () => showTab(false));
$('tab-mixer').addEventListener('click', () => showTab(true));

// ---------- MIX 師モード ----------
const PRICE_FIELDS: { key: keyof PriceTable; label: string; unit: string }[] = [
  { key: 'base', label: '基本(メイン1本・5分以内)', unit: '円' },
  { key: 'extraMain', label: 'メイン追加 1本', unit: '円' },
  { key: 'harmony', label: 'ハモり・コーラス 1本', unit: '円' },
  { key: 'pitchLight', label: 'ピッチ補正 軽め(メイン1本)', unit: '円' },
  { key: 'pitchFull', label: 'ピッチ補正 しっかり(メイン1本)', unit: '円' },
  { key: 'timing', label: 'タイミング補正(メイン1本)', unit: '円' },
  { key: 'stems', label: 'オケもミックス(パラ)', unit: '円' },
  { key: 'short', label: 'ショート版', unit: '円' },
  { key: 'lengthPct', label: '5分超 1分ごと', unit: '%' },
  { key: 'rushPct', label: '急ぎ(1週間)', unit: '%' },
  { key: 'expressPct', label: '特急(3日)', unit: '%' },
];

$('price-grid').innerHTML = PRICE_FIELDS.map(
  (p) => `<label class="field">${p.label}<span class="num"><input name="p_${p.key}" type="number" min="0" step="${p.unit === '%' ? 5 : 500}" value="${MARKET[1][p.key]}" data-pro /><span>${p.unit}</span></span></label>`,
).join('');

function readMixer(): Mixer {
  const fd = new FormData(mixerForm);
  const s = (k: string) => String(fd.get(k) ?? '').trim();
  const table = {} as PriceTable;
  for (const p of PRICE_FIELDS) table[p.key] = Math.max(0, Number(s(`p_${p.key}`)) || 0);
  return { name: s('name'), contact: s('contact'), message: s('message'), logo: s('logo'), table, pro: isPro() };
}

function renderMixer(): void {
  const m = readMixer();
  const pro = m.pro;
  mixerForm.querySelectorAll<HTMLInputElement>('[data-pro]').forEach((el) => (el.disabled = !pro));
  const url = `${location.origin}/${buildHash(m, null)}`;
  $<HTMLInputElement>('mixer-url').value = url;
  $<HTMLAnchorElement>('open-mixer-url').href = url;
  $('mixer-pro-note').innerHTML = pro
    ? '料金表とロゴ入りのフォームです。料金を変えたら URL を貼り直してください。'
    : '無料版: 名前・連絡先・ひとこと入りのフォーム(見積もりは相場の目安)。<button type="button" class="linklike" id="pro-open2">Pro で自分の料金表を入れる</button>';
  document.getElementById('pro-open2')?.addEventListener('click', openPro);
  const sample = { ...defaultForm(), lengthSec: 240, harmonyTracks: 2, pitch: 'light' as const };
  $('mixer-sample').innerHTML = pro && m.table ? singleTable(estimate(sample, m.table)) : rangeTable(marketRange(sample));
  try {
    localStorage.setItem(MIXER_KEY, JSON.stringify({ ...m, pro: undefined }));
  } catch {
    /* 無視 */
  }
}

try {
  const raw = localStorage.getItem(MIXER_KEY);
  if (raw) {
    const m = JSON.parse(raw) as Partial<Mixer>;
    for (const k of ['name', 'contact', 'message', 'logo'] as const) {
      const el = mixerForm.elements.namedItem(k) as HTMLInputElement | null;
      if (el && typeof m[k] === 'string') el.value = m[k] as string;
    }
    if (m.table) for (const p of PRICE_FIELDS) {
      const el = mixerForm.elements.namedItem(`p_${p.key}`) as HTMLInputElement | null;
      if (el && typeof m.table[p.key] === 'number') el.value = String(m.table[p.key]);
    }
  }
} catch {
  /* 無視 */
}

mixerForm.addEventListener('input', renderMixer);
$('copy-mixer-url').addEventListener('click', (e) => {
  void copy($<HTMLInputElement>('mixer-url').value, e.currentTarget as HTMLElement);
  track('form_create');
});

// ---------- Pro ----------
const dialog = $<HTMLDialogElement>('pro-dialog');
function openPro(): void {
  $('pro-msg').textContent = isPro() ? 'Pro は有効です。' : '';
  dialog.showModal();
}
$('pro-btn').addEventListener('click', openPro);
$('pro-activate').addEventListener('click', () => {
  const ok = activate($<HTMLInputElement>('pro-key').value);
  $('pro-msg').textContent = ok ? 'Pro を有効にしました。ありがとうございます!' : 'キーの形式が正しくありません。';
  if (ok) {
    refreshPro();
    render();
    if (!$('mixer-view').hidden) renderMixer();
  }
});
function refreshPro(): void {
  $('pro-btn').classList.toggle('on', isPro());
}
refreshPro();

if (location.hash === '#mixer') showTab(true);
