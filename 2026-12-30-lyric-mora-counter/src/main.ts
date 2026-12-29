import './style.css';
import { analyze, setReading, type Analysis, type LineResult, type Mode, type Segment } from './core/analyze';
import { VOWEL_LABEL } from './core/kana';
import type { MiniTokenizer } from './core/tokenizer';
import { findRhymes } from './core/words';
import { decodeShare, encodeShare, MAX_SHARE_CHARS } from './core/share';
import { toCSV, toText } from './core/export';
import { activate, isPro } from './core/license';
import { FREE_LIMIT, loadSaves, newId, upsert, writeSaves, type Saved } from './core/saves';
import { loadTokenizer } from './dict';

const $ = <T extends HTMLElement = HTMLElement>(id: string) => document.getElementById(id) as T;
const track = (n: string) => (window as unknown as { svc?: (n: string) => void }).svc?.(n);

const SAMPLE = `[Aメロ]
夜明けの駅で 君を待ってる
ポケットの中 切符がひとつ
動き出した 始発の窓に
映る横顔 まだ眠そうで

[サビ]
走り出せ 光の方へ
迷いながら 描いた未来
明日へ Fly away
ふたりで 見つけた世界`;
const SAMPLE_MELODY = `14
14
12
14

12
12
7
11`;

const el = {
  title: $<HTMLInputElement>('f-title'),
  lyrics: $<HTMLTextAreaElement>('f-lyrics'),
  melody: $<HTMLTextAreaElement>('f-melody'),
  melodyBox: $<HTMLDetailsElement>('melody-box'),
  mode: $<HTMLSelectElement>('f-mode'),
  dict: $('dict-status'),
  rows: $('rows'),
  toast: $('toast'),
  saves: $('saves'),
  rhymeBox: $('rhyme-box'),
  rhymeTitle: $('rhyme-title'),
  rhymeWords: $('rhyme-words'),
};

let tokenizer: MiniTokenizer | undefined;
let dictState: 'idle' | 'loading' | 'ready' | 'error' = 'idle';
let current: Analysis = analyze('');
let selected = -1;
let saveId = newId();
let counted = false;
let isSample = false;

function toast(msg: string) {
  el.toast.textContent = msg;
  el.toast.classList.add('show');
  clearTimeout((toast as unknown as { t?: number }).t);
  (toast as unknown as { t?: number }).t = window.setTimeout(() => el.toast.classList.remove('show'), 2600);
}

async function copy(text: string): Promise<boolean> {
  try {
    await navigator.clipboard.writeText(text);
    return true;
  } catch {
    const ta = document.createElement('textarea');
    ta.value = text;
    document.body.appendChild(ta);
    ta.select();
    const ok = document.execCommand('copy');
    ta.remove();
    return ok;
  }
}

// ---------- 辞書 ----------
const HAS_KANJI = /[\u3400-\u4dbf\u4e00-\u9fff々]/;

function ensureDict() {
  if (dictState !== 'idle' || !HAS_KANJI.test(el.lyrics.value + el.melody.value)) return;
  dictState = 'loading';
  renderDict(0, 1);
  loadTokenizer((l, t) => renderDict(l, t))
    .then((t) => {
      tokenizer = t;
      dictState = 'ready';
      renderDict(1, 1);
      update();
    })
    .catch(() => {
      dictState = 'error';
      renderDict(0, 1);
    });
}

function renderDict(loaded: number, total: number) {
  const d = el.dict;
  d.className = `dict ${dictState}`;
  if (dictState === 'loading') d.textContent = `漢字の辞書を読み込み中… ${Math.floor((loaded / total) * 100)}%(初回のみ約18MB)`;
  else if (dictState === 'ready') d.textContent = '漢字の読み: 自動';
  else if (dictState === 'error') {
    d.innerHTML = '';
    d.append('辞書を読み込めませんでした。漢字は {よみ} で入力するか ');
    const b = document.createElement('button');
    b.type = 'button';
    b.className = 'linkish';
    b.textContent = '再読み込み';
    b.onclick = () => {
      dictState = 'idle';
      ensureDict();
    };
    d.append(b);
  } else d.textContent = '';
}

