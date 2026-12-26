import { breakEven, calc, DEFAULTS, normalize, summaryText, table, tableRows, yen, type BackMode, type Inputs } from './core/calc';
import { decodeShare, encodeShare } from './core/share';
import { activate, isPro } from './core/license';
import { FREE_SHOW_LIMIT, parseShows, summarize, toCsv, type Show } from './core/shows';
import { drawCard } from './card';

const STATE_KEY = 'normacalc.state';
const SHOWS_KEY = 'normacalc.shows';

const $ = <T extends HTMLElement = HTMLElement>(id: string) => document.getElementById(id) as T;
const inp = (id: string) => $<HTMLInputElement>(id);

/** 計測スクリプトが無い環境(ローカル・未設定)では何もしない */
function track(name: string): void {
  (window as unknown as { svc?: (n: string) => void }).svc?.(name);
}

let state: Inputs = normalize(DEFAULTS);
let title = '';
let shows: Show[] = [];

// ---------- 保存・読み込み ----------
function loadInitial(): void {
  const m = /[#&]s=([A-Za-z0-9_-]+)/.exec(location.hash);
  const shared = m ? decodeShare(m[1]) : null;
  if (shared) {
    state = shared.inputs;
    title = shared.title;
  } else {
    try {
      const raw = localStorage.getItem(STATE_KEY);
      if (raw) {
        const o = JSON.parse(raw);
        state = normalize(o.inputs);
        title = String(o.title ?? '').slice(0, 60);
      }
    } catch {
      /* 保存できない環境では既定値のまま */
    }
  }
  try {
    shows = parseShows(localStorage.getItem(SHOWS_KEY));
  } catch {
    shows = [];
  }
}

function persist(): void {
  try {
    localStorage.setItem(STATE_KEY, JSON.stringify({ title, inputs: state }));
  } catch {
    /* noop */
  }
}

function persistShows(): void {
  try {
    localStorage.setItem(SHOWS_KEY, JSON.stringify(shows));
  } catch {
    /* noop */
  }
}

// ---------- フォーム ----------
const fields: [string, keyof Inputs][] = [
  ['f-ticket', 'ticket'],
  ['f-quota', 'quota'],
  ['f-backfrom', 'backFrom'],
  ['f-backvalue', 'backValue'],
  ['f-audience', 'audience'],
  ['f-members', 'members'],
  ['f-drink', 'memberDrink'],
  ['f-merch', 'merchPerHead'],
  ['f-merchrate', 'merchCostRate'],
];

function fillForm(): void {
  inp('f-title').value = title;
  for (const [id, key] of fields) inp(id).value = String(state[key]);
  $<HTMLSelectElement>('f-backmode').value = state.backMode;
  inp('f-audience-range').value = String(state.audience);
  inp('f-audience-range').max = String(Math.max(60, state.quota * 2, state.audience));
  renderCosts();
}

function readForm(): void {
  title = inp('f-title').value.slice(0, 60);
  const raw: Record<string, unknown> = { ...state, backMode: $<HTMLSelectElement>('f-backmode').value as BackMode };
  for (const [id, key] of fields) {
    const v = inp(id).value;
    raw[key] = v === '' ? 0 : Number(v);
  }
  raw.costs = [...document.querySelectorAll<HTMLDivElement>('#costs .cost')].map((row) => ({
    label: row.querySelector<HTMLInputElement>('.c-label')!.value,
    amount: Number(row.querySelector<HTMLInputElement>('.c-amount')!.value || 0),
  }));
  state = normalize(raw as Partial<Inputs>);
}

function renderCosts(): void {
  const box = $('costs');
  box.replaceChildren();
  state.costs.forEach((c) => {
    const row = document.createElement('div');
    row.className = 'cost';
    const label = document.createElement('input');
    label.className = 'c-label';
    label.maxLength = 30;
    label.value = c.label;
    label.placeholder = '例: 高速代';
    label.setAttribute('aria-label', '経費の名前');
    const amount = document.createElement('input');
    amount.className = 'c-amount';
    amount.type = 'number';
    amount.inputMode = 'numeric';
    amount.min = '0';
    amount.step = '100';
    amount.value = String(c.amount);
    amount.setAttribute('aria-label', `${c.label || '経費'}の金額(円)`);
    const del = document.createElement('button');
    del.type = 'button';
    del.className = 'ghost small';
    del.textContent = '削除';
    del.setAttribute('aria-label', `${c.label || '経費'}を削除`);
    del.addEventListener('click', () => {
      row.remove();
      update();
    });
    row.append(label, amount, del);
    box.append(row);
  });
}

// ---------- 結果 ----------
function update(): void {
  readForm();
  persist();
  render();
}

function render(): void {
  const r = calc(state);
  const be = breakEven(state);
  const loss = r.perMember < 0;
  document.body.classList.toggle('is-loss', loss);
  $('r-label').textContent = loss ? 'メンバー1人あたりの持ち出し' : 'メンバー1人あたりの受け取り';
  $('r-per').textContent = yen(Math.abs(r.perMember));
  $('r-net').textContent = yen(r.net);
  $('mini-label').textContent = loss ? '1人あたり持ち出し' : '1人あたり受け取り';
  $('mini-per').textContent = yen(Math.abs(r.perMember));
  $('mini-be').textContent = be === null ? '' : `黒字 ${be}人`;
  $('r-be').textContent =
    be === null
      ? 'この条件だと何人呼んでも赤字です(バックか物販が無く、経費がかかるため)'
      : be <= state.audience
        ? `黒字ライン ${be}人 — 達成しています`
        : `黒字ライン ${be}人 — あと ${be - state.audience}人`;

  const rows: [string, number][] = [
    ['ノルマ不足', -r.shortfall],
    ['チャージバック', r.back],
    ['出演者ドリンク', -r.drinks],
    ['経費', -r.costs],
    ['物販(粗利)', r.merchProfit],
  ];
  $('r-breakdown').replaceChildren(
    ...rows.flatMap(([k, v]) => {
      const dt = document.createElement('dt');
      dt.textContent = k;
      const dd = document.createElement('dd');
      dd.textContent = yen(v);
      if (v < 0) dd.className = 'neg';
      return [dt, dd];
    }),
  );

  document.querySelectorAll<HTMLElement>('.back-only').forEach((el) => (el.hidden = state.backMode === 'none'));
  $('l-backvalue').textContent = state.backMode === 'fixed' ? '1枚あたり(円)' : '割合(%)';
  renderChart(be);
  renderTable(be);
}

function renderChart(be: number | null): void {
  const max = Math.max(30, state.quota + 10, state.audience + 5, be !== null ? be + 5 : 0);
  const W = 320;
  const H = 120;
  const pts = Array.from({ length: max + 1 }, (_, n) => calc(state, n).perMember);
  const hi = Math.max(1000, ...pts);
  const lo = Math.min(-1000, ...pts);
  const x = (n: number) => (n / max) * W;
  const y = (v: number) => ((hi - v) / (hi - lo)) * H;
  const path = pts.map((v, n) => `${n ? 'L' : 'M'}${x(n).toFixed(1)},${y(v).toFixed(1)}`).join('');
  const cx = x(state.audience);
  const cy = y(calc(state).perMember);
  const svg = `<svg viewBox="-4 -4 ${W + 8} ${H + 26}" role="img" aria-label="集客 0〜${max}人の1人あたり収支">
    <line x1="0" x2="${W}" y1="${y(0)}" y2="${y(0)}" class="zero"/>
    ${state.quota > 0 && state.quota <= max ? `<line x1="${x(state.quota)}" x2="${x(state.quota)}" y1="0" y2="${H}" class="quota"/><text x="${x(state.quota) + 3}" y="10" class="lbl">ノルマ</text>` : ''}
    <path d="${path}" class="line"/>
    <circle cx="${cx}" cy="${cy}" r="5" class="dot"/>
    <text x="0" y="${H + 18}" class="lbl">0人</text><text x="${W}" y="${H + 18}" class="lbl" text-anchor="end">${max}人</text>
    <text x="${W}" y="${y(0) - 4}" class="lbl" text-anchor="end">±0</text>
  </svg>`;
  $('r-chart').innerHTML = svg;
}

function renderTable(be: number | null): void {
  const body = $('r-table').querySelector('tbody')!;
  body.replaceChildren(
    ...table(state, tableRows(state, be)).map((row) => {
      const tr = document.createElement('tr');
      if (row.audience === state.audience) tr.className = 'current';
      const tags = [row.audience === state.quota && state.quota > 0 ? 'ノルマ' : '', row.audience === be ? '黒字ライン' : '', row.audience === state.audience ? '予想' : '']
        .filter(Boolean)
        .join('・');
      tr.append(td(`${row.audience}人${tags ? ` (${tags})` : ''}`), td(yen(row.net), row.net < 0), td(yen(row.perMember), row.perMember < 0));
      return tr;
    }),
  );
}

function td(text: string, neg = false): HTMLTableCellElement {
  const el = document.createElement('td');
  el.textContent = text;
  if (neg) el.className = 'neg';
  return el;
}

// ---------- 書き出し ----------
let toastTimer = 0;
function toast(msg: string): void {
  const el = $('toast');
  el.textContent = msg;
  clearTimeout(toastTimer);
  toastTimer = window.setTimeout(() => (el.textContent = ''), 3000);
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

function shareUrl(): string {
  return `${location.origin}${location.pathname}#s=${encodeShare({ title, inputs: state })}`;
}

function safeName(s: string): string {
  return (s || 'live').replace(/[\\/:*?"<>|\s]+/g, '_').slice(0, 40);
}

function download(blob: Blob, name: string): void {
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = name;
  document.body.append(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(a.href), 1000);
}

// ---------- 公演の記録 ----------
function renderShows(): void {
  const sums = summarize(shows);
  $('years').replaceChildren(
    ...sums.map((s) => {
      const div = document.createElement('div');
      div.className = 'year';
      div.innerHTML = `<strong>${s.year}年</strong> ${s.shows}公演・黒字 ${s.profitable}回・平均集客 ${s.avgAudience.toFixed(1)}人<br>バンド全体 <b class="${s.net < 0 ? 'neg' : ''}">${yen(s.net)}</b> ・ 1人あたり <b class="${s.perMember < 0 ? 'neg' : ''}">${yen(s.perMember)}</b>`;
      return div;
    }),
  );
  const body = $('shows').querySelector('tbody')!;
  const sorted = [...shows].sort((a, b) => b.date.localeCompare(a.date));
  body.replaceChildren(
    ...sorted.map((s) => {
      const r = calc(s.inputs);
      const tr = document.createElement('tr');
      const open = document.createElement('button');
      open.type = 'button';
      open.className = 'ghost small';
      open.textContent = '開く';
      open.addEventListener('click', () => {
        state = normalize(s.inputs);
        title = s.title;
        inp('f-date').value = s.date;
        fillForm();
        update();
        window.scrollTo({ top: 0, behavior: 'smooth' });
      });
      const del = document.createElement('button');
      del.type = 'button';
      del.className = 'ghost small';
      del.textContent = '削除';
      del.addEventListener('click', () => {
        if (!confirm(`${s.date} ${s.title} の記録を削除しますか?`)) return;
        shows = shows.filter((x) => x.id !== s.id);
        persistShows();
        renderShows();
      });
      const act = document.createElement('td');
      act.append(open, del);
      tr.append(td(s.date), td(s.title || '—'), td(`${s.inputs.audience}人`), td(yen(r.net), r.net < 0), td(yen(r.perMember), r.perMember < 0), act);
      return tr;
    }),
  );
  $('shows').hidden = shows.length === 0;
}

function today(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

// ---------- 起動 ----------
loadInitial();
fillForm();
inp('f-date').value = today();
$('free-limit').textContent = String(FREE_SHOW_LIMIT);
render();
renderShows();

$('form').addEventListener('input', (e) => {
  const t = e.target as HTMLElement;
  if (t.id === 'f-audience-range') inp('f-audience').value = inp('f-audience-range').value;
  if (t.id === 'f-audience') inp('f-audience-range').value = inp('f-audience').value;
  update();
});
$('f-backmode').addEventListener('change', () => {
  const mode = $<HTMLSelectElement>('f-backmode').value;
  if (mode === 'percent' && Number(inp('f-backvalue').value) > 100) inp('f-backvalue').value = '50';
  if (mode === 'fixed' && Number(inp('f-backvalue').value) <= 100) inp('f-backvalue').value = '500';
  update();
});
$('b-backquota').addEventListener('click', () => {
  inp('f-backfrom').value = String(state.quota + 1);
  update();
});
$('b-backfirst').addEventListener('click', () => {
  inp('f-backfrom').value = '1';
  update();
});
$('b-addcost').addEventListener('click', () => {
  readForm();
  if (state.costs.length >= 12) return toast('経費は 12 行までです');
  state.costs.push({ label: '', amount: 0 });
  renderCosts();
  ($('costs').lastElementChild?.querySelector('.c-label') as HTMLInputElement | null)?.focus();
});

$('b-share').addEventListener('click', async () => {
  const url = shareUrl();
  history.replaceState(null, '', url);
  if (await copy(url)) toast('共有URLをコピーしました。メンバーのグループに貼ってください');
  track('share_url');
});
$('b-text').addEventListener('click', async () => {
  const text = summaryText(state, calc(state), breakEven(state), title) + '\n' + shareUrl();
  if (await copy(text)) toast('まとめ文をコピーしました');
  track('share_url');
});
$('b-image').addEventListener('click', () => {
  const c = drawCard(state, calc(state), breakEven(state), title);
  c.toBlob((b) => {
    if (!b) return toast('画像を作れませんでした');
    download(b, `norma_${safeName(title)}.png`);
    toast('画像を保存しました');
    track('image_export');
  }, 'image/png');
});

$('b-save').addEventListener('click', () => {
  readForm();
  const date = inp('f-date').value;
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return toast('公演日を入れてください');
  const existing = shows.find((s) => s.date === date && s.title === title);
  if (!existing && !isPro() && shows.length >= FREE_SHOW_LIMIT) {
    toast(`無料版の記録は ${FREE_SHOW_LIMIT} 公演までです。Pro で無制限になります`);
    $<HTMLDialogElement>('pro-dialog').showModal();
    return;
  }
  if (existing) existing.inputs = normalize(state);
  else shows.push({ id: Date.now().toString(36) + Math.random().toString(36).slice(2, 6), date, title, inputs: normalize(state) });
  persistShows();
  renderShows();
  toast(existing ? '記録を上書きしました' : '公演を記録しました');
  track('show_save');
});
$('b-csv').addEventListener('click', () => {
  if (!isPro()) return $<HTMLDialogElement>('pro-dialog').showModal();
  if (shows.length === 0) return toast('まだ記録がありません');
  download(new Blob([toCsv(shows)], { type: 'text/csv' }), `norma_shows_${today()}.csv`);
  toast('CSV を書き出しました');
});

function renderPro(): void {
  const pro = isPro();
  $('pro-btn').classList.toggle('on', pro);
  $('pro-btn').textContent = pro ? 'Pro 有効' : 'Pro';
}
$('mini').addEventListener('click', () => $('result').scrollIntoView({ behavior: 'smooth', block: 'start' }));
$('pro-btn').addEventListener('click', () => $<HTMLDialogElement>('pro-dialog').showModal());
$('pro-activate').addEventListener('click', () => {
  const ok = activate(inp('pro-key').value);
  $('pro-msg').textContent = ok ? 'Pro を有効にしました。ありがとうございます!' : 'キーの形式が正しくありません';
  renderPro();
});
renderPro();
