// 「今日のコード進行」動画の中身(日付から決まる)と、各SNSの投稿文を作る
import { FAMOUS } from '../data/famous';
import { GENRES, MOODS, generate, genreById, type Mood } from '../generator';
import { encodeState } from '../state';
import { KEY_NAMES, chordName, parseProgression, romanLabel, type Step } from '../theory';

export const SITE = 'https://chordroll.pages.dev/';

export interface VideoPlan {
  date: string; // YYYY-MM-DD(日本時間)
  hook: string; // 投稿文用の一言
  hookLines: [string, string]; // 動画用(2行)
  label: string; // ジャンルや進行名
  keyName: string;
  key: number;
  tempo: number;
  steps: Step[];
  names: string[];
  degrees: string[];
  url: string;
  famous: boolean;
}

// 歌いやすい・弾きやすいキーを順番に使う
const KEYS = [0, 7, 2, 5, 9, 3, 4, 10];

// [1行目, 2行目]。動画では2行に分けて表示する
const HOOKS: Record<Mood, [string, string][]> = {
  bright: [['テンション上がる', '{g}進行'], ['明るすぎる', '{g}のコード進行'], ['サビで使いたい', '{g}進行']],
  sad: [['切なすぎる', '{g}進行'], ['泣ける', '{g}のコード進行'], ['夜に聴きたい', '{g}進行']],
  cool: [['おしゃれすぎる', '{g}進行'], ['クールな', '{g}のコード進行'], ['センスいい', '{g}進行']],
};

export function dayNumber(date: string): number {
  const [y, m, d] = date.split('-').map(Number);
  return Math.floor(Date.UTC(y, m - 1, d) / 86_400_000);
}

export function planFor(date: string): VideoPlan {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) throw new Error(`日付の形式が違います: ${date}`);
  const n = dayNumber(date);
  const key = KEYS[n % KEYS.length];
  let steps: Step[];
  let hookLines: [string, string];
  let label: string;
  let tempo: number;
  let genreId: string;
  const famous = n % 3 === 0;
  if (famous) {
    // 3日に1回は定番進行の紹介(解説ページへの導線にもなる)
    const f = FAMOUS[Math.floor(n / 3) % FAMOUS.length];
    steps = parseProgression(f.p);
    hookLines = ['これが', `「${f.name}」`];
    label = `${f.name}(${f.alias})`;
    tempo = f.tempo;
    genreId = f.genre;
  } else {
    const g = GENRES[n % GENRES.length];
    const mood = MOODS[Math.floor(n / GENRES.length) % MOODS.length].id;
    steps = generate({ genre: g.id, mood, bars: 4, spice: 1 + (n % 2), seed: n * 7919 });
    const hooks = HOOKS[mood];
    const h = hooks[n % hooks.length];
    hookLines = [h[0], h[1].replace('{g}', g.name)];
    label = `${g.name}・${MOODS.find((m) => m.id === mood)!.label}`;
    tempo = g.tempo;
    genreId = g.id;
  }
  // ショート動画向けに極端なテンポは丸める
  tempo = Math.max(76, Math.min(150, tempo));
  const url = SITE + '#' + encodeState({ key, tempo, genre: genreById(genreId).id, steps });
  return {
    date,
    hook: hookLines.join(''),
    hookLines,
    label,
    key,
    keyName: KEY_NAMES[key],
    tempo,
    steps,
    names: steps.map((s) => chordName(s.chord, key)),
    degrees: steps.map((s) => romanLabel(s.chord)),
    url,
    famous,
  };
}

/** 1周の長さ(秒) */
export function loopSeconds(plan: VideoPlan): number {
  return plan.steps.reduce((a, s) => a + s.beats, 0) * (60 / plan.tempo);
}

/** ショート動画として 14〜24 秒くらいになる周回数 */
export function loopCount(plan: VideoPlan): number {
  const len = loopSeconds(plan);
  return Math.max(1, Math.min(4, Math.ceil(14 / len)));
}

export interface Posts {
  x: string;
  tiktok: string;
  youtubeTitle: string;
  youtubeDescription: string;
}

export function postsFor(plan: VideoPlan): Posts {
  const prog = plan.names.join(' → ');
  const deg = plan.degrees.join(' → ');
  const x = [
    `🎹 今日のコード進行|${plan.hook}`,
    ``,
    `${prog}`,
    `(${deg})`,
    `キー${plan.keyName} / ${plan.tempo}BPM`,
    ``,
    `試聴&MIDI無料ダウンロード👇`,
    plan.url,
    ``,
    `#コード進行 #DTM #作曲`,
  ].join('\n');
  const tiktok = [
    `${plan.hook}🎹`,
    `${prog}`,
    `キー${plan.keyName} / ${plan.tempo}BPM`,
    `MIDIは無料でダウンロードできます(プロフのリンクから)`,
    `#DTM #作曲 #コード進行 #ボカロP #作曲初心者 #今日のコード進行`,
  ].join('\n');
  const youtubeTitle = `${plan.hook}【${plan.label}】#shorts #コード進行`.slice(0, 100);
  const youtubeDescription = [
    `今日のコード進行:${prog}`,
    `度数:${deg}`,
    `キー${plan.keyName} / ${plan.tempo}BPM`,
    ``,
    `この進行を試聴・MIDIで無料ダウンロード`,
    plan.url,
    ``,
    `ChordRoll(コード進行メーカー)`,
    SITE,
    ``,
    `#コード進行 #DTM #作曲 #shorts`,
  ].join('\n');
  return { x, tiktok, youtubeTitle, youtubeDescription };
}

export function postsMarkdown(plan: VideoPlan, posts: Posts): string {
  return [
    `# 今日のコード進行 ${plan.date}`,
    ``,
    `**${plan.hook}** — ${plan.names.join(' → ')}(キー${plan.keyName} / ${plan.tempo}BPM)`,
    ``,
    `## X`,
    '```',
    posts.x,
    '```',
    ``,
    `## TikTok`,
    '```',
    posts.tiktok,
    '```',
    ``,
    `## YouTube ショート`,
    `タイトル:`,
    '```',
    posts.youtubeTitle,
    '```',
    `説明:`,
    '```',
    posts.youtubeDescription,
    '```',
    ``,
  ].join('\n');
}