// ---------- 解析と表示 ----------
function update() {
  const mode = el.mode.value as Mode;
  current = analyze(el.lyrics.value, { tokenizer, mode, melody: el.melody.value });
  render();
  ensureDict();
  if (!counted && !isSample && current.lyricLines >= 2 && current.totalCount >= 10 && (!HAS_KANJI.test(el.lyrics.value) || tokenizer)) {
    counted = true;
    track('lyrics_count');
  }
}

let timer = 0;
function scheduleUpdate() {
  clearTimeout(timer);
  timer = window.setTimeout(update, 120);
}

function segNode(line: LineResult, s: Segment, si: number): Node {
  if (s.kind === 'space') return document.createTextNode(' ');
  if (s.kind === 'punct') {
    const p = document.createElement('span');
    p.className = 'punct';
    p.textContent = s.surface;
    return p;
  }
  const b = document.createElement('button');
  b.type = 'button';
  b.className = `seg ${s.kind}${s.reading === null && s.kind !== 'latin' ? ' unknown' : ''}${s.manual ? ' manual' : ''}`;
  b.dataset.line = String(line.index);
  b.dataset.seg = String(si);
  if (s.kind === 'kana') b.textContent = s.surface;
  else {
    const r = document.createElement('ruby');
    r.textContent = s.surface;
    const rt = document.createElement('rt');
    rt.textContent = s.kind === 'latin' && !s.manual ? `約${s.approx}` : s.reading ?? '?';
    r.append(rt);
    b.append(r);
  }
  b.title = s.kind === 'kana' ? '' : 'タップして読みを直す';
  return b;
}

function render() {
  const a = current;
  $('s-lines').textContent = String(a.lyricLines);
  $('s-total').textContent = String(a.totalCount);
  $('s-match-box').hidden = a.compared === 0;
  $('s-match').textContent = `${a.matched}/${a.compared}`;
  $('s-unknown-box').hidden = a.unknown === 0;
  $('s-unknown').textContent = String(a.unknown);

  const frag = document.createDocumentFragment();
  for (const l of a.lines) {
    const li = document.createElement('li');
    li.dataset.line = String(l.index);
    if (l.type === 'blank') {
      li.className = 'blank';
      frag.append(li);
      continue;
    }
    if (l.type === 'header') {
      li.className = 'header';
      li.textContent = l.text.trim();
      frag.append(li);
      continue;
    }
    li.className = `lyric${l.index === selected ? ' selected' : ''}`;
    li.tabIndex = 0;

    const text = document.createElement('div');
    text.className = 'l-text';
    l.segments.forEach((s, si) => text.append(segNode(l, s, si)));

    const moras = document.createElement('div');
    moras.className = 'l-moras';
    const mode = el.mode.value as Mode;
    for (const s of l.segments) {
      if (s.kind === 'latin' && !s.manual) {
        const m = document.createElement('span');
        m.className = 'm latin';
        m.textContent = s.surface;
        moras.append(m);
        continue;
      }
      if (s.reading === null && (s.kind === 'kanji' || s.kind === 'num')) {
        const m = document.createElement('span');
        m.className = 'm unknown';
        m.textContent = '?';
        moras.append(m);
        continue;
      }
      for (const mo of s.moras) {
        const m = document.createElement('span');
        m.className = `m v-${mo.vowel}${mode === 'syllable' && mo.special ? ' joined' : ''}`;
        m.textContent = mo.kana;
        m.title = VOWEL_LABEL[mo.vowel];
        moras.append(m);
      }
    }

    const side = document.createElement('div');
    side.className = 'l-side';
    const c = document.createElement('span');
    c.className = 'l-count';
    c.textContent = `${l.approx ? '約' : ''}${l.count}${l.unknown ? '+?' : ''}`;
    side.append(c);
    if (l.diff !== undefined) {
      const d = document.createElement('span');
      d.className = `l-diff ${l.diff === 0 ? 'ok' : l.diff > 0 ? 'over' : 'under'}`;
      d.textContent = l.diff === 0 ? `✓${l.target}` : `${l.diff > 0 ? '+' : ''}${l.diff}`;
      d.title = `メロ ${l.target} 音`;
      side.append(d);
    }
    if (l.rhyme) {
      const r = document.createElement('span');
      r.className = `l-rhyme r${(l.rhyme.charCodeAt(0) - 65) % 6}`;
      r.textContent = l.rhyme;
      r.title = `行末の母音 ${l.rhymeKey}`;
      side.append(r);
    }

    li.append(text, moras, side);
    frag.append(li);
  }
  el.rows.replaceChildren(frag);
  if (!a.lyricLines) {
    const p = document.createElement('li');
    p.className = 'empty';
    p.textContent = '左に歌詞を貼ると、ここに行ごとの音数が出ます。';
    el.rows.append(p);
  }
  renderRhymes();
}

