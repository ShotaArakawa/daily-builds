import './style.css';
import { Player } from './audio';
import { FAMOUS } from './data/famous';
import { GENRES, MOODS, generate, genreById, rerollChord, type Mood } from './generator';
import { buildMidi, type Pattern } from './midi';
import { activate, deactivate, isPro } from './pro';
import { drawShareImage } from './shareImage';
import { decodeState, encodeState } from './state';
import { KEY_NAMES, chordName, parseProgression, progressionToText, romanLabel, type Step } from './theory';

// 利用イベントを service-metrics に送る(計測スクリプトが無い環境では何もしない)
function track(name: string) {
  try {
    (window as unknown as { svc?: (n: string) => void }).svc?.(name);
  } catch {
    /* 計測の失敗はアプリに影響させない */
  }
}

// 販売ページ(BOOTH / Gumroad 等)のURLを入れる
const BUY_URL = 'https://booth.pm/';
const SITE = 'https://chordroll.pages.dev/';
const SAVED_KEY = 'chordroll.saved';

const $ = <T extends HTMLElement>(id: string) => document.getElementById(id) as T;

const state = {
  key: 0,
  genre: 'jpop',
  mood: 'sad' as Mood,
  bars: 4 as 4 | 8,
  spice: 1,
  tempo: 120,
  steps: [] as Step[],
  title: '',
  pro: isPro(),
  playingIndex: -1,
};

const player = new Player((i) => {
  state.playingIndex = i;
  document.querySelectorAll<HTMLElement>('#chords li').forEach((li, j) => li.classList.toggle('now', j === i));
});

function toast(msg: string) {
  const el = $('toast');
  el.textContent = msg;
  el.classList.add('show');
  window.setTimeout(() => el.classList.remove('show'), 2200);
}

function newSeed() {
  return (Math.random() * 2 ** 32) >>> 0;
}

// ---------- 描画 ----------
function renderControls() {
  const keySel = $<HTMLSelectElement>('key');
  keySel.innerHTML = KEY_NAMES.map((k, i) => `<option value="${i}">${k}</option>`).join('');
  keySel.value = String(state.key);

  const genreSel = $<HTMLSelectElement>('genre');
  genreSel.innerHTML = GENRES.map(
    (g) => `<option value="${g.id}">${g.name}${g.pro && !state.pro ? ' 🔒Pro' : ''}</option>`,
  ).join('');
  genreSel.value = state.genre;

  $('mood').innerHTML = MOODS.map(
    (m) => `<button type="button" role="radio" data-mood="${m.id}" aria-checked="${m.id === state.mood}">${m.label}</button>`,
  ).join('');
  $('bars').innerHTML = [4, 8]
    .map(
      (b) =>
        `<button type="button" role="radio" data-bars="${b}" aria-checked="${b === state.bars}">${b}小節${b === 8 && !state.pro ? ' 🔒' : ''}</button>`,
    )
    .join('');

  ($<HTMLInputElement>('tempo')).value = String(state.tempo);
  $('tempo-out').textContent = String(state.tempo);
  ($<HTMLInputElement>('spice')).value = String(state.spice);
  $('spice-out').textContent = String(state.spice);
  $('pro-btn').textContent = state.pro ? 'Pro ✓' : 'Pro';
  $('pro-btn').classList.toggle('on', state.pro);
  $('ad').hidden = state.pro;
}

function renderChords() {
  const ol = $('chords');
  ol.innerHTML = '';
  state.steps.forEach((s, i) => {
    const li = document.createElement('li');
    li.style.setProperty('--w', String(s.beats));
    li.className = i === state.playingIndex ? 'now' : '';
    li.innerHTML = `
      <button type="button" class="chord" data-i="${i}" aria-label="${chordName(s.chord, state.key)} を試聴">
        <span class="name">${chordName(s.chord, state.key)}</span>
        <span class="deg">${romanLabel(s.chord)}</span>
        ${s.beats !== 4 ? `<span class="beats">${s.beats}拍</span>` : ''}
      </button>
      <button type="button" class="reroll" data-reroll="${i}" aria-label="このコードを差し替え">🎲</button>`;
    ol.appendChild(li);
  });
  $('title').textContent = state.title || `${genreById(state.genre).name}のコード進行(キー${KEY_NAMES[state.key]})`;
  syncUrl();
}

function renderFamous() {
  $('famous').innerHTML = FAMOUS.map((f) => {
    const names = parseProgression(f.p).map((s) => chordName(s.chord, 0)).join(' → ');
    return `<li><button type="button" class="famous-item" data-famous="${f.slug}"><strong>${f.name}</strong><span class="muted">${f.alias}</span><span class="mono">${names}</span></button><a href="/progressions/${f.slug}/">解説</a></li>`;
  }).join('');
}

interface Saved {
  title: string;
  key: number;
  tempo: number;
  genre: string;
  p: string;
}

function loadSaved(): Saved[] {
  try {
    const v = JSON.parse(localStorage.getItem(SAVED_KEY) ?? '[]');
    return Array.isArray(v) ? v : [];
  } catch {
    return [];
  }
}