function renderRhymes() {
  const l = current.lines[selected];
  if (!l || l.type !== 'lyric' || l.vowels.length < 2) {
    el.rhymeBox.hidden = true;
    return;
  }
  const tail = l.vowels.filter((v) => v !== 'q').slice(-4);
  const words = findRhymes(tail, l.segments.map((s) => s.surface));
  el.rhymeBox.hidden = false;
  el.rhymeTitle.textContent = `${l.index + 1}行目の行末(…${tail.slice(-3).join('-')})にそろう言葉`;
  el.rhymeWords.replaceChildren(
    ...(words.length
      ? words.map(({ word, match }) => {
          const b = document.createElement('button');
          b.type = 'button';
          b.className = `word m${Math.min(match, 4)}`;
          b.innerHTML = '';
          b.append(word.text);
          if (word.text !== word.reading) {
            const s = document.createElement('small');
            s.textContent = word.reading;
            b.append(s);
          }
          b.onclick = async () => {
            if (await copy(word.text)) toast(`「${word.text}」をコピーしました`);
          };
          return b;
        })
      : [Object.assign(document.createElement('p'), { className: 'hint', textContent: 'この行末にそろう言葉は、内蔵の単語リストにはありませんでした。' })]),
  );
}

// 行・言葉のクリック
el.rows.addEventListener('click', (e) => {
  const t = e.target as HTMLElement;
  const segBtn = t.closest<HTMLButtonElement>('button.seg');
  const li = t.closest<HTMLLIElement>('li.lyric');
  if (!li) return;
  const idx = Number(li.dataset.line);
  if (segBtn && !segBtn.classList.contains('kana')) {
    openReading(idx, Number(segBtn.dataset.seg));
    return;
  }
  selected = selected === idx ? -1 : idx;
  render();
});
el.rows.addEventListener('keydown', (e) => {
  const li = (e.target as HTMLElement).closest<HTMLLIElement>('li.lyric');
  if (li && (e.key === 'Enter' || e.key === ' ') && e.target === li) {
    e.preventDefault();
    selected = Number(li.dataset.line);
    render();
  }
});

// 読みの修正
const dlgReading = $<HTMLDialogElement>('dlg-reading');
let editing: { line: number; seg: number } | null = null;
function openReading(line: number, seg: number) {
  const l = current.lines[line];
  const s = l?.segments[seg];
  if (!s) return;
  editing = { line, seg };
  $('r-surface').textContent = s.surface;
  const input = $<HTMLInputElement>('r-input');
  input.value = s.reading ?? '';
  dlgReading.showModal();
  input.select();
}
dlgReading.addEventListener('close', () => {
  if (dlgReading.returnValue !== 'ok' || !editing) return;
  const l = current.lines[editing.line];
  const s = l?.segments[editing.seg];
  editing = null;
  if (!l || !s) return;
  const v = $<HTMLInputElement>('r-input').value;
  if (v.trim() && !/^[\u3041-\u3096\u30a1-\u30fa\u30fcー\s]+$/.test(v.trim())) {
    toast('読みはひらがな・カタカナで入力してください');
    return;
  }
  el.lyrics.value = setReading(el.lyrics.value, l, s, v.trim().replace(/\s+/g, ''));
  isSample = false;
  update();
  persistDraft();
});

// ---------- 入力 ----------
const DRAFT = 'otokazu.draft';
function persistDraft() {
  try {
    localStorage.setItem(DRAFT, JSON.stringify({ title: el.title.value, lyrics: el.lyrics.value, melody: el.melody.value, mode: el.mode.value, id: saveId }));
  } catch {
    /* 保存できない環境 */
  }
}

for (const x of [el.lyrics, el.melody]) {
  x.addEventListener('input', () => {
    isSample = false;
    scheduleUpdate();
    persistDraft();
  });
}
el.title.addEventListener('input', persistDraft);
el.mode.addEventListener('change', () => {
  update();
  persistDraft();
});

$('b-sample').onclick = () => {
  el.title.value = 'サンプル(夜明けの駅)';
  el.lyrics.value = SAMPLE;
  el.melody.value = SAMPLE_MELODY;
  el.melodyBox.open = true;
  isSample = true;
  saveId = newId();
  selected = -1;
  update();
};
$('b-clear').onclick = () => {
  if (el.lyrics.value && !confirm('歌詞とメロの音数を消しますか?(保存したものは消えません)')) return;
  el.title.value = '';
  el.lyrics.value = '';
  el.melody.value = '';
  saveId = newId();
  selected = -1;
  history.replaceState(null, '', location.pathname);
  update();
  persistDraft();
};

$('b-share').onclick = async () => {
  if (!el.lyrics.value.trim()) return toast('歌詞を入れてください');
  if (el.lyrics.value.length > MAX_SHARE_CHARS) toast(`共有URLには先頭の ${MAX_SHARE_CHARS} 文字だけ入ります`);
  const s = await encodeShare({ title: el.title.value, lyrics: el.lyrics.value, melody: el.melody.value, mode: el.mode.value as Mode });
  const url = `${location.origin}${location.pathname}#s=${s}`;
  history.replaceState(null, '', url);
  if (await copy(url)) toast('共有URLをコピーしました(開くと同じ歌詞と音数が出ます)');
  track('share_url');
};

$('b-copy').onclick = async () => {
  if (!current.lyricLines) return toast('歌詞を入れてください');
  if (await copy(toText(current, el.title.value))) toast('音数つきの歌詞をコピーしました');
  track('text_export');
};

function download(name: string, body: string, type: string) {
  const a = document.createElement('a');
  a.href = URL.createObjectURL(new Blob([body], { type }));
  a.download = name;
  document.body.append(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(a.href), 1000);
}