function storeSaved(list: Saved[]) {
  try {
    localStorage.setItem(SAVED_KEY, JSON.stringify(list.slice(0, 100)));
  } catch {
    toast('この環境では保存できません');
  }
}

function renderSaved() {
  const list = loadSaved();
  $('saved-panel').hidden = !state.pro || list.length === 0;
  $('saved').innerHTML = list
    .map(
      (s, i) =>
        `<li><button type="button" data-load="${i}" class="famous-item"><strong>${escapeHtml(s.title)}</strong><span class="mono">${parseProgression(s.p)
          .map((x) => chordName(x.chord, s.key))
          .join(' → ')}</span></button><button type="button" class="link" data-del="${i}">削除</button></li>`,
    )
    .join('');
}

function escapeHtml(s: string) {
  return s.replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]!);
}

function syncUrl() {
  const hash = '#' + encodeState({ key: state.key, tempo: state.tempo, genre: state.genre, steps: state.steps });
  history.replaceState(null, '', hash);
}

function shareUrl() {
  return SITE + '#' + encodeState({ key: state.key, tempo: state.tempo, genre: state.genre, steps: state.steps });
}

// ---------- 操作 ----------
function requirePro(feature: string): boolean {
  if (state.pro) return true;
  ($<HTMLParagraphElement>('pro-msg')).textContent = `「${feature}」は Pro の機能です。`;
  $<HTMLDialogElement>('pro-dialog').showModal();
  return false;
}

function doGenerate() {
  const g = genreById(state.genre);
  if (g.pro && !requirePro(`${g.name}ジャンル`)) return;
  if (state.bars === 8 && !requirePro('8小節')) return;
  state.title = '';
  state.steps = generate({ genre: state.genre, mood: state.mood, bars: state.bars, spice: state.spice, seed: newSeed() });
  renderChords();
}

function downloadBlob(blob: Blob, filename: string) {
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  window.setTimeout(() => URL.revokeObjectURL(a.href), 1000);
}

function fileBase() {
  const names = state.steps.map((s) => chordName(s.chord, state.key)).slice(0, 4).join('-');
  return `chordroll_${KEY_NAMES[state.key]}_${names}`.replace(/[^\w\-]+/g, '_');
}