$('b-export').onclick = () => {
  if (!isPro()) return openPro('ファイル書き出しは Pro の機能です。');
  if (!current.lyricLines) return toast('歌詞を入れてください');
  const base = (el.title.value.trim() || 'lyrics').replace(/[\\/:*?"<>|]/g, '_').slice(0, 40);
  download(`${base}.txt`, toText(current, el.title.value), 'text/plain;charset=utf-8');
  download(`${base}.csv`, toCSV(current), 'text/csv;charset=utf-8');
  track('text_export');
};

// ---------- 保存 ----------
function renderSaves() {
  const list = loadSaves();
  el.saves.replaceChildren();
  if (!list.length) return;
  const h = document.createElement('h2');
  h.textContent = `保存した歌詞(${list.length}${isPro() ? '' : `/${FREE_LIMIT}`})`;
  el.saves.append(h);
  const ul = document.createElement('ul');
  for (const s of list) {
    const li = document.createElement('li');
    const open = document.createElement('button');
    open.type = 'button';
    open.className = 'linkish';
    open.textContent = s.title || s.lyrics.split('\n').find((x) => x.trim()) || '(無題)';
    open.onclick = () => loadSaved(s);
    const del = document.createElement('button');
    del.type = 'button';
    del.className = 'del';
    del.textContent = '削除';
    del.setAttribute('aria-label', `${open.textContent} を削除`);
    del.onclick = () => {
      if (!confirm(`「${open.textContent}」を削除しますか?`)) return;
      writeSaves(loadSaves().filter((x) => x.id !== s.id));
      renderSaves();
    };
    const d = document.createElement('span');
    d.className = 'date';
    d.textContent = new Date(s.updated).toLocaleDateString('ja-JP');
    li.append(open, d, del);
    ul.append(li);
  }
  el.saves.append(ul);
}

function loadSaved(s: Saved) {
  el.title.value = s.title;
  el.lyrics.value = s.lyrics;
  el.melody.value = s.melody;
  el.melodyBox.open = !!s.melody.trim();
  saveId = s.id;
  isSample = false;
  selected = -1;
  update();
  persistDraft();
  toast('読み込みました');
}

$('b-save').onclick = () => {
  if (!el.lyrics.value.trim()) return toast('歌詞を入れてください');
  const next = upsert(loadSaves(), { id: saveId, title: el.title.value.trim(), lyrics: el.lyrics.value, melody: el.melody.value }, isPro());
  if (!next) return openPro(`無料版で保存できるのは ${FREE_LIMIT} 曲までです。古いものを削除するか、Pro で無制限にできます。`);
  writeSaves(next);
  renderSaves();
  toast('この端末に保存しました');
};

// ---------- Pro ----------
const dlgPro = $<HTMLDialogElement>('dlg-pro');
function openPro(msg = '') {
  $('pro-msg').textContent = isPro() ? 'Pro は有効です。ありがとうございます!' : msg;
  dlgPro.showModal();
}
function renderPro() {
  $('pro-btn').classList.toggle('on', isPro());
  $('pro-btn').textContent = isPro() ? 'Pro ✓' : 'Pro';
  document.body.classList.toggle('is-pro', isPro());
}
$('pro-btn').onclick = () => openPro();
$('pro-activate').onclick = () => {
  const ok = activate($<HTMLInputElement>('pro-key').value);
  $('pro-msg').textContent = ok ? 'Pro を有効にしました。ありがとうございます!' : 'キーの形式が正しくありません。';
  renderPro();
  renderSaves();
};

// ---------- 起動 ----------
async function boot() {
  const m = /#s=([A-Za-z0-9_-]+)/.exec(location.hash);
  const shared = m ? await decodeShare(m[1]) : null;
  if (shared) {
    el.title.value = shared.title;
    el.lyrics.value = shared.lyrics;
    el.melody.value = shared.melody;
    el.mode.value = shared.mode;
    el.melodyBox.open = !!shared.melody.trim();
  } else {
    try {
      const d = JSON.parse(localStorage.getItem(DRAFT) ?? 'null');
      if (d && typeof d.lyrics === 'string' && d.lyrics.trim()) {
        el.title.value = String(d.title ?? '');
        el.lyrics.value = d.lyrics;
        el.melody.value = String(d.melody ?? '');
        el.mode.value = d.mode === 'syllable' ? 'syllable' : 'mora';
        el.melodyBox.open = !!el.melody.value.trim();
        if (typeof d.id === 'string') saveId = d.id;
      }
    } catch {
      /* 下書きなし */
    }
    if (!el.lyrics.value.trim()) {
      el.lyrics.value = SAMPLE;
      el.melody.value = SAMPLE_MELODY;
      el.melodyBox.open = true;
      el.title.value = 'サンプル(夜明けの駅)';
      isSample = true;
    }
  }
  renderPro();
  renderSaves();
  update();
}
boot();