function bind() {
  $<HTMLSelectElement>('key').addEventListener('change', (e) => {
    state.key = Number((e.target as HTMLSelectElement).value);
    renderChords();
  });
  $<HTMLSelectElement>('genre').addEventListener('change', (e) => {
    const id = (e.target as HTMLSelectElement).value;
    const g = genreById(id);
    if (g.pro && !requirePro(`${g.name}ジャンル`)) {
      (e.target as HTMLSelectElement).value = state.genre;
      return;
    }
    state.genre = id;
    state.tempo = g.tempo;
    renderControls();
    doGenerate();
  });
  $('mood').addEventListener('click', (e) => {
    const m = (e.target as HTMLElement).closest<HTMLElement>('[data-mood]')?.dataset.mood as Mood | undefined;
    if (!m) return;
    state.mood = m;
    renderControls();
    doGenerate();
  });
  $('bars').addEventListener('click', (e) => {
    const b = Number((e.target as HTMLElement).closest<HTMLElement>('[data-bars]')?.dataset.bars);
    if (b !== 4 && b !== 8) return;
    if (b === 8 && !requirePro('8小節')) return;
    state.bars = b;
    renderControls();
    doGenerate();
  });
  $<HTMLInputElement>('spice').addEventListener('input', (e) => {
    state.spice = Number((e.target as HTMLInputElement).value);
    $('spice-out').textContent = String(state.spice);
  });
  $<HTMLInputElement>('spice').addEventListener('change', doGenerate);
  $<HTMLInputElement>('tempo').addEventListener('input', (e) => {
    state.tempo = Number((e.target as HTMLInputElement).value);
    $('tempo-out').textContent = String(state.tempo);
  });
  $<HTMLInputElement>('tempo').addEventListener('change', syncUrl);
  $('generate').addEventListener('click', doGenerate);

  $('chords').addEventListener('click', (e) => {
    const t = e.target as HTMLElement;
    const r = t.closest<HTMLElement>('[data-reroll]');
    if (r) {
      const i = Number(r.dataset.reroll);
      state.steps[i] = { ...state.steps[i], chord: rerollChord(state.steps[i].chord, newSeed()) };
      state.title = '';
      renderChords();
      player.preview(state.steps[i].chord, state.key);
      return;
    }
    const c = t.closest<HTMLElement>('[data-i]');
    if (c) player.preview(state.steps[Number(c.dataset.i)].chord, state.key);
  });

  $('play').addEventListener('click', () => {
    if (player.playing) {
      player.stop();
      $('play').textContent = '▶ 再生';
    } else {
      player.play(() => state.steps, () => state.key, () => state.tempo);
      $('play').textContent = '■ 停止';
      track('preview_play');
    }
  });

  $('midi').addEventListener('click', () => {
    const pattern = $<HTMLSelectElement>('pattern').value as Pattern;
    if (pattern === 'arp' && !requirePro('アルペジオ書き出し')) return;
    const bytes = buildMidi(state.steps, { key: state.key, tempo: state.tempo, pattern, loops: 2 });
    downloadBlob(new Blob([bytes as BlobPart], { type: 'audio/midi' }), `${fileBase()}.mid`);
    track('midi_export');
    toast('MIDIをダウンロードしました(2周ぶん)');
  });

  $('save').addEventListener('click', () => {
    if (!requirePro('進行の保存')) return;
    const title = prompt('名前をつけて保存', $('title').textContent ?? '') ?? '';
    if (!title) return;
    const list = loadSaved();
    list.unshift({ title, key: state.key, tempo: state.tempo, genre: state.genre, p: progressionToText(state.steps) });
    storeSaved(list);
    renderSaved();
    toast('保存しました');
  });

  $('saved').addEventListener('click', (e) => {
    const t = e.target as HTMLElement;
    const list = loadSaved();
    const del = t.closest<HTMLElement>('[data-del]');
    if (del) {
      list.splice(Number(del.dataset.del), 1);
      storeSaved(list);
      renderSaved();
      return;
    }
    const load = t.closest<HTMLElement>('[data-load]');
    if (load) {
      const s = list[Number(load.dataset.load)];
      Object.assign(state, { key: s.key, tempo: s.tempo, genre: s.genre, steps: parseProgression(s.p), title: s.title });
      renderControls();
      renderChords();
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  });

  $('famous').addEventListener('click', (e) => {
    const slug = (e.target as HTMLElement).closest<HTMLElement>('[data-famous]')?.dataset.famous;
    const f = FAMOUS.find((x) => x.slug === slug);
    if (!f) return;
    state.steps = parseProgression(f.p);
    state.tempo = f.tempo;
    state.title = `${f.name}(キー${KEY_NAMES[state.key]})`;
    renderControls();
    renderChords();
    player.preview(state.steps[0].chord, state.key);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  });

  $('share-x').addEventListener('click', () => {
    const names = state.steps.map((s) => chordName(s.chord, state.key)).join(' → ');
    const text = `${$('title').textContent}\n${names}\n#コード進行 #DTM #ChordRoll`;
    window.open(
      `https://x.com/intent/post?text=${encodeURIComponent(text)}&url=${encodeURIComponent(shareUrl())}`,
      '_blank',
      'noopener',
    );
  });

  $('share-img').addEventListener('click', async () => {
    const canvas = drawShareImage({
      title: $('title').textContent ?? '',
      keyName: KEY_NAMES[state.key],
      tempo: state.tempo,
      names: state.steps.map((s) => chordName(s.chord, state.key)),
      degrees: state.steps.map((s) => romanLabel(s.chord)),
    });
    const blob = await new Promise<Blob | null>((res) => canvas.toBlob(res, 'image/png'));
    if (!blob) return;
    const file = new File([blob], `${fileBase()}.png`, { type: 'image/png' });
    if (navigator.canShare?.({ files: [file] })) {
      try {
        await navigator.share({ files: [file], text: shareUrl() });
        return;
      } catch {
        /* キャンセル時はダウンロードにフォールバック */
      }
    }
    downloadBlob(blob, file.name);
  });

  $('copy').addEventListener('click', async () => {
    try {
      await navigator.clipboard.writeText(shareUrl());
      toast('リンクをコピーしました');
    } catch {
      prompt('このリンクをコピーしてください', shareUrl());
    }
  });

  $('pro-btn').addEventListener('click', () => {
    ($<HTMLParagraphElement>('pro-msg')).textContent = state.pro ? 'Pro は有効です。ありがとうございます!' : '';
    $<HTMLDialogElement>('pro-dialog').showModal();
  });
  ($<HTMLAnchorElement>('buy-link')).href = BUY_URL;
  $('activate').addEventListener('click', () => {
    const input = $<HTMLInputElement>('license');
    if (input.value.trim().toLowerCase() === 'off') {
      deactivate();
      state.pro = false;
    } else if (activate(input.value)) {
      state.pro = true;
      ($<HTMLParagraphElement>('pro-msg')).textContent = 'Pro を有効にしました!';
    } else {
      ($<HTMLParagraphElement>('pro-msg')).textContent = 'キーの形式が正しくありません。';
      return;
    }
    renderControls();
    renderSaved();
  });
}

// ---------- 起動 ----------
function init() {
  const fromUrl = decodeState(location.hash);
  if (fromUrl?.steps) {
    state.steps = fromUrl.steps;
    if (fromUrl.key !== undefined) state.key = fromUrl.key;
    if (fromUrl.tempo !== undefined) state.tempo = fromUrl.tempo;
    if (fromUrl.genre) state.genre = genreById(fromUrl.genre).id;
    state.title = '共有されたコード進行';
  } else {
    state.steps = generate({ genre: state.genre, mood: state.mood, bars: 4, spice: state.spice, seed: newSeed() });
  }
  renderControls();
  renderFamous();
  renderSaved();
  renderChords();
  bind();
}

init();
